/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.modules.system.service.impl;

import cn.hutool.core.date.BetweenFormatter.Level;
import cn.hutool.core.date.DateUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import oshi.SystemInfo;
import oshi.hardware.CentralProcessor;
import oshi.hardware.GlobalMemory;
import oshi.hardware.HardwareAbstractionLayer;
import oshi.hardware.VirtualMemory;
import oshi.software.os.FileSystem;
import oshi.software.os.OSFileStore;
import oshi.software.os.OperatingSystem;
import oshi.util.Util;
import vip.eladmin.modules.system.domain.vo.RedisMonitorVo;
import vip.eladmin.modules.system.domain.vo.ServerMonitorVo;
import vip.eladmin.modules.system.service.MonitorService;
import vip.eladmin.utils.ElConstant;
import vip.eladmin.utils.StringUtils;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.lang.management.RuntimeMXBean;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 服务监控实现（宿主机 + JVM + Redis，单例复用 OSHI + 无阻塞 CPU Tick 差值 + 1.5s 短时防抖缓存 + 敏感信息脱敏开关）
 *
 * @author Zheng Jie
 * @date 2020-05-02
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MonitorServiceImpl implements MonitorService {

    /** 多人同时查看监控页时复用的快照缓存时长（毫秒） */
    private static final long CACHE_TTL_MS = 1500L;

    /** Redis 命令统计最多展示前 N 条高频命令 */
    private static final int MAX_COMMAND_STATS = 10;

    /** 匹配 Redis INFO 中的 db0、db1... 逻辑库键名 */
    private static final Pattern DB_KEY_PATTERN = Pattern.compile("^db(\\d+)$");

    /** 常见虚拟/伪文件系统类型，不计入物理磁盘统计 */
    private static final Set<String> VIRTUAL_FS_TYPES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "tmpfs", "devtmpfs", "devfs", "proc", "sysfs", "cgroup", "cgroup2",
            "squashfs", "autofs", "devpts", "mqueue", "hugetlbfs", "pstore",
            "securityfs", "debugfs", "tracefs", "fusectl", "configfs", "ramfs",
            "nsfs", "efivarfs", "bpf", "binfmt_misc", "nullfs", "rpc_pipefs"
    )));

    /** Linux/Docker 常见的虚拟或单文件绑定挂载前缀 */
    private static final List<String> IGNORED_MOUNT_PREFIXES = Collections.unmodifiableList(Arrays.asList(
            "/proc", "/sys", "/dev", "/run", "/snap", "/etc/hosts", "/etc/hostname", "/etc/resolv.conf"
    ));

    private final RedisTemplate<Object, Object> redisTemplate;

    /** 是否对 IP、Redis 端口与非根挂载路径做脱敏（公网演示环境建议开启） */
    @Value("${monitor.mask-sensitive:true}")
    private boolean maskSensitive;

    /** OSHI 官方推荐全局单例复用，避免每次请求重复初始化原生句柄 */
    private final SystemInfo systemInfo = new SystemInfo();
    private final Object sampleLock = new Object();
    private final Object redisSampleLock = new Object();

    private volatile long[] prevCpuTicks;
    private volatile ServerMonitorVo cachedSnapshot;
    private volatile long lastSampleTimeMs = 0L;

    private volatile RedisMonitorVo cachedRedisSnapshot;
    private volatile long lastRedisSampleTimeMs = 0L;

    @Override
    public ServerMonitorVo getServers() {
        long now = System.currentTimeMillis();
        if (cachedSnapshot != null && (now - lastSampleTimeMs) < CACHE_TTL_MS) {
            return cachedSnapshot;
        }
        synchronized (sampleLock) {
            now = System.currentTimeMillis();
            if (cachedSnapshot != null && (now - lastSampleTimeMs) < CACHE_TTL_MS) {
                return cachedSnapshot;
            }
            ServerMonitorVo vo = collectSnapshot();
            cachedSnapshot = vo;
            lastSampleTimeMs = System.currentTimeMillis();
            return vo;
        }
    }

    @Override
    public RedisMonitorVo getRedisInfo() {
        long now = System.currentTimeMillis();
        if (cachedRedisSnapshot != null && (now - lastRedisSampleTimeMs) < CACHE_TTL_MS) {
            return cachedRedisSnapshot;
        }
        synchronized (redisSampleLock) {
            now = System.currentTimeMillis();
            if (cachedRedisSnapshot != null && (now - lastRedisSampleTimeMs) < CACHE_TTL_MS) {
                return cachedRedisSnapshot;
            }
            RedisMonitorVo vo = collectRedisSnapshot();
            cachedRedisSnapshot = vo;
            lastRedisSampleTimeMs = System.currentTimeMillis();
            return vo;
        }
    }

    private ServerMonitorVo collectSnapshot() {
        OperatingSystem os = systemInfo.getOperatingSystem();
        HardwareAbstractionLayer hal = systemInfo.getHardware();

        ServerMonitorVo vo = new ServerMonitorVo();
        vo.setSys(getSystemInfo(os));
        vo.setCpu(getCpuInfo(hal.getProcessor()));
        vo.setMemory(getMemoryInfo(hal.getMemory()));
        vo.setSwap(getSwapInfo(hal.getMemory()));

        List<ServerMonitorVo.DiskPartition> partitions = getDiskPartitions(os);
        ServerMonitorVo.DiskInfo diskSummary = buildDiskSummary(partitions);
        vo.setDisk(diskSummary);
        vo.setDisks(maskSensitive ? buildMaskedDiskPartitions(diskSummary) : partitions);
        vo.setJvm(getJvmInfo());

        Date now = new Date();
        vo.setTime(DateUtil.format(now, "HH:mm:ss"));
        vo.setTimestamp(now.getTime());
        return vo;
    }

    /**
     * 采集 Redis 运行指标（仅执行只读命令 INFO / INFO commandstats / DBSIZE，不暴露服务端路径）
     */
    private RedisMonitorVo collectRedisSnapshot() {
        Properties info = redisTemplate.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info());
        Properties commandStatsProps = redisTemplate.execute((RedisCallback<Properties>) connection -> connection.serverCommands().info("commandstats"));
        Long dbSize = redisTemplate.execute((RedisCallback<Long>) connection -> connection.serverCommands().dbSize());

        Properties safeInfo = info == null ? new Properties() : info;

        RedisMonitorVo vo = new RedisMonitorVo();
        vo.setServer(buildRedisServerInfo(safeInfo));
        vo.setMemory(buildRedisMemoryInfo(safeInfo));
        vo.setStats(buildRedisStatsInfo(safeInfo, dbSize == null ? 0L : dbSize));
        vo.setKeyspaces(buildRedisKeyspaces(safeInfo));
        vo.setCommandStats(buildRedisCommandStats(commandStatsProps));

        Date now = new Date();
        vo.setTime(DateUtil.format(now, "HH:mm:ss"));
        vo.setTimestamp(now.getTime());
        return vo;
    }

    private RedisMonitorVo.ServerInfo buildRedisServerInfo(Properties info) {
        RedisMonitorVo.ServerInfo server = new RedisMonitorVo.ServerInfo();
        server.setVersion(info.getProperty("redis_version", ""));
        server.setMode(info.getProperty("redis_mode", "standalone"));
        server.setPort(maskSensitive ? null : info.getProperty("tcp_port", ""));
        server.setRole(info.getProperty("role", "master"));
        long uptimeSec = parseLong(info.getProperty("uptime_in_seconds"), 0L);
        server.setUptime(formatDuration(Math.max(uptimeSec, 0L) * 1000L));
        server.setAofEnabled("1".equals(info.getProperty("aof_enabled")));
        server.setRdbLastStatus(info.getProperty("rdb_last_bgsave_status", "-"));
        return server;
    }

    private RedisMonitorVo.MemoryInfo buildRedisMemoryInfo(Properties info) {
        long usedBytes = parseLong(info.getProperty("used_memory"), 0L);
        long peakBytes = parseLong(info.getProperty("used_memory_peak"), usedBytes);
        long rssBytes = parseLong(info.getProperty("used_memory_rss"), 0L);
        long maxBytes = parseLong(info.getProperty("maxmemory"), 0L);
        long totalSysBytes = parseLong(info.getProperty("total_system_memory"), 0L);

        RedisMonitorVo.MemoryInfo mem = new RedisMonitorVo.MemoryInfo();
        mem.setUsed(formatBytes(usedBytes));
        mem.setUsedBytes(usedBytes);
        mem.setUsedMb(round2(usedBytes / (1024D * 1024D)));
        mem.setPeak(formatBytes(peakBytes));
        mem.setRss(formatBytes(rssBytes));
        mem.setMaxBytes(maxBytes);
        mem.setMax(maxBytes > 0L ? formatBytes(maxBytes) : "未限制");
        if (maxBytes > 0L) {
            mem.setUsageRate(calcUsageRate(usedBytes, maxBytes));
            mem.setUsageRateBasis("maxmemory");
        } else if (totalSysBytes > 0L) {
            mem.setUsageRate(calcUsageRate(usedBytes, totalSysBytes));
            mem.setUsageRateBasis("system");
        } else {
            mem.setUsageRate(0D);
            mem.setUsageRateBasis("none");
        }
        mem.setFragmentationRatio(round2(parseDouble(info.getProperty("mem_fragmentation_ratio"), 0D)));
        mem.setPolicy(info.getProperty("maxmemory_policy", "noeviction"));
        return mem;
    }

    private RedisMonitorVo.StatsInfo buildRedisStatsInfo(Properties info, long dbSize) {
        long hits = parseLong(info.getProperty("keyspace_hits"), 0L);
        long misses = parseLong(info.getProperty("keyspace_misses"), 0L);
        long totalLookups = hits + misses;

        RedisMonitorVo.StatsInfo stats = new RedisMonitorVo.StatsInfo();
        stats.setDbSize(dbSize);
        stats.setConnectedClients((int) parseLong(info.getProperty("connected_clients"), 0L));
        stats.setBlockedClients((int) parseLong(info.getProperty("blocked_clients"), 0L));
        stats.setMaxClients((int) parseLong(info.getProperty("maxclients"), 0L));
        stats.setInstantaneousOpsPerSec(parseLong(info.getProperty("instantaneous_ops_per_sec"), 0L));
        stats.setInputKbps(round2(parseDouble(info.getProperty("instantaneous_input_kbps"), 0D)));
        stats.setOutputKbps(round2(parseDouble(info.getProperty("instantaneous_output_kbps"), 0D)));
        stats.setKeyspaceHits(hits);
        stats.setKeyspaceMisses(misses);
        stats.setHitRate(totalLookups > 0L ? round2(clampPercent(hits * 100D / totalLookups)) : 0D);
        stats.setExpiredKeys(parseLong(info.getProperty("expired_keys"), 0L));
        stats.setEvictedKeys(parseLong(info.getProperty("evicted_keys"), 0L));
        stats.setTotalCommandsProcessed(parseLong(info.getProperty("total_commands_processed"), 0L));
        stats.setTotalConnectionsReceived(parseLong(info.getProperty("total_connections_received"), 0L));
        return stats;
    }

    private List<RedisMonitorVo.KeyspaceInfo> buildRedisKeyspaces(Properties info) {
        List<RedisMonitorVo.KeyspaceInfo> list = new ArrayList<>();
        for (String key : info.stringPropertyNames()) {
            Matcher matcher = DB_KEY_PATTERN.matcher(key);
            if (!matcher.matches()) {
                continue;
            }
            String value = info.getProperty(key, "");
            long keys = 0L;
            long expires = 0L;
            long avgTtl = 0L;
            for (String pair : value.split(",")) {
                String[] kv = pair.split("=");
                if (kv.length != 2) {
                    continue;
                }
                if ("keys".equals(kv[0])) {
                    keys = parseLong(kv[1], 0L);
                } else if ("expires".equals(kv[0])) {
                    expires = parseLong(kv[1], 0L);
                } else if ("avg_ttl".equals(kv[0])) {
                    avgTtl = parseLong(kv[1], 0L);
                }
            }
            RedisMonitorVo.KeyspaceInfo ks = new RedisMonitorVo.KeyspaceInfo();
            ks.setDb(key);
            ks.setKeys(keys);
            ks.setExpires(expires);
            ks.setAvgTtlMs(avgTtl);
            list.add(ks);
        }
        list.sort(Comparator.comparingInt(item -> parseIntSafe(item.getDb().substring(2))));
        return list;
    }

    private List<RedisMonitorVo.CommandStat> buildRedisCommandStats(Properties props) {
        if (props == null || props.isEmpty()) {
            return Collections.emptyList();
        }
        List<RedisMonitorVo.CommandStat> list = new ArrayList<>();
        for (String key : props.stringPropertyNames()) {
            if (!key.startsWith("cmdstat_")) {
                continue;
            }
            String cmdName = key.substring("cmdstat_".length());
            String value = props.getProperty(key, "");
            long calls = 0L;
            long usec = 0L;
            double usecPerCall = 0D;
            for (String pair : value.split(",")) {
                String[] kv = pair.split("=");
                if (kv.length != 2) {
                    continue;
                }
                if ("calls".equals(kv[0])) {
                    calls = parseLong(kv[1], 0L);
                } else if ("usec".equals(kv[0])) {
                    usec = parseLong(kv[1], 0L);
                } else if ("usec_per_call".equals(kv[0])) {
                    usecPerCall = parseDouble(kv[1], 0D);
                }
            }
            if (calls <= 0L) {
                continue;
            }
            RedisMonitorVo.CommandStat stat = new RedisMonitorVo.CommandStat();
            stat.setName(cmdName);
            stat.setCalls(calls);
            stat.setUsec(usec);
            stat.setUsecPerCall(round2(usecPerCall));
            list.add(stat);
        }
        list.sort((a, b) -> Long.compare(b.getCalls(), a.getCalls()));
        if (list.size() > MAX_COMMAND_STATS) {
            return new ArrayList<>(list.subList(0, MAX_COMMAND_STATS));
        }
        return list;
    }

    /**
     * 获取宿主机与进程基础信息（不返回主机名和 PID 等敏感标识）
     */
    private ServerMonitorVo.SysInfo getSystemInfo(OperatingSystem os) {
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        Date startDate = new Date(runtimeMXBean.getStartTime());
        long appUptimeMs = Math.max(System.currentTimeMillis() - runtimeMXBean.getStartTime(), 0L);

        ServerMonitorVo.SysInfo info = new ServerMonitorVo.SysInfo();
        info.setOs(os.toString());
        info.setArch(System.getProperty("os.arch", ""));
        String localIp = StringUtils.getLocalIp();
        info.setIp(maskSensitive ? maskIp(localIp) : localIp);
        info.setDay(formatDuration(appUptimeMs));
        info.setOsUptime(formatDuration(Math.max(os.getSystemUptime(), 0L) * 1000L));
        info.setStartTime(DateUtil.formatDateTime(startDate));
        return info;
    }

    /**
     * 获取 CPU 使用率与系统负载（基于上次 tick 差值，仅首次采样短等待）
     */
    private ServerMonitorVo.CpuInfo getCpuInfo(CentralProcessor processor) {
        ServerMonitorVo.CpuInfo cpuInfo = new ServerMonitorVo.CpuInfo();
        cpuInfo.setName(processor.getProcessorIdentifier().getName());
        cpuInfo.setPhysicalPackage(processor.getPhysicalPackageCount() + "个物理CPU");
        cpuInfo.setCore(processor.getPhysicalProcessorCount() + "个物理核心");
        cpuInfo.setCoreNumber(processor.getPhysicalProcessorCount());
        cpuInfo.setLogic(processor.getLogicalProcessorCount() + "个逻辑CPU");
        cpuInfo.setLogicNumber(processor.getLogicalProcessorCount());

        long[] prev = this.prevCpuTicks;
        if (prev == null) {
            // 仅 JVM 启动后的首次调用短采样一次，后续调用全部零等待
            prev = processor.getSystemCpuLoadTicks();
            Util.sleep(200);
        }
        long[] ticks = processor.getSystemCpuLoadTicks();

        long user = Math.max(ticks[CentralProcessor.TickType.USER.getIndex()] - prev[CentralProcessor.TickType.USER.getIndex()], 0L);
        long nice = Math.max(ticks[CentralProcessor.TickType.NICE.getIndex()] - prev[CentralProcessor.TickType.NICE.getIndex()], 0L);
        long sys = Math.max(ticks[CentralProcessor.TickType.SYSTEM.getIndex()] - prev[CentralProcessor.TickType.SYSTEM.getIndex()], 0L);
        long idle = Math.max(ticks[CentralProcessor.TickType.IDLE.getIndex()] - prev[CentralProcessor.TickType.IDLE.getIndex()], 0L);
        long iowait = Math.max(ticks[CentralProcessor.TickType.IOWAIT.getIndex()] - prev[CentralProcessor.TickType.IOWAIT.getIndex()], 0L);
        long irq = Math.max(ticks[CentralProcessor.TickType.IRQ.getIndex()] - prev[CentralProcessor.TickType.IRQ.getIndex()], 0L);
        long softirq = Math.max(ticks[CentralProcessor.TickType.SOFTIRQ.getIndex()] - prev[CentralProcessor.TickType.SOFTIRQ.getIndex()], 0L);
        long steal = Math.max(ticks[CentralProcessor.TickType.STEAL.getIndex()] - prev[CentralProcessor.TickType.STEAL.getIndex()], 0L);
        long totalCpu = user + nice + sys + idle + iowait + irq + softirq + steal;

        if (totalCpu > 0L) {
            double userRate = clampPercent(100D * (user + nice) / totalCpu);
            double sysRate = clampPercent(100D * (sys + irq + softirq + steal) / totalCpu);
            double iowaitRate = clampPercent(100D * iowait / totalCpu);
            double idleRate = clampPercent(100D * idle / totalCpu);
            double usedRate = clampPercent(100D - idleRate);

            cpuInfo.setUser(round2(userRate));
            cpuInfo.setSys(round2(sysRate));
            cpuInfo.setIowait(round2(iowaitRate));
            cpuInfo.setIdle(round2(idleRate));
            cpuInfo.setUsed(round2(usedRate));
            this.prevCpuTicks = ticks;
        } else if (cachedSnapshot != null && cachedSnapshot.getCpu() != null) {
            // 极短间隔内 tick 尚未推进，沿用上一次有效 CPU 占比
            ServerMonitorVo.CpuInfo lastCpu = cachedSnapshot.getCpu();
            cpuInfo.setUser(lastCpu.getUser());
            cpuInfo.setSys(lastCpu.getSys());
            cpuInfo.setIowait(lastCpu.getIowait());
            cpuInfo.setIdle(lastCpu.getIdle());
            cpuInfo.setUsed(lastCpu.getUsed());
        } else {
            cpuInfo.setUser(0D);
            cpuInfo.setSys(0D);
            cpuInfo.setIowait(0D);
            cpuInfo.setIdle(100D);
            cpuInfo.setUsed(0D);
            this.prevCpuTicks = ticks;
        }

        double[] rawLoad = processor.getSystemLoadAverage(3);
        double[] load = new double[rawLoad.length];
        for (int i = 0; i < rawLoad.length; i++) {
            load[i] = rawLoad[i] < 0 ? -1D : round2(rawLoad[i]);
        }
        cpuInfo.setLoadAverage(load);
        return cpuInfo;
    }

    /**
     * 获取物理内存信息
     */
    private ServerMonitorVo.MemoryInfo getMemoryInfo(GlobalMemory memory) {
        long total = Math.max(memory.getTotal(), 0L);
        long available = Math.max(Math.min(memory.getAvailable(), total), 0L);
        long used = Math.max(total - available, 0L);

        ServerMonitorVo.MemoryInfo info = new ServerMonitorVo.MemoryInfo();
        info.setTotal(formatBytes(total));
        info.setAvailable(formatBytes(available));
        info.setUsed(formatBytes(used));
        info.setTotalBytes(total);
        info.setAvailableBytes(available);
        info.setUsedBytes(used);
        info.setUsageRate(calcUsageRate(used, total));
        return info;
    }

    /**
     * 获取交换区信息
     */
    private ServerMonitorVo.SwapInfo getSwapInfo(GlobalMemory memory) {
        VirtualMemory vm = memory.getVirtualMemory();
        long total = Math.max(vm.getSwapTotal(), 0L);
        long used = Math.max(Math.min(vm.getSwapUsed(), total), 0L);
        long available = Math.max(total - used, 0L);

        ServerMonitorVo.SwapInfo info = new ServerMonitorVo.SwapInfo();
        info.setTotal(formatBytes(total));
        info.setUsed(formatBytes(used));
        info.setAvailable(formatBytes(available));
        info.setTotalBytes(total);
        info.setUsedBytes(used);
        info.setAvailableBytes(available);
        info.setUsageRate(calcUsageRate(used, total));
        return info;
    }

    /**
     * 获取过滤去重后的真实磁盘分区列表（兼容 Windows / Linux / Docker / macOS APFS）
     */
    private List<ServerMonitorVo.DiskPartition> getDiskPartitions(OperatingSystem os) {
        FileSystem fileSystem = os.getFileSystem();
        List<OSFileStore> stores = fileSystem.getFileStores();
        if (stores == null || stores.isEmpty()) {
            return Collections.emptyList();
        }

        String osName = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        boolean isWindows = osName.startsWith(ElConstant.WIN);
        boolean isMac = osName.contains("mac");

        List<ServerMonitorVo.DiskPartition> partitions = new ArrayList<>();
        Set<String> seenKeys = new HashSet<>();

        for (OSFileStore fs : stores) {
            long total = fs.getTotalSpace();
            if (total <= 0L) {
                continue;
            }
            String type = fs.getType() == null ? "" : fs.getType().trim();
            if (VIRTUAL_FS_TYPES.contains(type.toLowerCase(Locale.ROOT))) {
                continue;
            }

            String mount = fs.getMount() == null ? "" : fs.getMount().trim();
            if (!isWindows && isIgnoredUnixMount(mount, isMac)) {
                continue;
            }

            String dedupKey = buildDiskDedupKey(fs, mount, isWindows, isMac);
            if (!seenKeys.add(dedupKey)) {
                continue;
            }

            partitions.add(toDiskPartition(fs, mount, type));
        }

        // 兜底：极端容器环境下如果过滤后为空，回退到首个容量大于 0 的挂载点
        if (partitions.isEmpty()) {
            for (OSFileStore fs : stores) {
                if (fs.getTotalSpace() > 0L) {
                    String mount = fs.getMount() == null ? "/" : fs.getMount().trim();
                    String type = fs.getType() == null ? "" : fs.getType().trim();
                    partitions.add(toDiskPartition(fs, mount, type));
                    break;
                }
            }
        }
        return partitions;
    }

    private List<ServerMonitorVo.DiskPartition> buildMaskedDiskPartitions(ServerMonitorVo.DiskInfo summary) {
        if (summary == null || summary.getTotalBytes() == null || summary.getTotalBytes() <= 0L) {
            return Collections.emptyList();
        }
        ServerMonitorVo.DiskPartition root = new ServerMonitorVo.DiskPartition();
        root.setMount("/");
        root.setType("-");
        root.setTotal(summary.getTotal());
        root.setUsed(summary.getUsed());
        root.setAvailable(summary.getAvailable());
        root.setTotalBytes(summary.getTotalBytes());
        root.setUsedBytes(summary.getUsedBytes());
        root.setAvailableBytes(summary.getAvailableBytes());
        root.setUsageRate(summary.getUsageRate());
        return Collections.singletonList(root);
    }

    private boolean isIgnoredUnixMount(String mount, boolean isMac) {
        if (mount.isEmpty()) {
            return true;
        }
        if (isMac) {
            // macOS APFS 会在 /System/Volumes/* 下映射多个共享同一物理容器的卷，跳过以免重复累计
            if (mount.startsWith("/System/Volumes/") || mount.startsWith("/private/var/vm")) {
                return true;
            }
        }
        for (String prefix : IGNORED_MOUNT_PREFIXES) {
            if (mount.equals(prefix) || mount.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    private String buildDiskDedupKey(OSFileStore fs, String mount, boolean isWindows, boolean isMac) {
        if (isWindows) {
            return mount.toUpperCase(Locale.ROOT);
        }
        if (isMac && "apfs".equalsIgnoreCase(fs.getType())) {
            // 同一 APFS 容器共享 totalSpace 和 usableSpace，用容量特征避免容器内多卷重复统计
            return "apfs:" + fs.getTotalSpace() + ":" + fs.getUsableSpace();
        }
        String volume = fs.getVolume();
        if (volume != null && !volume.trim().isEmpty() && volume.startsWith("/")) {
            return volume.trim();
        }
        return mount;
    }

    private ServerMonitorVo.DiskPartition toDiskPartition(OSFileStore fs, String mount, String type) {
        long total = Math.max(fs.getTotalSpace(), 0L);
        long available = Math.max(Math.min(fs.getUsableSpace(), total), 0L);
        long used = Math.max(total - available, 0L);

        ServerMonitorVo.DiskPartition partition = new ServerMonitorVo.DiskPartition();
        partition.setMount(mount.isEmpty() ? "/" : mount);
        partition.setType(type.isEmpty() ? "-" : type);
        partition.setTotal(formatBytes(total));
        partition.setAvailable(formatBytes(available));
        partition.setUsed(formatBytes(used));
        partition.setTotalBytes(total);
        partition.setAvailableBytes(available);
        partition.setUsedBytes(used);
        partition.setUsageRate(calcUsageRate(used, total));
        return partition;
    }

    private ServerMonitorVo.DiskInfo buildDiskSummary(List<ServerMonitorVo.DiskPartition> partitions) {
        long total = 0L;
        long available = 0L;
        for (ServerMonitorVo.DiskPartition partition : partitions) {
            total += partition.getTotalBytes();
            available += partition.getAvailableBytes();
        }
        long used = Math.max(total - available, 0L);

        ServerMonitorVo.DiskInfo summary = new ServerMonitorVo.DiskInfo();
        summary.setTotal(total > 0L ? formatBytes(total) : "0 B");
        summary.setAvailable(formatBytes(available));
        summary.setUsed(formatBytes(used));
        summary.setTotalBytes(total);
        summary.setAvailableBytes(available);
        summary.setUsedBytes(used);
        summary.setUsageRate(calcUsageRate(used, total));
        return summary;
    }

    /**
     * 获取 JVM 内存、线程与 GC 监控信息（不返回绝对路径，也不触发 findDeadlockedThreads STW）
     */
    private ServerMonitorVo.JvmInfo getJvmInfo() {
        RuntimeMXBean runtimeMXBean = ManagementFactory.getRuntimeMXBean();
        MemoryMXBean memoryMXBean = ManagementFactory.getMemoryMXBean();
        ThreadMXBean threadMXBean = ManagementFactory.getThreadMXBean();

        MemoryUsage heap = memoryMXBean.getHeapMemoryUsage();
        long heapUsed = Math.max(heap.getUsed(), 0L);
        long heapCommitted = Math.max(heap.getCommitted(), 0L);
        long heapMax = heap.getMax() > 0L ? heap.getMax() : heapCommitted;
        long heapFree = Math.max(heapMax - heapUsed, 0L);

        MemoryUsage nonHeap = memoryMXBean.getNonHeapMemoryUsage();
        long nonHeapUsed = Math.max(nonHeap.getUsed(), 0L);
        long nonHeapCommitted = Math.max(nonHeap.getCommitted(), 0L);
        long nonHeapMax = nonHeap.getMax();

        ServerMonitorVo.JvmInfo jvm = new ServerMonitorVo.JvmInfo();
        jvm.setName(runtimeMXBean.getVmName());
        jvm.setVersion(System.getProperty("java.version", ""));
        jvm.setVendor(System.getProperty("java.vendor", ""));

        Date startDate = new Date(runtimeMXBean.getStartTime());
        long uptimeMs = Math.max(System.currentTimeMillis() - runtimeMXBean.getStartTime(), 0L);
        jvm.setStartTime(DateUtil.formatDateTime(startDate));
        jvm.setUptime(formatDuration(uptimeMs));

        jvm.setHeapTotal(formatBytes(heapCommitted));
        jvm.setHeapMax(formatBytes(heapMax));
        jvm.setHeapUsed(formatBytes(heapUsed));
        jvm.setHeapFree(formatBytes(heapFree));
        jvm.setHeapUsageRate(calcUsageRate(heapUsed, heapMax));

        jvm.setNonHeapUsed(formatBytes(nonHeapUsed));
        jvm.setNonHeapCommitted(formatBytes(nonHeapCommitted));
        jvm.setNonHeapMax(nonHeapMax > 0L ? formatBytes(nonHeapMax) : "未限制");

        jvm.setThreadCount(threadMXBean.getThreadCount());
        jvm.setDaemonThreadCount(threadMXBean.getDaemonThreadCount());
        jvm.setPeakThreadCount(threadMXBean.getPeakThreadCount());

        long totalGcCount = 0L;
        long totalGcTime = 0L;
        List<ServerMonitorVo.GcInfo> gcDetails = new ArrayList<>();
        for (GarbageCollectorMXBean gcBean : ManagementFactory.getGarbageCollectorMXBeans()) {
            long count = Math.max(gcBean.getCollectionCount(), 0L);
            long timeMs = Math.max(gcBean.getCollectionTime(), 0L);
            totalGcCount += count;
            totalGcTime += timeMs;

            ServerMonitorVo.GcInfo gcInfo = new ServerMonitorVo.GcInfo();
            gcInfo.setName(gcBean.getName());
            gcInfo.setCount(count);
            gcInfo.setTimeMs(timeMs);
            gcDetails.add(gcInfo);
        }
        jvm.setGcCount(totalGcCount);
        jvm.setGcTimeMs(totalGcTime);
        jvm.setGcDetails(gcDetails);
        return jvm;
    }

    private String maskIp(String ip) {
        if (ip == null || ip.trim().isEmpty()) {
            return "-";
        }
        String trimmed = ip.trim();
        String[] ipv4Parts = trimmed.split("\\.");
        if (ipv4Parts.length == 4) {
            return ipv4Parts[0] + ".*.*." + ipv4Parts[3];
        }
        if (trimmed.contains(":")) {
            int firstColon = trimmed.indexOf(':');
            int lastColon = trimmed.lastIndexOf(':');
            if (firstColon > 0 && lastColon > firstColon) {
                return trimmed.substring(0, firstColon) + ":*:" + trimmed.substring(lastColon + 1);
            }
            return "*:*:*";
        }
        return "***";
    }

    private long parseLong(String value, long defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private int parseIntSafe(String value) {
        return (int) parseLong(value, 0L);
    }

    private double parseDouble(String value, double defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String formatDuration(long durationMs) {
        if (durationMs < 60_000L) {
            return "不足1分钟";
        }
        return DateUtil.formatBetween(durationMs, Level.MINUTE);
    }

    private double calcUsageRate(long used, long total) {
        if (total <= 0L || used <= 0L) {
            return 0D;
        }
        return round2(clampPercent(used * 100D / total));
    }

    private double clampPercent(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0D;
        }
        return Math.max(0D, Math.min(100D, value));
    }

    private double round2(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0D;
        }
        return Math.round(value * 100D) / 100D;
    }

    /**
     * 统一按 1024 进制格式化字节大小，消除内存/磁盘/JVM 单位混用
     */
    private String formatBytes(long bytes) {
        if (bytes < 0L) {
            return "未限制";
        }
        if (bytes < 1024L) {
            return bytes + " B";
        }
        String[] units = {"KB", "MB", "GB", "TB", "PB"};
        double value = bytes;
        int unitIdx = -1;
        while (value >= 1024D && unitIdx < units.length - 1) {
            value /= 1024D;
            unitIdx++;
        }
        return String.format(Locale.ROOT, "%.2f %s", value, units[unitIdx]);
    }
}

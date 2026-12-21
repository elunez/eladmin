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
package vip.eladmin.model.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * Redis 缓存监控视图对象
 *
 * @author Zheng Jie
 */
@Data
@Schema(description = "Redis 监控信息")
public class RedisMonitorVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "Redis 实例概览")
    private ServerInfo server;

    @Schema(description = "内存与碎片信息")
    private MemoryInfo memory;

    @Schema(description = "吞吐、命中率与连接统计")
    private StatsInfo stats;

    @Schema(description = "各逻辑库键空间统计")
    private List<KeyspaceInfo> keyspaces;

    @Schema(description = "高频命令统计（按调用次数倒序）")
    private List<CommandStat> commandStats;

    @Schema(description = "采样时间（HH:mm:ss）")
    private String time;

    @Schema(description = "采样时间戳（毫秒）")
    private Long timestamp;

    @Data
    public static class ServerInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "Redis 版本")
        private String version;

        @Schema(description = "运行模式（standalone / cluster / sentinel）")
        private String mode;

        @Schema(description = "监听端口（脱敏模式下不返回）")
        private String port;

        @Schema(description = "节点角色（master / slave）")
        private String role;

        @Schema(description = "已运行时长")
        private String uptime;

        @Schema(description = "是否启用 AOF 持久化")
        private Boolean aofEnabled;

        @Schema(description = "最近一次 RDB 持久化状态")
        private String rdbLastStatus;
    }

    @Data
    public static class MemoryInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "已用内存（格式化）")
        private String used;

        @Schema(description = "已用内存（字节）")
        private Long usedBytes;

        @Schema(description = "已用内存（MB，用于趋势图）")
        private Double usedMb;

        @Schema(description = "历史峰值内存")
        private String peak;

        @Schema(description = "最大内存上限（maxmemory）")
        private String max;

        @Schema(description = "最大内存上限（字节，0 表示未限制）")
        private Long maxBytes;

        @Schema(description = "内存使用率（%）")
        private Double usageRate;

        @Schema(description = "使用率计算基准（maxmemory / system）")
        private String usageRateBasis;

        @Schema(description = "系统分配常驻内存（RSS）")
        private String rss;

        @Schema(description = "内存碎片率")
        private Double fragmentationRatio;

        @Schema(description = "内存淘汰策略")
        private String policy;
    }

    @Data
    public static class StatsInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "当前库 Key 总数（DBSIZE）")
        private Long dbSize;

        @Schema(description = "当前连接客户端数")
        private Integer connectedClients;

        @Schema(description = "阻塞等待客户端数")
        private Integer blockedClients;

        @Schema(description = "最大连接数上限")
        private Integer maxClients;

        @Schema(description = "瞬时 QPS（ops/s）")
        private Long instantaneousOpsPerSec;

        @Schema(description = "实时入网流量（KB/s）")
        private Double inputKbps;

        @Schema(description = "实时出网流量（KB/s）")
        private Double outputKbps;

        @Schema(description = "缓存命中次数")
        private Long keyspaceHits;

        @Schema(description = "缓存未命中次数")
        private Long keyspaceMisses;

        @Schema(description = "缓存命中率（%）")
        private Double hitRate;

        @Schema(description = "累计过期 Key 数")
        private Long expiredKeys;

        @Schema(description = "累计淘汰 Key 数")
        private Long evictedKeys;

        @Schema(description = "累计处理命令总数")
        private Long totalCommandsProcessed;

        @Schema(description = "累计接收连接总数")
        private Long totalConnectionsReceived;
    }

    @Data
    public static class KeyspaceInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "逻辑库名称（如 db0）")
        private String db;

        @Schema(description = "Key 总数")
        private Long keys;

        @Schema(description = "设置了过期时间的 Key 数")
        private Long expires;

        @Schema(description = "平均剩余过期时间（毫秒）")
        private Long avgTtlMs;
    }

    @Data
    public static class CommandStat implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "命令名称")
        private String name;

        @Schema(description = "累计调用次数")
        private Long calls;

        @Schema(description = "累计耗时（微秒）")
        private Long usec;

        @Schema(description = "单次平均耗时（微秒）")
        private Double usecPerCall;
    }
}

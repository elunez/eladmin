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

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 服务监控视图对象（宿主机 + JVM 一体化监控）
 *
 * @author Zheng Jie
 */
@Data
@Schema(description = "服务监控信息")
public class ServerMonitorVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "系统基础信息")
    private SysInfo sys;

    @Schema(description = "CPU 信息")
    private CpuInfo cpu;

    @Schema(description = "物理内存信息")
    private MemoryInfo memory;

    @Schema(description = "交换区信息")
    private SwapInfo swap;

    @Schema(description = "磁盘汇总信息")
    private DiskInfo disk;

    @Schema(description = "各磁盘分区明细")
    private List<DiskPartition> disks;

    @Schema(description = "JVM 运行与内存/线程/GC 信息")
    private JvmInfo jvm;

    @Schema(description = "采样时间（HH:mm:ss）")
    private String time;

    @Schema(description = "采样时间戳（毫秒）")
    private Long timestamp;

    @Data
    public static class SysInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "操作系统名称及版本")
        private String os;

        @Schema(description = "系统架构")
        private String arch;

        @Schema(description = "服务器 IP")
        private String ip;

        @Schema(description = "应用已运行时长")
        private String day;

        @Schema(description = "宿主机已运行时长")
        private String osUptime;

        @Schema(description = "应用启动时间")
        private String startTime;
    }

    @Data
    public static class CpuInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "处理器型号")
        private String name;

        @JsonProperty("package")
        @Schema(description = "物理 CPU 数量描述")
        private String physicalPackage;

        @Schema(description = "物理核心描述")
        private String core;

        @Schema(description = "物理核心数")
        private Integer coreNumber;

        @Schema(description = "逻辑 CPU 描述")
        private String logic;

        @Schema(description = "逻辑核心数")
        private Integer logicNumber;

        @Schema(description = "CPU 总使用率（%）")
        private Double used;

        @Schema(description = "用户态占用（%）")
        private Double user;

        @Schema(description = "系统内核态占用（%）")
        private Double sys;

        @Schema(description = "IO 等待占比（%）")
        private Double iowait;

        @Schema(description = "CPU 空闲率（%）")
        private Double idle;

        @Schema(description = "1/5/15 分钟系统平均负载（不支持时元素为负数）")
        private double[] loadAverage;
    }

    @Data
    public static class MemoryInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "内存总量")
        private String total;

        @Schema(description = "已用内存")
        private String used;

        @Schema(description = "可用内存")
        private String available;

        @Schema(description = "内存总字节数")
        private Long totalBytes;

        @Schema(description = "已用字节数")
        private Long usedBytes;

        @Schema(description = "可用字节数")
        private Long availableBytes;

        @Schema(description = "内存使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class SwapInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "交换区总量")
        private String total;

        @Schema(description = "交换区已用")
        private String used;

        @Schema(description = "交换区可用")
        private String available;

        @Schema(description = "交换区总字节数")
        private Long totalBytes;

        @Schema(description = "交换区已用字节数")
        private Long usedBytes;

        @Schema(description = "交换区可用字节数")
        private Long availableBytes;

        @Schema(description = "交换区使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class DiskInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "磁盘总量")
        private String total;

        @Schema(description = "磁盘已用")
        private String used;

        @Schema(description = "磁盘可用")
        private String available;

        @Schema(description = "磁盘总字节数")
        private Long totalBytes;

        @Schema(description = "磁盘已用字节数")
        private Long usedBytes;

        @Schema(description = "磁盘可用字节数")
        private Long availableBytes;

        @Schema(description = "磁盘使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class DiskPartition implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "挂载路径")
        private String mount;

        @Schema(description = "文件系统类型")
        private String type;

        @Schema(description = "分区总量")
        private String total;

        @Schema(description = "分区已用")
        private String used;

        @Schema(description = "分区可用")
        private String available;

        @Schema(description = "分区总字节数")
        private Long totalBytes;

        @Schema(description = "分区已用字节数")
        private Long usedBytes;

        @Schema(description = "分区可用字节数")
        private Long availableBytes;

        @Schema(description = "分区使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class JvmInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "JVM 名称")
        private String name;

        @Schema(description = "JDK 版本")
        private String version;

        @Schema(description = "JDK 厂商")
        private String vendor;

        @Schema(description = "JVM 启动时间")
        private String startTime;

        @Schema(description = "JVM 运行时长")
        private String uptime;

        @Schema(description = "堆内存当前分配（committed）")
        private String heapTotal;

        @Schema(description = "堆内存最大上限（-Xmx）")
        private String heapMax;

        @Schema(description = "堆内存已用")
        private String heapUsed;

        @Schema(description = "堆内存剩余可用（相对上限）")
        private String heapFree;

        @Schema(description = "堆内存使用率（%，相对最大上限）")
        private Double heapUsageRate;

        @Schema(description = "非堆内存已用（含 Metaspace/CodeCache）")
        private String nonHeapUsed;

        @Schema(description = "非堆内存已提交")
        private String nonHeapCommitted;

        @Schema(description = "非堆内存上限")
        private String nonHeapMax;

        @Schema(description = "当前活跃线程数")
        private Integer threadCount;

        @Schema(description = "守护线程数")
        private Integer daemonThreadCount;

        @Schema(description = "历史峰值线程数")
        private Integer peakThreadCount;

        @Schema(description = "GC 总次数")
        private Long gcCount;

        @Schema(description = "GC 累计耗时（毫秒）")
        private Long gcTimeMs;

        @Schema(description = "各垃圾收集器明细")
        private List<GcInfo> gcDetails;
    }

    @Data
    public static class GcInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @Schema(description = "收集器名称")
        private String name;

        @Schema(description = "回收次数")
        private Long count;

        @Schema(description = "累计耗时（毫秒）")
        private Long timeMs;
    }
}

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
package vip.eladmin.modules.system.domain.vo;

import com.alibaba.fastjson2.annotation.JSONField;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 服务监控视图对象（宿主机 + JVM 一体化监控）
 *
 * @author Zheng Jie
 */
@Data
@ApiModel("服务监控信息")
public class ServerMonitorVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("系统基础信息")
    private SysInfo sys;

    @ApiModelProperty("CPU 信息")
    private CpuInfo cpu;

    @ApiModelProperty("物理内存信息")
    private MemoryInfo memory;

    @ApiModelProperty("交换区信息")
    private SwapInfo swap;

    @ApiModelProperty("磁盘汇总信息")
    private DiskInfo disk;

    @ApiModelProperty("各磁盘分区明细")
    private List<DiskPartition> disks;

    @ApiModelProperty("JVM 运行与内存/线程/GC 信息")
    private JvmInfo jvm;

    @ApiModelProperty("采样时间（HH:mm:ss）")
    private String time;

    @ApiModelProperty("采样时间戳（毫秒）")
    private Long timestamp;

    @Data
    public static class SysInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("操作系统名称及版本")
        private String os;

        @ApiModelProperty("系统架构")
        private String arch;

        @ApiModelProperty("服务器 IP")
        private String ip;

        @ApiModelProperty("应用已运行时长")
        private String day;

        @ApiModelProperty("宿主机已运行时长")
        private String osUptime;

        @ApiModelProperty("应用启动时间")
        private String startTime;
    }

    @Data
    public static class CpuInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("处理器型号")
        private String name;

        @JSONField(name = "package")
        @JsonProperty("package")
        @ApiModelProperty("物理 CPU 数量描述")
        private String physicalPackage;

        @ApiModelProperty("物理核心描述")
        private String core;

        @ApiModelProperty("物理核心数")
        private Integer coreNumber;

        @ApiModelProperty("逻辑 CPU 描述")
        private String logic;

        @ApiModelProperty("逻辑核心数")
        private Integer logicNumber;

        @ApiModelProperty("CPU 总使用率（%）")
        private Double used;

        @ApiModelProperty("用户态占用（%）")
        private Double user;

        @ApiModelProperty("系统内核态占用（%）")
        private Double sys;

        @ApiModelProperty("IO 等待占比（%）")
        private Double iowait;

        @ApiModelProperty("CPU 空闲率（%）")
        private Double idle;

        @ApiModelProperty("1/5/15 分钟系统平均负载（不支持时元素为负数）")
        private double[] loadAverage;
    }

    @Data
    public static class MemoryInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("内存总量")
        private String total;

        @ApiModelProperty("已用内存")
        private String used;

        @ApiModelProperty("可用内存")
        private String available;

        @ApiModelProperty("内存总字节数")
        private Long totalBytes;

        @ApiModelProperty("已用字节数")
        private Long usedBytes;

        @ApiModelProperty("可用字节数")
        private Long availableBytes;

        @ApiModelProperty("内存使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class SwapInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("交换区总量")
        private String total;

        @ApiModelProperty("交换区已用")
        private String used;

        @ApiModelProperty("交换区可用")
        private String available;

        @ApiModelProperty("交换区总字节数")
        private Long totalBytes;

        @ApiModelProperty("交换区已用字节数")
        private Long usedBytes;

        @ApiModelProperty("交换区可用字节数")
        private Long availableBytes;

        @ApiModelProperty("交换区使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class DiskInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("磁盘总量")
        private String total;

        @ApiModelProperty("磁盘已用")
        private String used;

        @ApiModelProperty("磁盘可用")
        private String available;

        @ApiModelProperty("磁盘总字节数")
        private Long totalBytes;

        @ApiModelProperty("磁盘已用字节数")
        private Long usedBytes;

        @ApiModelProperty("磁盘可用字节数")
        private Long availableBytes;

        @ApiModelProperty("磁盘使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class DiskPartition implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("挂载路径")
        private String mount;

        @ApiModelProperty("文件系统类型")
        private String type;

        @ApiModelProperty("分区总量")
        private String total;

        @ApiModelProperty("分区已用")
        private String used;

        @ApiModelProperty("分区可用")
        private String available;

        @ApiModelProperty("分区总字节数")
        private Long totalBytes;

        @ApiModelProperty("分区已用字节数")
        private Long usedBytes;

        @ApiModelProperty("分区可用字节数")
        private Long availableBytes;

        @ApiModelProperty("分区使用率（%）")
        private Double usageRate;
    }

    @Data
    public static class JvmInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("JVM 名称")
        private String name;

        @ApiModelProperty("JDK 版本")
        private String version;

        @ApiModelProperty("JDK 厂商")
        private String vendor;

        @ApiModelProperty("JVM 启动时间")
        private String startTime;

        @ApiModelProperty("JVM 运行时长")
        private String uptime;

        @ApiModelProperty("堆内存当前分配（committed）")
        private String heapTotal;

        @ApiModelProperty("堆内存最大上限（-Xmx）")
        private String heapMax;

        @ApiModelProperty("堆内存已用")
        private String heapUsed;

        @ApiModelProperty("堆内存剩余可用（相对上限）")
        private String heapFree;

        @ApiModelProperty("堆内存使用率（%，相对最大上限）")
        private Double heapUsageRate;

        @ApiModelProperty("非堆内存已用（含 Metaspace/CodeCache）")
        private String nonHeapUsed;

        @ApiModelProperty("非堆内存已提交")
        private String nonHeapCommitted;

        @ApiModelProperty("非堆内存上限")
        private String nonHeapMax;

        @ApiModelProperty("当前活跃线程数")
        private Integer threadCount;

        @ApiModelProperty("守护线程数")
        private Integer daemonThreadCount;

        @ApiModelProperty("历史峰值线程数")
        private Integer peakThreadCount;

        @ApiModelProperty("GC 总次数")
        private Long gcCount;

        @ApiModelProperty("GC 累计耗时（毫秒）")
        private Long gcTimeMs;

        @ApiModelProperty("各垃圾收集器明细")
        private List<GcInfo> gcDetails;
    }

    @Data
    public static class GcInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("收集器名称")
        private String name;

        @ApiModelProperty("回收次数")
        private Long count;

        @ApiModelProperty("累计耗时（毫秒）")
        private Long timeMs;
    }
}

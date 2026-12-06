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

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * Redis 缓存监控视图对象
 *
 * @author Zheng Jie
 */
@Data
@ApiModel("Redis 监控信息")
public class RedisMonitorVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("Redis 实例概览")
    private ServerInfo server;

    @ApiModelProperty("内存与碎片信息")
    private MemoryInfo memory;

    @ApiModelProperty("吞吐、命中率与连接统计")
    private StatsInfo stats;

    @ApiModelProperty("各逻辑库键空间统计")
    private List<KeyspaceInfo> keyspaces;

    @ApiModelProperty("高频命令统计（按调用次数倒序）")
    private List<CommandStat> commandStats;

    @ApiModelProperty("采样时间（HH:mm:ss）")
    private String time;

    @ApiModelProperty("采样时间戳（毫秒）")
    private Long timestamp;

    @Data
    public static class ServerInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("Redis 版本")
        private String version;

        @ApiModelProperty("运行模式（standalone / cluster / sentinel）")
        private String mode;

        @ApiModelProperty("监听端口（脱敏模式下不返回）")
        private String port;

        @ApiModelProperty("节点角色（master / slave）")
        private String role;

        @ApiModelProperty("已运行时长")
        private String uptime;

        @ApiModelProperty("是否启用 AOF 持久化")
        private Boolean aofEnabled;

        @ApiModelProperty("最近一次 RDB 持久化状态")
        private String rdbLastStatus;
    }

    @Data
    public static class MemoryInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("已用内存（格式化）")
        private String used;

        @ApiModelProperty("已用内存（字节）")
        private Long usedBytes;

        @ApiModelProperty("已用内存（MB，用于趋势图）")
        private Double usedMb;

        @ApiModelProperty("历史峰值内存")
        private String peak;

        @ApiModelProperty("最大内存上限（maxmemory）")
        private String max;

        @ApiModelProperty("最大内存上限（字节，0 表示未限制）")
        private Long maxBytes;

        @ApiModelProperty("内存使用率（%）")
        private Double usageRate;

        @ApiModelProperty("使用率计算基准（maxmemory / system）")
        private String usageRateBasis;

        @ApiModelProperty("系统分配常驻内存（RSS）")
        private String rss;

        @ApiModelProperty("内存碎片率")
        private Double fragmentationRatio;

        @ApiModelProperty("内存淘汰策略")
        private String policy;
    }

    @Data
    public static class StatsInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("当前库 Key 总数（DBSIZE）")
        private Long dbSize;

        @ApiModelProperty("当前连接客户端数")
        private Integer connectedClients;

        @ApiModelProperty("阻塞等待客户端数")
        private Integer blockedClients;

        @ApiModelProperty("最大连接数上限")
        private Integer maxClients;

        @ApiModelProperty("瞬时 QPS（ops/s）")
        private Long instantaneousOpsPerSec;

        @ApiModelProperty("实时入网流量（KB/s）")
        private Double inputKbps;

        @ApiModelProperty("实时出网流量（KB/s）")
        private Double outputKbps;

        @ApiModelProperty("缓存命中次数")
        private Long keyspaceHits;

        @ApiModelProperty("缓存未命中次数")
        private Long keyspaceMisses;

        @ApiModelProperty("缓存命中率（%）")
        private Double hitRate;

        @ApiModelProperty("累计过期 Key 数")
        private Long expiredKeys;

        @ApiModelProperty("累计淘汰 Key 数")
        private Long evictedKeys;

        @ApiModelProperty("累计处理命令总数")
        private Long totalCommandsProcessed;

        @ApiModelProperty("累计接收连接总数")
        private Long totalConnectionsReceived;
    }

    @Data
    public static class KeyspaceInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("逻辑库名称（如 db0）")
        private String db;

        @ApiModelProperty("Key 总数")
        private Long keys;

        @ApiModelProperty("设置了过期时间的 Key 数")
        private Long expires;

        @ApiModelProperty("平均剩余过期时间（毫秒）")
        private Long avgTtlMs;
    }

    @Data
    public static class CommandStat implements Serializable {
        private static final long serialVersionUID = 1L;

        @ApiModelProperty("命令名称")
        private String name;

        @ApiModelProperty("累计调用次数")
        private Long calls;

        @ApiModelProperty("累计耗时（微秒）")
        private Long usec;

        @ApiModelProperty("单次平均耗时（微秒）")
        private Double usecPerCall;
    }
}

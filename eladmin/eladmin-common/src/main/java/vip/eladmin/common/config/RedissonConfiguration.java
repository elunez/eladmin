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
package vip.eladmin.common.config;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.BaseConfig;
import org.redisson.config.ClusterServersConfig;
import org.redisson.config.Config;
import org.redisson.config.SentinelServersConfig;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.data.redis.autoconfigure.DataRedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import vip.eladmin.common.utils.StringUtils;
import java.time.Duration;
import java.util.List;

/**
 * Redisson 独立客户端配置，复用 Spring Boot {@link DataRedisProperties} 装配分布式锁能力。
 * <p>
 * 仅装配 {@link RedissonClient} 而不接管 Spring Data Redis 的 Lettuce {@code RedisConnectionFactory}；
 * 支持单机、哨兵（Sentinel）与集群（Cluster）模式及 TLS（{@code rediss://}），可通过 {@code redisson.enabled=false} 关闭。
 * </p>
 *
 * @author Zheng Jie
 */
@Configuration
@ConditionalOnProperty(prefix = "redisson", name = "enabled", havingValue = "true", matchIfMissing = true)
public class RedissonConfiguration {

    private static final int DEFAULT_TIMEOUT_MS = 5000;
    private static final int DEFAULT_CONNECT_TIMEOUT_MS = 10000;
    private static final int DEFAULT_POOL_SIZE = 32;
    private static final int DEFAULT_MIN_IDLE = 4;

    /**
     * 创建 RedissonClient Bean，容器销毁时自动 shutdown 释放连接池；允许业务方自定义 Bean 覆盖
     *
     * @param redisProperties Spring Boot Redis 配置属性
     * @return RedissonClient 实例
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnMissingBean(RedissonClient.class)
    public RedissonClient redissonClient(DataRedisProperties redisProperties) {
        Config config = new Config();
        boolean sslEnabled = redisProperties.getSsl() != null && redisProperties.getSsl().isEnabled();
        String protocol = sslEnabled ? "rediss://" : "redis://";
        int timeout = toMillis(redisProperties.getTimeout(), DEFAULT_TIMEOUT_MS);
        int connectTimeout = toMillis(redisProperties.getConnectTimeout(), DEFAULT_CONNECT_TIMEOUT_MS);

        DataRedisProperties.Pool pool = redisProperties.getLettuce() != null
                ? redisProperties.getLettuce().getPool()
                : null;
        int poolSize = (pool != null && pool.getMaxActive() > 0) ? pool.getMaxActive() : DEFAULT_POOL_SIZE;
        int minIdle = (pool != null && pool.getMinIdle() > 0)
                ? Math.min(pool.getMinIdle(), poolSize)
                : Math.min(DEFAULT_MIN_IDLE, poolSize);

        if (redisProperties.getSentinel() != null && hasNodes(redisProperties.getSentinel().getNodes())) {
            DataRedisProperties.Sentinel sentinel = redisProperties.getSentinel();
            SentinelServersConfig sentinelConfig = config.useSentinelServers()
                    .setMasterName(sentinel.getMaster())
                    .addSentinelAddress(formatAddresses(protocol, sentinel.getNodes()))
                    .setDatabase(redisProperties.getDatabase())
                    .setMasterConnectionPoolSize(poolSize)
                    .setMasterConnectionMinimumIdleSize(minIdle)
                    .setSlaveConnectionPoolSize(poolSize)
                    .setSlaveConnectionMinimumIdleSize(minIdle);
            if (StringUtils.isNotBlank(sentinel.getPassword())) {
                sentinelConfig.setSentinelPassword(sentinel.getPassword());
            }
            applyCommonConfig(sentinelConfig, redisProperties, timeout, connectTimeout);
        } else if (redisProperties.getCluster() != null && hasNodes(redisProperties.getCluster().getNodes())) {
            ClusterServersConfig clusterConfig = config.useClusterServers()
                    .addNodeAddress(formatAddresses(protocol, redisProperties.getCluster().getNodes()))
                    .setMasterConnectionPoolSize(poolSize)
                    .setMasterConnectionMinimumIdleSize(minIdle)
                    .setSlaveConnectionPoolSize(poolSize)
                    .setSlaveConnectionMinimumIdleSize(minIdle);
            applyCommonConfig(clusterConfig, redisProperties, timeout, connectTimeout);
        } else {
            SingleServerConfig singleConfig = config.useSingleServer()
                    .setAddress(protocol + redisProperties.getHost() + ":" + redisProperties.getPort())
                    .setDatabase(redisProperties.getDatabase())
                    .setConnectionPoolSize(poolSize)
                    .setConnectionMinimumIdleSize(minIdle);
            applyCommonConfig(singleConfig, redisProperties, timeout, connectTimeout);
        }
        return Redisson.create(config);
    }

    private static void applyCommonConfig(BaseConfig<?> baseConfig, DataRedisProperties props,
                                          int timeout, int connectTimeout) {
        baseConfig.setTimeout(timeout);
        baseConfig.setConnectTimeout(connectTimeout);
        if (StringUtils.isNotBlank(props.getUsername())) {
            baseConfig.setUsername(props.getUsername());
        }
        if (StringUtils.isNotBlank(props.getPassword())) {
            baseConfig.setPassword(props.getPassword());
        }
    }

    private static boolean hasNodes(List<String> nodes) {
        return nodes != null && !nodes.isEmpty();
    }

    private static String[] formatAddresses(String protocol, List<String> nodes) {
        String[] addresses = new String[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            String node = nodes.get(i).trim();
            if (node.startsWith("redis://") || node.startsWith("rediss://")) {
                addresses[i] = node;
            } else {
                addresses[i] = protocol + node;
            }
        }
        return addresses;
    }

    private static int toMillis(Duration duration, int defaultValue) {
        if (duration == null) {
            return defaultValue;
        }
        long millis = duration.toMillis();
        if (millis <= 0 || millis > Integer.MAX_VALUE) {
            return defaultValue;
        }
        return (int) millis;
    }
}

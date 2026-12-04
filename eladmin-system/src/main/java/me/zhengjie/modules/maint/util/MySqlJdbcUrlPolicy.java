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
package me.zhengjie.modules.maint.util;

import com.mysql.cj.conf.ConnectionUrlParser;
import com.mysql.cj.conf.HostInfo;
import com.mysql.cj.conf.PropertyKey;
import com.mysql.cj.exceptions.CJException;
import me.zhengjie.exception.BadRequestException;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 运维场景的 MySQL JDBC 连接属性校验。
 */
final class MySqlJdbcUrlPolicy {

    private static final Set<PropertyKey> ALLOWED_PROPERTIES = EnumSet.of(
            PropertyKey.HOST, PropertyKey.PORT, PropertyKey.DBNAME, PropertyKey.USER, PropertyKey.PASSWORD,
            PropertyKey.TYPE, PropertyKey.ADDRESS,
            PropertyKey.characterEncoding, PropertyKey.characterSetResults, PropertyKey.connectionCollation,
            PropertyKey.connectionTimeZone, PropertyKey.forceConnectionTimeZoneToSession,
            PropertyKey.preserveInstants, PropertyKey.zeroDateTimeBehavior, PropertyKey.cacheDefaultTimeZone,
            PropertyKey.sslMode, PropertyKey.useSSL, PropertyKey.requireSSL, PropertyKey.verifyServerCertificate,
            PropertyKey.tlsVersions, PropertyKey.tlsCiphersuites, PropertyKey.fallbackToSystemTrustStore,
            PropertyKey.connectTimeout, PropertyKey.socketTimeout, PropertyKey.tcpKeepAlive, PropertyKey.tcpNoDelay,
            PropertyKey.tcpRcvBuf, PropertyKey.tcpSndBuf, PropertyKey.tcpTrafficClass,
            PropertyKey.dnsSrv, PropertyKey.autoReconnect, PropertyKey.autoReconnectForPools,
            PropertyKey.maxReconnects, PropertyKey.initialTimeout, PropertyKey.retriesAllDown,
            PropertyKey.failOverReadOnly, PropertyKey.queriesBeforeRetrySource, PropertyKey.secondsBeforeRetrySource,
            PropertyKey.allowSourceDownConnections, PropertyKey.allowReplicaDownConnections,
            PropertyKey.readFromSourceWhenNoReplicas, PropertyKey.serverAffinityOrder,
            PropertyKey.loadBalanceBlocklistTimeout, PropertyKey.loadBalanceHostRemovalGracePeriod,
            PropertyKey.loadBalancePingTimeout, PropertyKey.loadBalanceValidateConnectionOnSwapServer,
            PropertyKey.useServerPrepStmts, PropertyKey.cachePrepStmts, PropertyKey.prepStmtCacheSize,
            PropertyKey.prepStmtCacheSqlLimit, PropertyKey.rewriteBatchedStatements,
            PropertyKey.cacheResultSetMetadata, PropertyKey.metadataCacheSize, PropertyKey.cacheServerConfiguration,
            PropertyKey.useCursorFetch, PropertyKey.defaultFetchSize, PropertyKey.useInformationSchema,
            PropertyKey.tinyInt1isBit, PropertyKey.transformedBitIsBoolean, PropertyKey.useAffectedRows,
            PropertyKey.useLocalSessionState, PropertyKey.useLocalTransactionState, PropertyKey.elideSetAutoCommits);

    private static final Set<PropertyKey> DISABLED_PROPERTIES = EnumSet.of(
            PropertyKey.allowLoadLocalInfile, PropertyKey.allowUrlInLocalInfile,
            PropertyKey.allowMultiQueries, PropertyKey.allowPublicKeyRetrieval, PropertyKey.allowNanAndInf);

    private MySqlJdbcUrlPolicy() {
    }

    static boolean validateIfMySql(String jdbcUrl) {
        // P6Spy 3.9.1 以同样的方式取得连接器实际收到的地址。
        String driverUrl = jdbcUrl.startsWith("jdbc:p6spy:") ? jdbcUrl.replace("p6spy:", "") : jdbcUrl;
        Map<String, String> properties;
        List<HostInfo> hosts;
        try {
            if (!ConnectionUrlParser.isConnectionStringSupported(driverUrl)) {
                return false;
            }
            // 只解析地址，避免在校验前加载连接配置或创建数据源。
            ConnectionUrlParser parser = ConnectionUrlParser.parseConnectionString(driverUrl);
            properties = parser.getProperties();
            hosts = parser.getHosts();
        } catch (CJException | IllegalArgumentException e) {
            throw new BadRequestException("MySQL JDBC 地址格式不正确");
        }

        validateProperties(properties);
        for (HostInfo host : hosts) {
            validateProperties(host.getHostProperties());
        }
        return true;
    }

    private static void validateProperties(Map<String, String> properties) {
        for (Map.Entry<String, String> property : properties.entrySet()) {
            String name = property.getKey();
            String value = property.getValue();
            PropertyKey key = PropertyKey.fromValue(PropertyKey.normalizeCase(name));
            if (ALLOWED_PROPERTIES.contains(key) || "useUnicode".equalsIgnoreCase(name)) {
                continue;
            }
            if ((DISABLED_PROPERTIES.contains(key) || "autoDeserialize".equalsIgnoreCase(name))
                    && ("false".equalsIgnoreCase(value) || "no".equalsIgnoreCase(value))) {
                continue;
            }
            // 支持驱动内置的 TCP 和负载均衡策略，连接串指定的自定义实现类不受信任。
            if ((key == PropertyKey.PROTOCOL && "TCP".equalsIgnoreCase(value))
                    || (key == PropertyKey.ha_loadBalanceStrategy
                    && ("random".equals(value) || "bestResponseTime".equals(value) || "serverAffinity".equals(value)))) {
                continue;
            }
            throw new BadRequestException("MySQL JDBC 连接含有不允许的属性");
        }
    }
}

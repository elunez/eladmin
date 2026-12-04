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

import com.alibaba.druid.pool.DruidDataSource;
import me.zhengjie.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.net.InetAddress;
import java.net.UnknownHostException;

import static org.junit.jupiter.api.Assertions.*;

class JdbcTargetPolicyTest {

    private final JdbcTargetPolicy policy = new JdbcTargetPolicy(
            "127.0.0.1:3306,localhost:3306,10.20.30.0/24:3306,[fd00::]/64:3307,db.internal:3306,replica.internal:3307");
    private final SqlUtils sqlUtils = new SqlUtils(policy);

    @Test
    void preservesMySqlConnectionForms() {
        sqlUtils.validateJdbcUrl("jdbc:mysql://10.20.30.40/sample?serverTimezone=Asia/Shanghai");
        sqlUtils.validateJdbcUrl("jdbc:mysql://localhost:3306/sample");
        sqlUtils.validateJdbcUrl("jdbc:mysql://[fd00::10]:3307/sample");
        sqlUtils.validateJdbcUrl("jdbc:p6spy:mysql://db.internal:3306/sample");
        sqlUtils.validateJdbcUrl("jdbc:mysql://address=(host=db.internal)(port=3306)/sample");
        sqlUtils.validateJdbcUrl("jdbc:mysql:loadbalance://db.internal,replica.internal:3307/sample");
        sqlUtils.validateJdbcUrl("jdbc:mysql:replication://db.internal,replica.internal:3307/sample");
        sqlUtils.validateJdbcUrl("jdbc:mysql://db.internal:3306/sample?dnsSrv=false");
    }

    @Test
    void rejectsUnapprovedTargetsAndDnsSrvBeforeCreatingConnections() {
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:mysql://other.internal/sample"));
        assertThrows(BadRequestException.class,
                () -> sqlUtils.validateJdbcUrl("jdbc:mysql:loadbalance://db.internal,other.internal/sample"));
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:mysql://db.internal:3307/sample"));
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:mysql://10.20.31.40:3306/sample"));
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:mysql+srv://db.internal/sample"));
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:mysql://db.internal/sample?dnsSrv=true"));
        assertThrows(BadRequestException.class, () -> sqlUtils.validateJdbcUrl("jdbc:postgresql://db.internal/sample"));
        SqlUtils unconfigured = new SqlUtils(new JdbcTargetPolicy(""));
        assertThrows(BadRequestException.class, () -> unconfigured.testConnection("jdbc:mysql://db.internal/sample", "", ""));
    }

    @Test
    void rejectsInvalidTargetConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("db.internal"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("db.internal=10.20.30.0/24:3306"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("db.internal/24:3306"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("fd00::10:3306"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("[127.0.0.1]:3306"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("10.20.30.0/0:3306"));
        assertThrows(IllegalArgumentException.class, () -> new JdbcTargetPolicy("10.20.30.40:70000"));
    }

    @Test
    void rechecksEachActualAddressAndPort() throws UnknownHostException {
        InetAddress allowed = InetAddress.getByName("10.20.30.40");
        InetAddress otherIp = InetAddress.getByName("10.20.31.40");
        InetAddress allowedIpv6 = InetAddress.getByName("fd00::10");
        InetAddress loopbackV4 = InetAddress.getByName("127.0.0.1");
        InetAddress loopbackV6 = InetAddress.getByName("::1");
        InetAddress metadata = InetAddress.getByName("169.254.169.254");
        InetAddress anyLocal = InetAddress.getByName("0.0.0.0");
        InetAddress multicast = InetAddress.getByName("224.0.0.1");

        assertTrue(policy.allowsAddress("DB.INTERNAL.", allowed, 3306));
        assertTrue(policy.allowsAddress("db.internal", otherIp, 3306));
        assertTrue(policy.allowsAddress("replica.internal", allowedIpv6, 3307));
        assertTrue(policy.allowsAddress("10.20.30.40", allowed, 3306));
        assertTrue(policy.allowsAddress("fd00::10", allowedIpv6, 3307));
        assertTrue(policy.allowsAddress("127.0.0.1", loopbackV4, 3306));
        assertTrue(policy.allowsAddress("localhost", loopbackV4, 3306));
        assertTrue(policy.allowsAddress("LOCALHOST.", loopbackV6, 3306));

        assertFalse(policy.allowsAddress("db.internal", loopbackV4, 3306));
        assertFalse(policy.allowsAddress("db.internal", loopbackV6, 3306));
        assertFalse(policy.allowsAddress("db.internal", metadata, 3306));
        assertFalse(policy.allowsAddress("db.internal", anyLocal, 3306));
        assertFalse(policy.allowsAddress("db.internal", multicast, 3306));
        assertFalse(policy.allowsAddress("localhost", allowed, 3306));
        assertFalse(policy.allowsAddress("db.internal", allowed, 3307));
        assertFalse(policy.allowsAddress("10.20.31.40", otherIp, 3306));
        assertFalse(policy.allowsAddress("10.20.30.41", allowed, 3306));
        assertFalse(policy.allowsAddress("other.internal", allowed, 3306));
        assertFalse(policy.allowsAddress("db.internal", null, 3306));
    }

    @Test
    void installsTheSameSocketGuardForMySqlAndP6Spy() {
        checkDataSource("jdbc:mysql://db.internal/sample", "com.mysql.cj.jdbc.Driver");
        checkDataSource("jdbc:p6spy:mysql://db.internal/sample", "com.p6spy.engine.spy.P6SpyDriver");
    }

    private void checkDataSource(String jdbcUrl, String driverClass) {
        DruidDataSource dataSource = ReflectionTestUtils.invokeMethod(sqlUtils, "getDataSource", jdbcUrl, "", "");
        assertNotNull(dataSource);
        try (DruidDataSource ignored = dataSource) {
            assertEquals(jdbcUrl, dataSource.getUrl());
            assertEquals(driverClass, dataSource.getDriverClassName());
            assertEquals(MaintenanceJdbcSocketFactory.class.getName(), dataSource.getConnectProperties().getProperty("socketFactory"));
            assertEquals("false", dataSource.getConnectProperties().getProperty("allowLoadLocalInfile"));
            assertEquals("false", dataSource.getConnectProperties().getProperty("allowUrlInLocalInfile"));
        }
    }
}

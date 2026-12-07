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
package vip.eladmin.modules.maint.util;

import com.mysql.cj.conf.ConnectionUrl;
import com.mysql.cj.conf.HostInfo;
import vip.eladmin.exception.BadRequestException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 数据库运维 JDBC 连接目标白名单校验策略（防 SSRF 与未授权内网探测）
 */
@Component
public class JdbcTargetPolicy {

    static final String DENIED = "JDBC 连接目标未授权，请核对运维连接目标配置";

    private static final Pattern DNS_NAME = Pattern.compile("[a-z0-9_](?:[a-z0-9_.-]*[a-z0-9_])?");
    private final List<Target> targets;

    public JdbcTargetPolicy(@Value("${maintenance.jdbc.allowed-targets:}") String allowedTargets) {
        targets = entries(allowedTargets).stream().map(Target::new).collect(Collectors.toList());
    }

    /**
     * 校验解析后的 MySQL ConnectionUrl 中全部主机和端口是否命中白名单
     */
    public void validate(ConnectionUrl url) {
        if (targets.isEmpty()) {
            throw new BadRequestException("请先配置数据库运维连接目标允许列表");
        }
        if (url.getType().name().contains("DNS_SRV")) {
            throw new BadRequestException("数据库运维暂不支持 DNS SRV 连接地址");
        }
        List<HostInfo> hosts = url.getHostsList();
        if (hosts.isEmpty()) {
            throw new BadRequestException(DENIED);
        }
        for (HostInfo host : hosts) {
            validateHost(host.getHost(), host.getPort());
        }
    }

    void validateHost(String host, int port) {
        InetAddress address = numericAddress(host);
        String name = normalize(host);
        boolean allowed = address != null ? allowsAddress(host, address, port)
                : targets.stream().anyMatch(target -> target.matchesHost(name, port));
        if (!allowed) {
            throw new BadRequestException(DENIED);
        }
    }

    boolean allowsAddress(String host, InetAddress address, int port) {
        if (address == null || address.isAnyLocalAddress() || address.isLinkLocalAddress() || address.isMulticastAddress()) {
            return false;
        }
        InetAddress literal = numericAddress(host);
        if (literal != null) {
            return literal.equals(address)
                    && targets.stream().anyMatch(target -> target.matchesAddress(address, port));
        }
        String name = normalize(host);
        return targets.stream().anyMatch(target -> target.matchesResolvedHost(name, address, port));
    }

    private static List<String> entries(String value) {
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
    }

    private static String normalize(String host) {
        if (host == null) {
            return "";
        }
        String name = host.toLowerCase(Locale.ROOT);
        return name.endsWith(".") ? name.substring(0, name.length() - 1) : name;
    }

    private static String dnsName(String value) {
        String name = normalize(value);
        if (!DNS_NAME.matcher(name).matches() || name.length() > 253 || name.contains("..") || numericAddress(name) != null) {
            throw new IllegalArgumentException("JDBC 主机名配置无效");
        }
        return name;
    }

    private static InetAddress configuredAddress(String value) {
        if (value.startsWith("[") || value.endsWith("]")) {
            if (!value.startsWith("[") || !value.endsWith("]") || value.indexOf(':') < 0) {
                throw new IllegalArgumentException();
            }
            InetAddress address = numericAddress(value);
            if (address == null) {
                throw new IllegalArgumentException();
            }
            return address;
        }
        if (value.indexOf(':') >= 0) {
            throw new IllegalArgumentException();
        }
        return numericAddress(value);
    }

    private static InetAddress numericAddress(String host) {
        if (host == null) {
            return null;
        }
        String literal = host.startsWith("[") && host.endsWith("]") ? host.substring(1, host.length() - 1) : host;
        try {
            if (literal.indexOf(':') >= 0 && literal.matches("[0-9a-fA-F:.]+")) {
                // 对带冒号的数字地址使用 JDK 的 IPv6 解析，避免解析主机名。
                return InetAddress.getByName(literal);
            }
            String[] parts = literal.split("\\.", -1);
            if (parts.length != 4) {
                return null;
            }
            byte[] bytes = new byte[4];
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].matches("0|[1-9][0-9]{0,2}")) {
                    return null;
                }
                int value = Integer.parseInt(parts[i]);
                if (value > 255) {
                    return null;
                }
                bytes[i] = (byte) value;
            }
            return InetAddress.getByAddress(bytes);
        } catch (UnknownHostException e) {
            return null;
        }
    }

    private static final class Target {
        private final String host;
        private final InetAddress network;
        private final int bits;
        private final int port;

        private Target(String value) {
            try {
                int delimiter = value.lastIndexOf(':');
                if (delimiter < 1) {
                    throw new IllegalArgumentException();
                }
                port = Integer.parseInt(value.substring(delimiter + 1));
                if (port < 1 || port > 65535) {
                    throw new IllegalArgumentException();
                }
                String destination = value.substring(0, delimiter);
                int prefix = destination.indexOf('/');
                if (prefix >= 0) {
                    network = configuredAddress(destination.substring(0, prefix));
                    if (network == null) {
                        throw new IllegalArgumentException();
                    }
                    int width = network.getAddress().length * Byte.SIZE;
                    bits = Integer.parseInt(destination.substring(prefix + 1));
                    if (bits < 1 || bits > width) {
                        throw new IllegalArgumentException();
                    }
                    host = null;
                    return;
                }
                InetAddress literal = configuredAddress(destination);
                if (literal != null) {
                    host = null;
                    network = literal;
                    bits = literal.getAddress().length * Byte.SIZE;
                    return;
                }
                host = dnsName(destination);
                network = null;
                bits = 0;
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("数据库运维连接目标配置无效，请检查主机名、IP 或网段及端口");
            }
        }

        private boolean matchesHost(String hostname, int port) {
            return host != null && this.port == port && host.equals(hostname);
        }

        private boolean matchesAddress(InetAddress address, int port) {
            return host == null && this.port == port && contains(address);
        }

        private boolean matchesResolvedHost(String hostname, InetAddress address, int port) {
            if (!matchesHost(hostname, port)) {
                return false;
            }
            if ("localhost".equals(host)) {
                return address.isLoopbackAddress();
            }
            return !address.isLoopbackAddress();
        }

        private boolean contains(InetAddress address) {
            byte[] expected = network.getAddress();
            byte[] actual = address.getAddress();
            if (expected.length != actual.length) {
                return false;
            }
            for (int i = 0; i * Byte.SIZE < bits; i++) {
                int mask = 0xff << Math.max(0, (i + 1) * Byte.SIZE - bits);
                if (((expected[i] ^ actual[i]) & mask & 0xff) != 0) {
                    return false;
                }
            }
            return true;
        }
    }
}

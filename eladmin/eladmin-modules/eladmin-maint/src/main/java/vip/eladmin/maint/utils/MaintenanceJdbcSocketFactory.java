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
package vip.eladmin.maint.utils;

import com.mysql.cj.conf.PropertySet;
import com.mysql.cj.protocol.StandardSocketFactory;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.SpringBeanHolder;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.SocketException;

/**
 * 复用 Connector/J 的 DNS、连接超时和 TLS 握手，在每次 TCP 连接前检查已解析的地址。
 */
public final class MaintenanceJdbcSocketFactory extends StandardSocketFactory {

    @Override
    public <T extends Closeable> T connect(String hostname, int portNumber, PropertySet properties, int loginTimeout) throws IOException {
        try {
            policy().validateHost(hostname, portNumber);
        } catch (BadRequestException e) {
            throw new TargetDeniedException();
        }
        return super.connect(hostname, portNumber, properties, loginTimeout);
    }

    @Override
    protected Socket createSocket(PropertySet properties) {
        JdbcTargetPolicy targets = policy();
        String hostname = host;
        return new Socket(Proxy.NO_PROXY) {
            @Override
            public void connect(SocketAddress endpoint, int timeout) throws IOException {
                try {
                    if (!(endpoint instanceof InetSocketAddress)) {
                        throw new TargetDeniedException();
                    }
                    InetSocketAddress address = (InetSocketAddress) endpoint;
                    if (!targets.allowsAddress(hostname, address.getAddress(), address.getPort())) {
                        throw new TargetDeniedException();
                    }
                    super.connect(address, timeout);
                } catch (IOException e) {
                    try {
                        close();
                    } catch (IOException closeFailure) {
                        e.addSuppressed(closeFailure);
                    }
                    throw e;
                }
            }
        };
    }

    private JdbcTargetPolicy policy() {
        return SpringBeanHolder.getBean(JdbcTargetPolicy.class);
    }

    static final class TargetDeniedException extends SocketException {
        TargetDeniedException() {
            super(JdbcTargetPolicy.DENIED);
        }
    }
}

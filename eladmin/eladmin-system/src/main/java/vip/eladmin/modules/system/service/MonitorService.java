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
package vip.eladmin.modules.system.service;

import vip.eladmin.modules.system.domain.vo.RedisMonitorVo;
import vip.eladmin.modules.system.domain.vo.ServerMonitorVo;

/**
 * @author Zheng Jie
 * @date 2020-05-02
 */
public interface MonitorService {

    /**
     * 查询宿主机与 JVM 服务监控信息（复用短时快照缓存，避免高并发重复采样）
     *
     * @return ServerMonitorVo
     */
    ServerMonitorVo getServers();

    /**
     * 查询 Redis 缓存监控信息（复用短时快照缓存）
     *
     * @return RedisMonitorVo
     */
    RedisMonitorVo getRedisInfo();
}

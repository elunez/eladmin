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
package vip.eladmin.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vip.eladmin.common.annotation.Limit;
import vip.eladmin.common.enums.LimitType;
import vip.eladmin.model.resp.RedisMonitorVo;
import vip.eladmin.model.resp.ServerMonitorVo;
import vip.eladmin.service.MonitorService;

/**
 * @author Zheng Jie
 * @date 2020-05-02
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统-服务监控管理")
@RequestMapping("/api/monitor")
public class MonitorController {

    private final MonitorService serverService;

    @GetMapping
    @Operation(summary = "查询服务监控")
    @PreAuthorize("@el.check('monitor:list')")
    @Limit(key = "monitor", period = 60, count = 60, name = "查询服务监控", prefix = "limit", limitType = LimitType.IP)
    public ResponseEntity<ServerMonitorVo> queryMonitor() {
        return new ResponseEntity<>(serverService.getServers(), HttpStatus.OK);
    }

    @GetMapping("/redis")
    @Operation(summary = "查询缓存监控")
    @PreAuthorize("@el.check('cache:list')")
    @Limit(key = "monitor_redis", period = 60, count = 60, name = "查询缓存监控", prefix = "limit", limitType = LimitType.IP)
    public ResponseEntity<RedisMonitorVo> queryRedisMonitor() {
        return new ResponseEntity<>(serverService.getRedisInfo(), HttpStatus.OK);
    }
}

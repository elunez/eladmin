/*
 *  Copyright 2019-2026 Zheng Jie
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
package vip.eladmin.system.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.annotation.rest.AnonymousGetMapping;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.entity.SysConfig;
import vip.eladmin.system.model.query.SysConfigQueryCriteria;
import vip.eladmin.system.model.resp.SysConfigDto;
import vip.eladmin.system.service.SysConfigService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * 系统参数配置控制器
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统：参数配置")
@RequestMapping("/api/config")
public class SysConfigController {

    private static final String ENTITY_NAME = "参数配置";
    private static final String DEFAULT_SITE_TITLE = "ELADMIN 管理系统";
    private static final String DEFAULT_FOOTER_TXT = "© 2018-2026 Zheng Jie <a href=\"http://www.apache.org/licenses/LICENSE-2.0\" target=\"_blank\">Apache License 2.0</a>";
    private final SysConfigService sysConfigService;
    private final ConfigApi configApi;

    @Operation(summary = "获取站点公开配置")
    @AnonymousGetMapping(value = "/site")
    public ResponseEntity<Map<String, String>> getSiteConfig() {
        Map<String, String> siteConfig = new HashMap<>(3);
        siteConfig.put("title", configApi.getValue(SysConfigKeys.SITE_TITLE, DEFAULT_SITE_TITLE));
        String footerTxt = configApi.getValue(SysConfigKeys.SITE_FOOTER_TXT);
        siteConfig.put("footerTxt", footerTxt == null ? DEFAULT_FOOTER_TXT : footerTxt);
        String caseNumber = configApi.getValue(SysConfigKeys.SITE_CASE_NUMBER);
        siteConfig.put("caseNumber", caseNumber == null ? "" : caseNumber);
        return ResponseEntity.ok(siteConfig);
    }

    @Operation(summary = "导出参数配置数据")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('config:list')")
    public void exportConfig(HttpServletResponse response, SysConfigQueryCriteria criteria) throws IOException {
        sysConfigService.download(sysConfigService.queryAll(criteria), response);
    }

    @Operation(summary = "分页查询参数配置")
    @GetMapping
    @PreAuthorize("@el.check('config:list')")
    public ResponseEntity<PageResult<SysConfigDto>> queryConfig(
            SysConfigQueryCriteria criteria,
            @AllowedSortFields({"id", "name", "configKey", "builtIn", "configSort", "createTime", "updateTime"})
            Pageable pageable) {
        return new ResponseEntity<>(sysConfigService.queryAll(criteria, pageable), HttpStatus.OK);
    }

    @Operation(summary = "按参数键名查询参数值")
    @GetMapping(value = "/key/{configKey}")
    @PreAuthorize("@el.check('config:list')")
    public ResponseEntity<Map<String, String>> getConfigByKey(@PathVariable String configKey) {
        Map<String, String> result = new HashMap<>(2);
        result.put("configKey", configKey);
        result.put("configValue", configApi.getValue(configKey));
        return ResponseEntity.ok(result);
    }

    @Log("新增参数")
    @Operation(summary = "新增参数配置")
    @PostMapping
    @PreAuthorize("@el.check('config:add')")
    public ResponseEntity<Object> createConfig(@Validated @RequestBody SysConfig resources) {
        if (resources.getId() != null) {
            throw new BadRequestException("新增" + ENTITY_NAME + "不能包含 ID");
        }
        sysConfigService.create(resources);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log("修改参数")
    @Operation(summary = "修改参数配置")
    @PutMapping
    @PreAuthorize("@el.check('config:edit')")
    public ResponseEntity<Object> updateConfig(@Validated(SysConfig.Update.class) @RequestBody SysConfig resources) {
        sysConfigService.update(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除参数")
    @Operation(summary = "删除参数配置")
    @DeleteMapping
    @PreAuthorize("@el.check('config:del')")
    public ResponseEntity<Object> deleteConfig(@RequestBody Set<Long> ids) {
        sysConfigService.delete(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("刷新参数缓存")
    @Operation(summary = "刷新参数配置缓存")
    @DeleteMapping(value = "/refreshCache")
    @PreAuthorize("@el.check('config:edit')")
    public ResponseEntity<Object> refreshCache() {
        sysConfigService.refreshCache();
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

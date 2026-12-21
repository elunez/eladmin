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
package vip.eladmin.gen.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.gen.model.dto.GeneratorMetaDto;
import vip.eladmin.gen.model.dto.PreviewFileDto;
import vip.eladmin.gen.model.dto.TableInfo;
import vip.eladmin.gen.model.entity.ColumnInfo;
import vip.eladmin.gen.model.entity.GenConfig;
import vip.eladmin.gen.service.GenConfigService;
import vip.eladmin.gen.service.GeneratorService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * @author Zheng Jie
 * @date 2019-01-02
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/generator")
@Tag(name = "系统：代码生成管理")
@PreAuthorize("@el.check('generator:manage')")
public class GeneratorController {

    private static final int MAX_BATCH_TABLES = 100;

    private final GeneratorService generatorService;
    private final GenConfigService genConfigService;

    @Value("${generator.enabled}")
    private Boolean generatorEnabled;

    @Operation(summary = "查询代码生成器元信息")
    @GetMapping("/meta")
    public ResponseEntity<GeneratorMetaDto> queryMeta() {
        return new ResponseEntity<>(
                new GeneratorMetaDto(Boolean.TRUE.equals(generatorEnabled), generatorService.listModules()),
                HttpStatus.OK);
    }

    @Operation(summary = "查询数据库数据")
    @GetMapping(value = "/tables")
    public ResponseEntity<PageResult<TableInfo>> queryTables(@RequestParam(defaultValue = "") String name,
                                                             @RequestParam(defaultValue = "0") Integer page,
                                                             @RequestParam(defaultValue = "10") Integer size) {
        int[] startEnd = PageUtil.transToStartEnd(page, size);
        return new ResponseEntity<>(generatorService.getTables(name, startEnd), HttpStatus.OK);
    }

    @Operation(summary = "查询字段数据")
    @GetMapping(value = "/columns")
    public ResponseEntity<PageResult<ColumnInfo>> queryColumns(@RequestParam String tableName) {
        genConfigService.find(tableName);
        List<ColumnInfo> columnInfos = generatorService.getColumns(tableName);
        return new ResponseEntity<>(PageUtil.toPage(columnInfos, columnInfos.size()), HttpStatus.OK);
    }

    @Operation(summary = "保存字段数据")
    @PutMapping
    public ResponseEntity<HttpStatus> saveColumn(@RequestBody List<ColumnInfo> columnInfos) {
        generatorService.save(columnInfos);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Operation(summary = "同步字段数据")
    @PostMapping(value = "/sync")
    public ResponseEntity<HttpStatus> syncColumn(@RequestBody List<String> tables) {
        if (tables == null || tables.isEmpty() || tables.size() > MAX_BATCH_TABLES) {
            throw new BadRequestException("请选择 1 至 " + MAX_BATCH_TABLES + " 张表");
        }
        for (String table : new LinkedHashSet<>(tables)) {
            genConfigService.find(table);
            generatorService.sync(generatorService.getColumns(table), generatorService.query(table));
        }
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Operation(summary = "预览生成代码")
    @GetMapping("/preview")
    public ResponseEntity<List<PreviewFileDto>> preview(@RequestParam String tableName) {
        return new ResponseEntity<>(generatorService.preview(genConfigService.find(tableName)), HttpStatus.OK);
    }

    @Operation(summary = "打包下载生成代码")
    @GetMapping("/download")
    public void download(@RequestParam String tableName, HttpServletRequest request, HttpServletResponse response) {
        generatorService.download(genConfigService.find(tableName), request, response);
    }

    @Operation(summary = "批量下载生成代码")
    @PostMapping("/download/batch")
    public void downloadBatch(@RequestBody List<String> tableNames, HttpServletRequest request, HttpServletResponse response) {
        if (tableNames == null || tableNames.isEmpty() || tableNames.size() > MAX_BATCH_TABLES) {
            throw new BadRequestException("请选择 1 至 " + MAX_BATCH_TABLES + " 张表");
        }
        List<GenConfig> configs = new ArrayList<>();
        for (String tableName : new LinkedHashSet<>(tableNames)) {
            configs.add(genConfigService.find(tableName));
        }
        generatorService.downloadBatch(configs, request, response);
    }

    @Operation(summary = "生成代码到本地项目")
    @PostMapping("/generate")
    public ResponseEntity<HttpStatus> generate(@RequestParam String tableName) {
        if (!Boolean.TRUE.equals(generatorEnabled)) {
            throw new BadRequestException("此环境不允许生成代码，请选择预览或者下载查看！");
        }
        generatorService.generator(genConfigService.find(tableName));
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

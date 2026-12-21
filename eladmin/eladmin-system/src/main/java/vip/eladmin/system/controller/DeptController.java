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
package vip.eladmin.system.controller;

import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.DeptService;
import vip.eladmin.system.model.resp.DeptDto;
import vip.eladmin.system.model.query.DeptQueryCriteria;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletResponse;
import java.util.*;

/**
 * 系统部门管理接口
 *
 * @author Zheng Jie
 * @date 2019-03-25
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统：部门管理")
@RequestMapping("/api/dept")
public class DeptController {

    private final DeptService deptService;
    private static final String ENTITY_NAME = "部门";

    @Operation(summary = "导出部门数据")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('dept:list')")
    public void exportDept(HttpServletResponse response, DeptQueryCriteria criteria) throws Exception {
        DeptQueryCriteria exportCriteria = criteria == null ? new DeptQueryCriteria() : criteria;
        exportCriteria.setPermission(DataScopePermissions.DEPT_LIST);
        deptService.download(deptService.queryAll(exportCriteria, false), response);
    }

    @Operation(summary = "查询部门")
    @GetMapping
    @PreAuthorize("@el.check('user:list','user:add','user:edit','dept:list','dept:add','dept:edit','roles:list','roles:edit')")
    public ResponseEntity<PageResult<DeptDto>> queryDept(DeptQueryCriteria criteria,
                                                         @RequestParam(defaultValue = "false") Boolean tree) throws Exception {
        List<DeptDto> depts = Boolean.TRUE.equals(tree)
                ? deptService.queryTree(criteria)
                : deptService.queryAll(criteria, true);
        return new ResponseEntity<>(PageUtil.toPage(depts, depts.size()), HttpStatus.OK);
    }

    @Operation(summary = "查询部门:根据ID获取同级与上级数据")
    @PostMapping("/superior")
    @PreAuthorize("@el.check('user:list','user:add','user:edit','dept:list','dept:add','dept:edit','roles:list','roles:edit')")
    public ResponseEntity<Object> getDeptSuperior(@RequestBody List<Long> ids,
                                                  @RequestParam(defaultValue = "false") Boolean exclude,
                                                  @RequestParam(required = false) String permission) {
        return new ResponseEntity<>(deptService.getSuperiorTree(ids, exclude, permission), HttpStatus.OK);
    }

    @Log("新增部门")
    @Operation(summary = "新增部门")
    @PostMapping
    @PreAuthorize("@el.check('dept:add')")
    public ResponseEntity<Object> createDept(@Validated @RequestBody Dept resources) {
        if (resources.getId() != null) {
            throw new BadRequestException("新增" + ENTITY_NAME + "不能包含 ID");
        }
        deptService.create(resources);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log("修改部门")
    @Operation(summary = "修改部门")
    @PutMapping
    @PreAuthorize("@el.check('dept:edit')")
    public ResponseEntity<Object> updateDept(@Validated(Dept.Update.class) @RequestBody Dept resources) {
        deptService.update(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除部门")
    @Operation(summary = "删除部门")
    @DeleteMapping
    @PreAuthorize("@el.check('dept:del')")
    public ResponseEntity<Object> deleteDept(@RequestBody Set<Long> ids) {
        deptService.deleteByIds(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

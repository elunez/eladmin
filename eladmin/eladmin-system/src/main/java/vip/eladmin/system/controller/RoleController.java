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
import vip.eladmin.common.annotation.AllowedSortFields;
import vip.eladmin.common.annotation.Log;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.RoleUserService;
import vip.eladmin.system.model.resp.RoleDto;
import vip.eladmin.system.model.query.RoleQueryCriteria;
import vip.eladmin.system.model.query.RoleUserQueryCriteria;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.RoleUserVo;
import vip.eladmin.common.model.PageResult;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 系统角色管理接口
 *
 * @author Zheng Jie
 * @date 2018-12-03
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "系统：角色管理")
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;
    private final RoleUserService roleUserService;
    private final AuthorizationService authorizationService;

    private static final String ENTITY_NAME = "角色";

    @Operation(summary = "获取单个role")
    @GetMapping(value = "/{id}")
    @PreAuthorize("@el.check('roles:list')")
    public ResponseEntity<RoleDto> findRoleById(@PathVariable Long id) {
        return new ResponseEntity<>(roleService.findById(id), HttpStatus.OK);
    }

    @Operation(summary = "导出角色数据")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('roles:list')")
    public void exportRole(HttpServletResponse response, RoleQueryCriteria criteria) throws IOException {
        roleService.download(roleService.queryAll(criteria), response);
    }

    @Operation(summary = "返回全部的角色")
    @GetMapping(value = "/all")
    @PreAuthorize("@el.check('roles:list')")
    public ResponseEntity<List<RoleDto>> queryAllRole() {
        return new ResponseEntity<>(roleService.queryAll(), HttpStatus.OK);
    }

    @Operation(summary = "返回当前用户允许分配的目标角色列表")
    @GetMapping(value = "/assignable")
    @PreAuthorize("@el.check('user:add','user:edit','user:assignRole','roles:list')")
    public ResponseEntity<List<RoleSmallDto>> queryAssignableRoles() {
        User operator = authorizationService.getCurrentOperator();
        return new ResponseEntity<>(authorizationService.getAssignableRoles(operator), HttpStatus.OK);
    }

    @Operation(summary = "获取可选数据范围枚举")
    @GetMapping(value = "/data-scopes")
    @PreAuthorize("@el.check('roles:list')")
    public ResponseEntity<List<Map<String, String>>> getDataScopeOptions() {
        return new ResponseEntity<>(DataScopePermissions.getDataScopeOptions(), HttpStatus.OK);
    }

    @Operation(summary = "查询角色")
    @GetMapping
    @PreAuthorize("@el.check('roles:list')")
    public ResponseEntity<PageResult<RoleDto>> queryRole(RoleQueryCriteria criteria,
            @AllowedSortFields({"id", "createTime", "updateTime", "name", "code", "dataScope", "description"})
            Pageable pageable) {
        return new ResponseEntity<>(roleService.queryAll(criteria, pageable), HttpStatus.OK);
    }

    @Log("新增角色")
    @Operation(summary = "一站式新增角色（首版仅超级管理员维护）")
    @PostMapping
    @PreAuthorize("@el.check('roles:add')")
    public ResponseEntity<Object> createRole(@Validated @RequestBody Role resources) {
        authorizationService.requireAdmin(authorizationService.getCurrentOperator());
        if (resources.getId() != null) {
            throw new BadRequestException("新增" + ENTITY_NAME + "不能包含 ID");
        }
        roleService.create(resources);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log("修改角色")
    @Operation(summary = "一站式修改角色（首版仅超级管理员维护）")
    @PutMapping
    @PreAuthorize("@el.check('roles:edit')")
    public ResponseEntity<Object> updateRole(@Validated(Role.Update.class) @RequestBody Role resources) {
        authorizationService.requireAdmin(authorizationService.getCurrentOperator());
        roleService.update(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除角色")
    @Operation(summary = "删除角色（首版仅超级管理员维护）")
    @DeleteMapping
    @PreAuthorize("@el.check('roles:del')")
    public ResponseEntity<Object> deleteRole(@RequestBody Set<Long> ids) {
        authorizationService.requireAdmin(authorizationService.getCurrentOperator());
        if (ids == null || ids.isEmpty()) {
            throw new BadRequestException("请选择需要删除的角色");
        }
        roleService.verification(ids);
        roleService.delete(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Operation(summary = "分页查询已关联指定角色的用户")
    @GetMapping(value = "/{roleId}/users")
    @PreAuthorize("@el.check('roles:list','user:list','user:assignRole')")
    public ResponseEntity<PageResult<RoleUserVo>> queryAllocatedUsers(
            @PathVariable Long roleId,
            RoleUserQueryCriteria criteria,
            @AllowedSortFields({"id", "username", "nickName", "enabled", "createTime"})
            Pageable pageable) {
        return new ResponseEntity<>(roleUserService.queryAllocatedUsers(roleId, criteria, pageable), HttpStatus.OK);
    }

    @Operation(summary = "分页查询未关联指定角色的可选用户")
    @GetMapping(value = "/{roleId}/unallocated-users")
    @PreAuthorize("@el.check('user:assignRole')")
    public ResponseEntity<PageResult<RoleUserVo>> queryUnallocatedUsers(
            @PathVariable Long roleId,
            RoleUserQueryCriteria criteria,
            @AllowedSortFields({"id", "username", "nickName", "enabled", "createTime"})
            Pageable pageable) {
        return new ResponseEntity<>(roleUserService.queryUnallocatedUsers(roleId, criteria, pageable), HttpStatus.OK);
    }

    @Log("角色分配用户")
    @Operation(summary = "批量为角色关联用户")
    @PostMapping(value = "/{roleId}/users")
    @PreAuthorize("@el.check('user:assignRole')")
    public ResponseEntity<Object> assignRoleUsers(@PathVariable Long roleId, @RequestBody Set<Long> userIds) {
        roleUserService.assignUsers(roleId, userIds);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Log("角色取消用户授权")
    @Operation(summary = "批量取消角色关联的用户")
    @DeleteMapping(value = "/{roleId}/users")
    @PreAuthorize("@el.check('user:assignRole')")
    public ResponseEntity<Object> cancelRoleUsers(@PathVariable Long roleId, @RequestBody Set<Long> userIds) {
        roleUserService.cancelUsers(roleId, userIds);
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

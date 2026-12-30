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
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.config.properties.RsaProperties;
import vip.eladmin.common.constant.SysConfigKeys;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.UserImportResultVo;
import vip.eladmin.system.model.req.UserPassVo;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.service.VerifyService;
import vip.eladmin.system.model.resp.PasswordResetResult;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.model.query.UserQueryCriteria;
import vip.eladmin.system.model.req.UserRolesAssignDto;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.RsaUtils;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.system.enums.CodeEnum;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;

/**
 * 系统用户管理接口
 *
 * @author Zheng Jie
 * @date 2018-11-23
 */
@Tag(name = "系统：用户管理")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private static final String ENTITY_NAME = "用户";

    private final PasswordEncoder passwordEncoder;
    private final UserService userService;
    private final AuthorizationService authorizationService;
    private final VerifyService verificationCodeService;
    private final ConfigApi configApi;

    @Operation(summary = "导出用户数据")
    @GetMapping(value = "/download")
    @PreAuthorize("@el.check('user:list')")
    public void exportUser(HttpServletResponse response, UserQueryCriteria criteria) throws IOException {
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = prepareUserListQuery(operator, criteria);
        List<UserDto> users = scope.isDenied() ? Collections.emptyList() : userService.queryAll(criteria);
        userService.download(users, response);
    }

    @Operation(summary = "下载用户导入模板")
    @GetMapping(value = "/import/template")
    @PreAuthorize("@el.check('user:add')")
    public void downloadImportTemplate(HttpServletResponse response) throws IOException {
        userService.downloadImportTemplate(response);
    }

    @Log("导入用户")
    @Operation(summary = "批量导入用户")
    @PostMapping(value = "/import")
    @PreAuthorize("@el.check('user:add')")
    public ResponseEntity<UserImportResultVo> importUsers(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "updateSupport", defaultValue = "false") boolean updateSupport) {
        return new ResponseEntity<>(userService.importUsers(file, updateSupport), HttpStatus.OK);
    }

    @Operation(summary = "查询用户")
    @GetMapping
    @PreAuthorize("@el.check('user:list')")
    public ResponseEntity<PageResult<UserDto>> queryUser(UserQueryCriteria criteria,
            @AllowedSortFields({"id", "createTime", "updateTime", "username", "nickName", "email", "phone",
                    "gender", "enabled", "dept.id", "dept.name"})
            Pageable pageable) {
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = prepareUserListQuery(operator, criteria);
        if (scope.isDenied()) {
            return new ResponseEntity<>(PageUtil.noData(), HttpStatus.OK);
        }
        PageResult<UserDto> result = userService.queryAll(criteria, pageable);
        authorizationService.populateUserActionFlags(operator, result.getContent());
        return new ResponseEntity<>(result, HttpStatus.OK);
    }

    /**
     * 预处理用户列表查询条件：将左侧选中的部门展开为部门及全部子部门集合，并解析当前用户的 {@code user:list} 数据范围
     *
     * @param operator 当前操作人
     * @param criteria 用户查询条件
     * @return 当前用户在 {@code user:list} 下的聚合数据范围
     */
    private ActionDataScope prepareUserListQuery(User operator, UserQueryCriteria criteria) {
        Set<Long> filterDeptIds = criteria.getDeptId() == null
                ? Collections.emptySet()
                : authorizationService.expandDeptAndChildren(criteria.getDeptId());
        criteria.setDeptIds(filterDeptIds);
        return authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST);
    }

    @Log("新增用户")
    @Operation(summary = "新增用户")
    @PostMapping
    @PreAuthorize("@el.check('user:add')")
    public ResponseEntity<Object> createUser(@Validated @RequestBody User resources) {
        if (resources.getId() != null) {
            throw new BadRequestException("新增" + ENTITY_NAME + "不能包含 ID");
        }
        // 使用系统参数配置的默认初始密码
        String initPassword = configApi.getValue(SysConfigKeys.USER_INIT_PASSWORD, "123456");
        resources.setPassword(passwordEncoder.encode(initPassword));
        userService.create(resources);
        return new ResponseEntity<>(HttpStatus.CREATED);
    }

    @Log("修改用户")
    @Operation(summary = "修改用户")
    @PutMapping
    @PreAuthorize("@el.check('user:edit')")
    public ResponseEntity<Object> updateUser(@Validated(User.Update.class) @RequestBody User resources) throws Exception {
        userService.update(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("分配用户角色")
    @Operation(summary = "独立分配用户角色")
    @PutMapping(value = "/{id}/roles")
    @PreAuthorize("@el.check('user:assignRole')")
    public ResponseEntity<Object> assignUserRoles(@PathVariable Long id,
                                                  @Validated @RequestBody UserRolesAssignDto body) {
        userService.assignRoles(id, body.getRoleIds());
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("修改用户：个人中心")
    @Operation(summary = "修改用户：个人中心")
    @PutMapping(value = "center")
    public ResponseEntity<Object> centerUser(@Validated(User.Update.class) @RequestBody User resources) {
        if (!resources.getId().equals(SecurityUtils.getCurrentUserId())) {
            throw new BadRequestException("不能修改他人资料");
        }
        userService.updateCenter(resources);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @Log("删除用户")
    @Operation(summary = "删除用户")
    @DeleteMapping
    @PreAuthorize("@el.check('user:del')")
    public ResponseEntity<Object> deleteUser(@RequestBody Set<Long> ids) {
        userService.delete(ids);
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Operation(summary = "修改密码")
    @PostMapping(value = "/updatePass")
    public ResponseEntity<Object> updateUserPass(@RequestBody UserPassVo passVo) throws Exception {
        String oldPass = RsaUtils.decryptByPrivateKey(RsaProperties.privateKey, passVo.getOldPass());
        String newPass = RsaUtils.decryptByPrivateKey(RsaProperties.privateKey, passVo.getNewPass());
        UserDto user = userService.findByName(SecurityUtils.getCurrentUsername());
        if (user == null || !SecurityUtils.getCurrentUserId().equals(user.getId())
                || !Boolean.TRUE.equals(user.getEnabled()) || !passwordEncoder.matches(oldPass, user.getPassword())) {
            throw new BadRequestException("修改失败，旧密码错误");
        }
        if (passwordEncoder.matches(newPass, user.getPassword())) {
            throw new BadRequestException("新密码不能与旧密码相同");
        }
        userService.updatePass(user, passwordEncoder.encode(newPass));
        return new ResponseEntity<>(HttpStatus.OK);
    }

    @Operation(summary = "重置密码")
    @PutMapping(value = "/resetPwd")
    @PreAuthorize("@el.check('user:resetPwd')")
    public ResponseEntity<List<PasswordResetResult>> resetPwd(@RequestBody Set<Long> ids, HttpServletResponse response) {
        List<PasswordResetResult> result = userService.resetPwd(ids);
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        return ResponseEntity.ok(result);
    }

    @Operation(summary = "修改头像")
    @PostMapping(value = "/updateAvatar")
    public ResponseEntity<Object> updateUserAvatar(@RequestParam MultipartFile avatar) {
        return new ResponseEntity<>(userService.updateAvatar(avatar), HttpStatus.OK);
    }

    @Log(value = "修改邮箱", excludeParams = {"code"})
    @Operation(summary = "修改邮箱")
    @PostMapping(value = "/updateEmail/{code}")
    public ResponseEntity<Object> updateUserEmail(@PathVariable String code, @RequestBody User user) throws Exception {
        String password = RsaUtils.decryptByPrivateKey(RsaProperties.privateKey, user.getPassword());
        UserDto userDto = userService.findByName(SecurityUtils.getCurrentUsername());
        if (!passwordEncoder.matches(password, userDto.getPassword())) {
            throw new BadRequestException("密码错误");
        }
        verificationCodeService.validated(CodeEnum.EMAIL_RESET_EMAIL_CODE.getKey() + user.getEmail(), code);
        userService.updateEmail(userDto.getUsername(), user.getEmail());
        return new ResponseEntity<>(HttpStatus.OK);
    }
}

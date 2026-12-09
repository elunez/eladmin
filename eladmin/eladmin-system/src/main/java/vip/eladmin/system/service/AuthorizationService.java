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
package vip.eladmin.system.service;

import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.common.model.ActionDataScope;
import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 统一授权与数据范围决策服务
 */
public interface AuthorizationService {

    /**
     * 获取当前登录操作人（完整用户记录）
     *
     * @return 当前登录用户实体
     */
    User getCurrentOperator();

    /**
     * 判断是否为超级管理员
     *
     * @param operator 待判断用户
     * @return true 表示超级管理员
     */
    boolean isAdmin(User operator);

    /**
     * 判断指定角色集合中是否包含超级管理员角色（{@code super_admin}）
     *
     * @param roles 角色集合
     * @return 包含超级管理员角色返回 true
     */
    boolean isAdminRoles(Collection<Role> roles);

    /**
     * 校验必须为超级管理员（角色、菜单定义维护约束）
     *
     * @param operator 当前操作人
     */
    void requireAdmin(User operator);

    /**
     * 判断操作人是否具备指定功能权限码
     *
     * @param operator   当前操作人
     * @param permission 操作权限码
     * @return 拥有该权限返回 true
     */
    boolean hasPermission(User operator, String permission);

    /**
     * 按操作权限码解析指定用户的数据范围（仅聚合拥有该操作权限的角色）
     *
     * @param operator   当前操作人
     * @param permission 操作权限码
     * @return 聚合后的数据范围快照
     */
    ActionDataScope resolveScope(User operator, String permission);

    /**
     * 获取操作人可分配的目标角色 ID 白名单集合
     *
     * @param operator 当前操作人
     * @return 允许分配的角色 ID 集合
     */
    Set<Long> getAssignableRoleIds(User operator);

    /**
     * 获取操作人可分配的目标角色列表（供用户分配角色 / 创建用户下拉使用）
     *
     * @param operator 当前操作人
     * @return 可分配角色摘要列表
     */
    List<RoleSmallDto> getAssignableRoles(User operator);

    /**
     * 展开指定部门及其全部下属子部门 ID（含自身）
     *
     * @param rootDeptId 起始部门 ID
     * @return 部门及全部后代部门 ID 集合
     */
    Set<Long> expandDeptAndChildren(Long rootDeptId);

    /**
     * 校验新增用户（部门权限 + 可选初始角色白名单）
     *
     * @param operator 当前操作人
     * @param newUser  待新增的用户实体
     */
    void checkUserCreate(User operator, User newUser);

    /**
     * 校验编辑用户基础信息（不修改角色）
     *
     * @param operator            当前操作人
     * @param existingTarget      数据库中的原用户记录
     * @param existingTargetRoles 目标用户当前持有的角色集合
     * @param updatedUser         提交更新的用户数据
     */
    void checkUserUpdate(User operator, User existingTarget, Collection<Role> existingTargetRoles, User updatedUser);

    /**
     * 校验独立分配用户角色
     *
     * @param operator            当前操作人
     * @param existingTarget      目标用户记录
     * @param existingTargetRoles 目标用户当前持有的角色集合
     * @param newRoleIds          待分配的新角色 ID 集合
     */
    void checkUserAssignRoles(User operator, User existingTarget, Collection<Role> existingTargetRoles, Set<Long> newRoleIds);

    /**
     * 校验删除用户
     *
     * @param operator 当前操作人
     * @param targets  待删除的目标用户列表
     */
    void checkUserDelete(User operator, List<User> targets);

    /**
     * 校验重置用户密码
     *
     * @param operator 当前操作人
     * @param targets  待重置密码的目标用户列表
     */
    void checkUserResetPwd(User operator, List<User> targets);

    /**
     * 为用户列表填充每行的行级操作标记（canEdit / canDelete / canAssignRole / canResetPwd）
     *
     * @param operator 当前操作人
     * @param users    用户 DTO 列表
     */
    void populateUserActionFlags(User operator, List<UserDto> users);
}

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
package vip.eladmin.system.service.impl;

import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.convert.RoleSmallMapper;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.api.DataScopeProvider;
import vip.eladmin.common.enums.DataScopeEnum;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 统一授权与数据范围决策服务实现：
 * 每个角色配置一个数据范围，解析时严格按「操作权限码」筛选拥有该权限的角色再求并集，
 * 既零业务配置耦合，又彻底避免“全公司只读 + 本部门编辑”多角色叠加时的跨操作权限污染。
 */
@Service
@RequiredArgsConstructor
public class AuthorizationServiceImpl implements AuthorizationService, DataScopeProvider {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DeptRepository deptRepository;
    private final RoleSmallMapper roleSmallMapper;

    /**
     * 获取当前登录操作人对应的完整用户记录，用户不存在时抛出业务异常
     *
     * @return 当前登录用户
     */
    @Override
    public User getCurrentOperator() {
        String username = SecurityUtils.getCurrentUsername();
        User operator = userRepository.findByUsername(username);
        if (operator == null) {
            throw new BadRequestException("当前登录用户不存在");
        }
        return operator;
    }

    /**
     * 判断指定用户是否为超级管理员（以是否持有 {@code super_admin} 角色为准）
     *
     * @param operator 待判断的操作人
     * @return 为超级管理员返回 true
     */
    @Override
    public boolean isAdmin(User operator) {
        if (operator == null) {
            return false;
        }
        Set<Role> loadedRoles = operator.getRoles();
        if (loadedRoles != null && !loadedRoles.isEmpty()) {
            boolean allHaveCode = true;
            for (Role role : loadedRoles) {
                if (role == null) {
                    continue;
                }
                if (Role.isSuperAdminCode(role.getCode())) {
                    return true;
                }
                if (StringUtils.isBlank(role.getCode())) {
                    allHaveCode = false;
                }
            }
            if (allHaveCode) {
                return false;
            }
        }
        if (operator.getId() == null) {
            return false;
        }
        return isAdminRoles(roleRepository.findByUserId(operator.getId()));
    }

    /**
     * 判断指定角色集合中是否包含超级管理员角色（{@code super_admin}）
     *
     * @param roles 角色集合
     * @return 包含超级管理员角色返回 true
     */
    @Override
    public boolean isAdminRoles(Collection<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (Role role : roles) {
            if (role != null && Role.isSuperAdminCode(role.getCode())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 校验操作人必须为超级管理员，否则抛出无权限异常
     *
     * @param operator 当前操作人
     */
    @Override
    public void requireAdmin(User operator) {
        if (!isAdmin(operator)) {
            throw new BadRequestException("仅超级管理员可维护角色、菜单定义与授权规则");
        }
    }

    /**
     * 判断操作人是否拥有指定权限码（超级管理员默认拥有全部权限）
     *
     * @param operator   当前操作人
     * @param permission 操作权限码
     * @return 拥有该权限返回 true
     */
    @Override
    public boolean hasPermission(User operator, String permission) {
        if (operator == null || StringUtils.isBlank(permission)) {
            return false;
        }
        if (isAdmin(operator)) {
            return true;
        }
        Set<Role> roles = roleRepository.findByUserId(operator.getId());
        return roles != null && roles.stream().anyMatch(role -> roleHasPermission(role, permission));
    }

    /**
     * 解析当前登录用户在指定操作权限下的数据范围；未登录或异常时降级为拒绝访问
     *
     * @param permission 操作权限码
     * @return 聚合后的数据范围快照
     */
    @Override
    public ActionDataScope resolveCurrentScope(String permission) {
        try {
            String username = SecurityUtils.getCurrentUsername();
            if (StringUtils.isBlank(username)) {
                return ActionDataScope.denied(permission, null);
            }
            User operator = userRepository.findByUsername(username);
            return resolveScope(operator, permission);
        } catch (Exception ignored) {
            return ActionDataScope.denied(permission, null);
        }
    }

    /**
     * 解析指定用户在某操作权限下的数据范围（超管直接返回全部数据范围）
     *
     * @param operator   操作人
     * @param permission 操作权限码
     * @return 聚合后的数据范围快照
     */
    @Override
    public ActionDataScope resolveScope(User operator, String permission) {
        if (operator == null || StringUtils.isBlank(permission)) {
            return ActionDataScope.denied(permission, null);
        }
        if (isAdmin(operator)) {
            return ActionDataScope.all(permission, operator.getId(), operator.getUsername());
        }
        Set<Role> roles = roleRepository.findByUserId(operator.getId());
        if (roles == null || roles.isEmpty()) {
            return ActionDataScope.denied(permission, operator.getId(), operator.getUsername());
        }
        return resolveScopeFromRoles(operator, roles, permission);
    }

    /**
     * 从操作人已有角色中筛选包含目标权限码的角色，并按规则合并它们的数据范围
     *
     * @param operator   操作人
     * @param roles      操作人拥有的全部角色（含菜单权限）
     * @param permission 操作权限码
     * @return 合并后的数据范围快照
     */
    private ActionDataScope resolveScopeFromRoles(User operator, Collection<Role> roles, String permission) {
        List<Role> eligibleRoles = roles.stream()
                .filter(role -> roleHasPermission(role, permission))
                .collect(Collectors.toList());
        if (eligibleRoles.isEmpty()) {
            return ActionDataScope.denied(permission, operator.getId(), operator.getUsername());
        }

        Long operatorDeptId = getUserDeptId(operator);
        Set<Long> deptIds = new LinkedHashSet<>();
        Set<Long> customRoleIds = new LinkedHashSet<>();
        boolean needDeptAndChild = false;
        boolean self = false;

        for (Role role : eligibleRoles) {
            DataScopeEnum scopeEnum = DataScopeEnum.find(role.getDataScope());
            if (scopeEnum == null) {
                continue;
            }
            switch (scopeEnum) {
                case ALL:
                    return ActionDataScope.all(permission, operator.getId(), operator.getUsername());
                case DEPT_AND_CHILD:
                    needDeptAndChild = true;
                    break;
                case DEPT:
                    if (operatorDeptId != null) {
                        deptIds.add(operatorDeptId);
                    }
                    break;
                case CUSTOM:
                    if (role.getId() != null) {
                        customRoleIds.add(role.getId());
                    }
                    break;
                case SELF:
                    self = true;
                    break;
                default:
                    break;
            }
        }

        if (!customRoleIds.isEmpty()) {
            Set<Long> customDeptIds = roleRepository.findDeptIdsByRoleIds(customRoleIds);
            if (customDeptIds != null) {
                customDeptIds.stream().filter(Objects::nonNull).forEach(deptIds::add);
            }
        }
        if (needDeptAndChild && operatorDeptId != null) {
            deptIds.addAll(expandDeptAndChildren(operatorDeptId));
        }
        return ActionDataScope.of(permission, operator.getId(), operator.getUsername(), deptIds, self);
    }

    /**
     * 获取操作人允许分配的目标角色 ID 集合（超管返回系统内全部角色 ID）
     *
     * @param operator 当前操作人
     * @return 可分配角色 ID 集合
     */
    @Override
    public Set<Long> getAssignableRoleIds(User operator) {
        if (operator == null) {
            return Collections.emptySet();
        }
        if (isAdmin(operator)) {
            List<Role> allRoles = roleRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
            if (allRoles == null || allRoles.isEmpty()) {
                return Collections.emptySet();
            }
            return allRoles.stream().map(Role::getId).filter(Objects::nonNull)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        Set<Role> roles = roleRepository.findByUserId(operator.getId());
        return getAssignableRoleIdsFromRoles(roles);
    }

    /**
     * 汇总操作人名下各角色配置的可分配角色白名单并求并集
     *
     * @param operatorRoles 操作人拥有的角色集合
     * @return 合并后的可分配角色 ID 集合
     */
    private Set<Long> getAssignableRoleIdsFromRoles(Collection<Role> operatorRoles) {
        if (operatorRoles == null || operatorRoles.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> assignableIds = new LinkedHashSet<>();
        for (Role role : operatorRoles) {
            if (role == null) {
                continue;
            }
            if (role.getAssignableRoleIds() != null && !role.getAssignableRoleIds().isEmpty()) {
                role.getAssignableRoleIds().stream().filter(Objects::nonNull).forEach(assignableIds::add);
            } else {
                assignableIds.addAll(Role.parseIdList(role.getAssignableRoleIdsRaw()));
            }
        }
        return assignableIds;
    }

    /**
     * 获取操作人可分配的角色摘要列表，供用户创建或独立分配角色下拉框使用
     *
     * @param operator 当前操作人
     * @return 允许分配的角色摘要列表
     */
    @Override
    public List<RoleSmallDto> getAssignableRoles(User operator) {
        if (operator == null) {
            return Collections.emptyList();
        }
        List<Role> allRoles = roleRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        if (allRoles == null || allRoles.isEmpty()) {
            return Collections.emptyList();
        }
        if (isAdmin(operator)) {
            return roleSmallMapper.toDto(allRoles);
        }
        if (!hasPermission(operator, DataScopePermissions.USER_ASSIGN_ROLE)) {
            return Collections.emptyList();
        }
        Set<Long> assignableIds = getAssignableRoleIds(operator);
        if (assignableIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Role> allowed = allRoles.stream()
                .filter(role -> role != null && assignableIds.contains(role.getId()))
                .collect(Collectors.toList());
        return roleSmallMapper.toDto(allowed);
    }

    /**
     * 按广度优先遍历展开指定部门及其全部下级子部门 ID 集合（含自身）
     *
     * @param rootDeptId 起始部门 ID
     * @return 起始部门及全部后代部门 ID 集合
     */
    @Override
    public Set<Long> expandDeptAndChildren(Long rootDeptId) {
        if (rootDeptId == null) {
            return Collections.emptySet();
        }
        List<Dept> allDepts = deptRepository.findAll();
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        if (allDepts != null) {
            for (Dept dept : allDepts) {
                if (dept != null && dept.getId() != null && dept.getPid() != null) {
                    childrenMap.computeIfAbsent(dept.getPid(), key -> new ArrayList<>()).add(dept.getId());
                }
            }
        }
        Set<Long> result = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootDeptId);
        result.add(rootDeptId);
        while (!queue.isEmpty()) {
            Long current = queue.poll();
            List<Long> children = childrenMap.get(current);
            if (children != null) {
                for (Long childId : children) {
                    if (result.add(childId)) {
                        queue.add(childId);
                    }
                }
            }
        }
        return result;
    }

    /**
     * 校验新增用户的部门权限及可选的初始角色分配权限与白名单范围
     *
     * @param operator 当前操作人
     * @param newUser  待新增的用户对象
     */
    @Override
    public void checkUserCreate(User operator, User newUser) {
        if (newUser == null || newUser.getDept() == null || newUser.getDept().getId() == null) {
            throw new BadRequestException("请选择用户所属部门");
        }
        Long targetDeptId = newUser.getDept().getId();
        Set<Long> requestedRoleIds = extractAndValidateRoleIds(newUser.getRoles());

        if (isAdmin(operator)) {
            return;
        }
        Set<Role> operatorRoles = roleRepository.findByUserId(operator.getId());
        ActionDataScope addScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_ADD);
        if (!addScope.allowsDept(targetDeptId)) {
            throw new BadRequestException("没有权限在该部门下新增用户");
        }
        if (!requestedRoleIds.isEmpty()) {
            ActionDataScope assignScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_ASSIGN_ROLE);
            if (!assignScope.allowsDept(targetDeptId)) {
                throw new BadRequestException("没有权限在该部门下为用户分配角色");
            }
            Set<Long> assignableRoleIds = getAssignableRoleIdsFromRoles(operatorRoles);
            if (!assignableRoleIds.containsAll(requestedRoleIds)) {
                throw new BadRequestException("所选角色超出当前允许分配的角色白名单");
            }
        }
    }

    /**
     * 校验修改用户的基础信息、部门迁移范围以及目标用户角色白名单约束
     *
     * @param operator            当前操作人
     * @param existingTarget      数据库中的原用户记录
     * @param existingTargetRoles 目标用户当前已持有的角色集合
     * @param updatedUser         提交更新的用户数据
     */
    @Override
    public void checkUserUpdate(User operator, User existingTarget, Collection<Role> existingTargetRoles, User updatedUser) {
        if (existingTarget == null || updatedUser == null) {
            throw new BadRequestException("用户不存在");
        }
        if (updatedUser.getDept() == null || updatedUser.getDept().getId() == null) {
            throw new BadRequestException("请选择用户所属部门");
        }
        Long oldDeptId = getUserDeptId(existingTarget);
        Long newDeptId = updatedUser.getDept().getId();
        boolean isSelf = Objects.equals(operator.getId(), existingTarget.getId());
        boolean deptChanged = !Objects.equals(oldDeptId, newDeptId);

        if (isSelf && !Objects.equals(existingTarget.getEnabled(), updatedUser.getEnabled())) {
            throw new BadRequestException("不能修改自己的启用状态");
        }
        boolean targetIsAdmin = isAdminRoles(existingTargetRoles);
        if (targetIsAdmin && Boolean.TRUE.equals(existingTarget.getEnabled())
                && !Boolean.TRUE.equals(updatedUser.getEnabled())) {
            if (userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE) <= 1) {
                throw new BadRequestException("系统至少保留一个启用状态的超级管理员账号");
            }
        }
        if (isAdmin(operator)) {
            return;
        }
        if (isSelf && deptChanged) {
            throw new BadRequestException("不能修改自己的所属部门");
        }
        if (targetIsAdmin) {
            throw new BadRequestException("没有权限修改超级管理员账号");
        }

        Set<Role> operatorRoles = roleRepository.findByUserId(operator.getId());
        ActionDataScope editScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_EDIT);
        if (isSelf) {
            if (!editScope.allowsUserRecord(existingTarget.getId(), oldDeptId)) {
                throw new BadRequestException("没有权限修改当前用户");
            }
            return;
        }

        Set<Long> assignableRoleIds = getAssignableRoleIdsFromRoles(operatorRoles);
        if (!canManageTargetRoles(existingTargetRoles, assignableRoleIds)) {
            throw new BadRequestException("目标用户持有超出可管理白名单的角色，无法修改");
        }
        if (!editScope.allowsDept(oldDeptId)) {
            throw new BadRequestException("没有权限修改该部门下的用户");
        }
        if (deptChanged && !editScope.allowsDept(newDeptId)) {
            throw new BadRequestException("没有权限将用户调整至目标部门");
        }
    }

    /**
     * 校验为目标用户独立分配角色的权限、数据范围及新旧角色白名单约束
     *
     * @param operator            当前操作人
     * @param existingTarget      目标用户记录
     * @param existingTargetRoles 目标用户当前已持有的角色集合
     * @param newRoleIds          待分配的新角色 ID 集合
     */
    @Override
    public void checkUserAssignRoles(User operator, User existingTarget, Collection<Role> existingTargetRoles, Set<Long> newRoleIds) {
        if (existingTarget == null) {
            throw new BadRequestException("用户不存在");
        }
        if (Objects.equals(operator.getId(), existingTarget.getId())) {
            throw new BadRequestException("不能修改自己的角色");
        }
        List<Role> validatedNewRoles = validateRoleIdSet(newRoleIds);
        Set<Long> validatedNewRoleIds = validatedNewRoles.stream()
                .map(Role::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        boolean targetIsAdmin = isAdminRoles(existingTargetRoles);
        if (targetIsAdmin && Boolean.TRUE.equals(existingTarget.getEnabled()) && !isAdminRoles(validatedNewRoles)) {
            if (userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE) <= 1) {
                throw new BadRequestException("系统至少保留一个启用状态的超级管理员账号");
            }
        }

        if (isAdmin(operator)) {
            return;
        }
        if (targetIsAdmin) {
            throw new BadRequestException("没有权限修改超级管理员角色");
        }

        Set<Role> operatorRoles = roleRepository.findByUserId(operator.getId());
        ActionDataScope assignScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_ASSIGN_ROLE);
        if (!assignScope.allowsDept(getUserDeptId(existingTarget))) {
            throw new BadRequestException("没有权限为该部门下的用户分配角色");
        }
        Set<Long> assignableRoleIds = getAssignableRoleIdsFromRoles(operatorRoles);
        if (!canManageTargetRoles(existingTargetRoles, assignableRoleIds)) {
            throw new BadRequestException("目标用户持有超出可分配白名单的角色，无法重新分配");
        }
        if (!assignableRoleIds.containsAll(validatedNewRoleIds)) {
            throw new BadRequestException("所选角色超出当前允许分配的角色白名单");
        }
    }

    /**
     * 校验批量删除用户的权限，禁止删除本人、超管、越界部门用户或持有超白名单角色的用户
     *
     * @param operator 当前操作人
     * @param targets  待删除的目标用户列表
     */
    @Override
    public void checkUserDelete(User operator, List<User> targets) {
        if (targets == null || targets.isEmpty()) {
            throw new BadRequestException("请选择需要删除的用户");
        }
        for (User target : targets) {
            if (Objects.equals(operator.getId(), target.getId())) {
                throw new BadRequestException("不能删除当前登录账号");
            }
        }
        Map<Long, Set<Role>> targetRolesMap = new HashMap<>();
        int deletingEnabledAdmins = 0;
        for (User target : targets) {
            Set<Role> targetRoles = target.getId() == null ? Collections.emptySet() : roleRepository.findByUserId(target.getId());
            targetRolesMap.put(target.getId(), targetRoles);
            if (Boolean.TRUE.equals(target.getEnabled()) && isAdminRoles(targetRoles)) {
                deletingEnabledAdmins++;
            }
        }
        if (deletingEnabledAdmins > 0
                && userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE) <= deletingEnabledAdmins) {
            throw new BadRequestException("系统至少保留一个启用状态的超级管理员账号");
        }
        if (isAdmin(operator)) {
            return;
        }
        Set<Role> operatorRoles = roleRepository.findByUserId(operator.getId());
        ActionDataScope delScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_DEL);
        Set<Long> assignableRoleIds = getAssignableRoleIdsFromRoles(operatorRoles);

        for (User target : targets) {
            Set<Role> targetRoles = targetRolesMap.getOrDefault(target.getId(), Collections.emptySet());
            if (isAdminRoles(targetRoles)) {
                throw new BadRequestException("没有权限删除超级管理员：" + target.getUsername());
            }
            if (!delScope.allowsDept(getUserDeptId(target))) {
                throw new BadRequestException("没有权限删除用户：" + target.getUsername());
            }
            if (!canManageTargetRoles(targetRoles, assignableRoleIds)) {
                throw new BadRequestException("目标用户持有超出可管理白名单的角色，不能删除：" + target.getUsername());
            }
        }
    }

    /**
     * 校验批量重置密码的权限，禁止重置本人、超管、越界部门用户或持有超白名单角色的用户密码
     *
     * @param operator 当前操作人
     * @param targets  待重置密码的目标用户列表
     */
    @Override
    public void checkUserResetPwd(User operator, List<User> targets) {
        if (targets == null || targets.isEmpty()) {
            throw new BadRequestException("请选择需要重置密码的用户");
        }
        for (User target : targets) {
            if (Objects.equals(operator.getId(), target.getId())) {
                throw new BadRequestException("不能重置自己的密码，请前往个人中心修改");
            }
        }
        if (isAdmin(operator)) {
            return;
        }
        Set<Role> operatorRoles = roleRepository.findByUserId(operator.getId());
        ActionDataScope resetScope = resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_RESET_PWD);
        Set<Long> assignableRoleIds = getAssignableRoleIdsFromRoles(operatorRoles);

        for (User target : targets) {
            Set<Role> targetRoles = roleRepository.findByUserId(target.getId());
            if (isAdminRoles(targetRoles)) {
                throw new BadRequestException("没有权限重置所选用户的密码");
            }
            if (!resetScope.allowsDept(getUserDeptId(target))) {
                throw new BadRequestException("没有权限重置所选用户的密码");
            }
            if (!canManageTargetRoles(targetRoles, assignableRoleIds)) {
                throw new BadRequestException("没有权限重置所选用户的密码");
            }
        }
    }

    /**
     * 按操作人的分操作数据范围与角色白名单，为列表中的每个用户 DTO 填充行级按钮可用标记
     *
     * @param operator 当前操作人
     * @param users    待填充操作标记的用户 DTO 列表
     */
    @Override
    public void populateUserActionFlags(User operator, List<UserDto> users) {
        if (operator == null || users == null || users.isEmpty()) {
            return;
        }
        boolean admin = isAdmin(operator);
        Set<Role> operatorRoles = admin ? Collections.emptySet() : roleRepository.findByUserId(operator.getId());
        ActionDataScope editScope = admin
                ? ActionDataScope.all(DataScopePermissions.USER_EDIT, operator.getId())
                : resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_EDIT);
        ActionDataScope delScope = admin
                ? ActionDataScope.all(DataScopePermissions.USER_DEL, operator.getId())
                : resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_DEL);
        ActionDataScope assignScope = admin
                ? ActionDataScope.all(DataScopePermissions.USER_ASSIGN_ROLE, operator.getId())
                : resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_ASSIGN_ROLE);
        ActionDataScope resetScope = admin
                ? ActionDataScope.all(DataScopePermissions.USER_RESET_PWD, operator.getId())
                : resolveScopeFromRoles(operator, operatorRoles, DataScopePermissions.USER_RESET_PWD);
        Set<Long> assignableRoleIds = admin ? Collections.emptySet() : getAssignableRoleIdsFromRoles(operatorRoles);

        for (UserDto target : users) {
            if (target == null) {
                continue;
            }
            boolean isSelf = Objects.equals(operator.getId(), target.getId());
            boolean targetIsAdmin = isAdminRoleDtos(target.getRoles());
            if (admin) {
                target.setCanEdit(true);
                target.setCanDelete(!isSelf);
                target.setCanAssignRole(!isSelf);
                target.setCanResetPwd(!isSelf);
                continue;
            }
            if (targetIsAdmin) {
                target.setCanEdit(false);
                target.setCanDelete(false);
                target.setCanAssignRole(false);
                target.setCanResetPwd(false);
                continue;
            }
            Long targetDeptId = getUserDtoDeptId(target);
            boolean rolesAllowed = canManageTargetRoleDtos(target.getRoles(), assignableRoleIds);
            boolean canEdit = isSelf
                    ? editScope.allowsUserRecord(target.getId(), targetDeptId)
                    : (rolesAllowed && editScope.allowsDept(targetDeptId));
            boolean canDelete = !isSelf && rolesAllowed && delScope.allowsDept(targetDeptId);
            boolean canAssignRole = !isSelf && rolesAllowed && assignScope.allowsDept(targetDeptId);
            boolean canResetPwd = !isSelf && rolesAllowed && resetScope.allowsDept(targetDeptId);

            target.setCanEdit(canEdit);
            target.setCanDelete(canDelete);
            target.setCanAssignRole(canAssignRole);
            target.setCanResetPwd(canResetPwd);
        }
    }

    /**
     * 安全提取用户实体的所属部门 ID
     *
     * @param user 用户实体
     * @return 所属部门 ID，未绑定部门时返回 null
     */
    private Long getUserDeptId(User user) {
        return user == null || user.getDept() == null ? null : user.getDept().getId();
    }

    /**
     * 安全提取用户 DTO 的所属部门 ID（优先读取关联的 dept.id，回退读取 deptId）
     *
     * @param user 用户 DTO
     * @return 所属部门 ID
     */
    private Long getUserDtoDeptId(UserDto user) {
        if (user == null) {
            return null;
        }
        if (user.getDept() != null && user.getDept().getId() != null) {
            return user.getDept().getId();
        }
        return user.getDeptId();
    }

    /**
     * 判断单个角色是否绑定了指定的菜单权限码
     *
     * @param role       角色对象（含菜单集合）
     * @param permission 目标权限码
     * @return 包含该权限码返回 true
     */
    private boolean roleHasPermission(Role role, String permission) {
        return role != null && role.getMenus() != null && role.getMenus().stream()
                .anyMatch(menu -> menu != null && permission.equals(menu.getPermission()));
    }

    /**
     * 判断目标用户当前持有的全部角色实体是否均落在操作人的可管理白名单内（无角色用户默认允许管理）
     *
     * @param targetRoles    目标用户已持有的角色集合
     * @param allowedRoleIds 操作人允许管理的角色 ID 白名单
     * @return 允许管理返回 true
     */
    private boolean canManageTargetRoles(Collection<Role> targetRoles, Set<Long> allowedRoleIds) {
        if (targetRoles == null || targetRoles.isEmpty()) {
            return true;
        }
        if (allowedRoleIds == null || allowedRoleIds.isEmpty()) {
            return false;
        }
        for (Role role : targetRoles) {
            if (role == null || role.getId() == null || !allowedRoleIds.contains(role.getId())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 判断用户 DTO 中持有的全部角色摘要是否均落在操作人的可管理白名单内（无角色用户默认允许管理）
     *
     * @param targetRoles    目标用户 DTO 上的角色集合
     * @param allowedRoleIds 操作人允许管理的角色 ID 白名单
     * @return 允许管理返回 true
     */
    private boolean isAdminRoleDtos(Collection<RoleSmallDto> roles) {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (RoleSmallDto role : roles) {
            if (role != null && Role.isSuperAdminCode(role.getCode())) {
                return true;
            }
        }
        return false;
    }

    private boolean canManageTargetRoleDtos(Collection<RoleSmallDto> targetRoles, Set<Long> allowedRoleIds) {
        if (targetRoles == null || targetRoles.isEmpty()) {
            return true;
        }
        if (allowedRoleIds == null || allowedRoleIds.isEmpty()) {
            return false;
        }
        for (RoleSmallDto role : targetRoles) {
            if (role == null || role.getId() == null || !allowedRoleIds.contains(role.getId())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 从角色实体集合中提取角色 ID 并校验所有角色均真实存在
     *
     * @param roles 提交的角色实体集合
     * @return 校验通过的角色 ID 集合
     */
    private Set<Long> extractAndValidateRoleIds(Set<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> roleIds = new LinkedHashSet<>();
        for (Role role : roles) {
            if (role == null || role.getId() == null) {
                throw new BadRequestException("请选择有效的用户角色");
            }
            roleIds.add(role.getId());
        }
        validateRoleIdSet(roleIds);
        return roleIds;
    }

    /**
     * 校验角色 ID 集合无空值且在数据库中全部存在
     *
     * @param roleIds 待校验的角色 ID 集合
     * @return 校验通过的托管角色实体列表
     */
    private List<Role> validateRoleIdSet(Set<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Collections.emptyList();
        }
        if (roleIds.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("请选择有效的用户角色");
        }
        List<Role> existingRoles = roleRepository.findAllById(roleIds);
        if (existingRoles == null || existingRoles.size() != roleIds.size()) {
            throw new BadRequestException("所选角色不存在或已被删除");
        }
        return existingRoles;
    }
}

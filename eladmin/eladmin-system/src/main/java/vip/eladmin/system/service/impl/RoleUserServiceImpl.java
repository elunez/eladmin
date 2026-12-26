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
package vip.eladmin.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.query.RoleUserQueryCriteria;
import vip.eladmin.system.model.resp.RoleUserVo;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.RoleUserService;
import jakarta.persistence.criteria.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 角色用户反查与批量授权服务实现
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Service
@RequiredArgsConstructor
public class RoleUserServiceImpl implements RoleUserService {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final AuthorizationService authorizationService;
    private final RedisUtils redisUtils;
    private final UserCacheManager userCacheManager;

    @Override
    public PageResult<RoleUserVo> queryAllocatedUsers(Long roleId, RoleUserQueryCriteria criteria, Pageable pageable) {
        Role role = requireRole(roleId);
        RoleUserQueryCriteria safeCriteria = normalizeCriteria(criteria);
        User operator = authorizationService.getCurrentOperator();
        boolean isAdmin = authorizationService.isAdmin(operator);

        ActionDataScope viewScope = resolveAllocatedViewScope(operator, isAdmin);
        if (viewScope.isDenied()) {
            return PageUtil.noData();
        }

        Specification<User> spec = buildAllocatedSpecification(roleId, safeCriteria, viewScope);
        Page<User> page = userRepository.findAll(spec, normalizePageable(pageable));
        List<User> users = page.getContent();
        if (users.isEmpty()) {
            return PageUtil.toPage(Collections.emptyList(), page.getTotalElements());
        }

        boolean hasAssignPerm = isAdmin || authorizationService.hasPermission(operator, DataScopePermissions.USER_ASSIGN_ROLE);
        ActionDataScope assignScope = isAdmin
                ? ActionDataScope.all(DataScopePermissions.USER_ASSIGN_ROLE, operator.getId(), operator.getUsername())
                : authorizationService.resolveScope(operator, DataScopePermissions.USER_ASSIGN_ROLE);
        Set<Long> assignableRoleIds = isAdmin
                ? Collections.emptySet()
                : authorizationService.getAssignableRoleIds(operator);
        boolean isSuperAdminRole = Role.isSuperAdminCode(role.getCode());
        int enabledSuperAdminCount = isSuperAdminRole
                ? userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE)
                : Integer.MAX_VALUE;

        List<RoleUserVo> result = new ArrayList<>(users.size());
        for (User user : users) {
            RoleUserVo vo = toBaseVo(user);
            applyCancelActionFlag(vo, user, role, operator, isAdmin, hasAssignPerm,
                    assignScope, assignableRoleIds, isSuperAdminRole, enabledSuperAdminCount);
            result.add(vo);
        }
        return PageUtil.toPage(result, page.getTotalElements());
    }

    @Override
    public PageResult<RoleUserVo> queryUnallocatedUsers(Long roleId, RoleUserQueryCriteria criteria, Pageable pageable) {
        Role role = requireRole(roleId);
        RoleUserQueryCriteria safeCriteria = normalizeCriteria(criteria);
        User operator = authorizationService.getCurrentOperator();
        boolean isAdmin = authorizationService.isAdmin(operator);

        Set<Long> assignableRoleIds = Collections.emptySet();
        if (!isAdmin) {
            assignableRoleIds = authorizationService.getAssignableRoleIds(operator);
            if (Role.isSuperAdminCode(role.getCode()) || !assignableRoleIds.contains(roleId)) {
                throw new BadRequestException("所选角色超出当前允许分配的角色白名单");
            }
        }

        ActionDataScope assignScope = isAdmin
                ? ActionDataScope.all(DataScopePermissions.USER_ASSIGN_ROLE, operator.getId(), operator.getUsername())
                : authorizationService.resolveScope(operator, DataScopePermissions.USER_ASSIGN_ROLE);
        if (assignScope.isDenied()) {
            return PageUtil.noData();
        }

        Specification<User> spec = buildUnallocatedSpecification(roleId, safeCriteria, assignScope, operator.getId(), !isAdmin);
        Page<User> page = userRepository.findAll(spec, normalizePageable(pageable));
        List<User> users = page.getContent();
        if (users.isEmpty()) {
            return PageUtil.toPage(Collections.emptyList(), page.getTotalElements());
        }

        List<RoleUserVo> result = new ArrayList<>(users.size());
        for (User user : users) {
            RoleUserVo vo = toBaseVo(user);
            if (isAdmin) {
                vo.setCanAssign(true);
                vo.setAssignDisabledReason(null);
            } else if (hasOutOfWhitelistRole(user.getRoles(), assignableRoleIds)) {
                vo.setCanAssign(false);
                vo.setAssignDisabledReason("目标用户持有超出可分配白名单的角色");
            } else {
                vo.setCanAssign(true);
                vo.setAssignDisabledReason(null);
            }
            result.add(vo);
        }
        return PageUtil.toPage(result, page.getTotalElements());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assignUsers(Long roleId, Set<Long> userIds) {
        Role role = requireRole(roleId);
        Set<Long> cleanUserIds = normalizeUserIds(userIds, "请选择需要分配的用户");
        List<User> targets = requireAllUsers(cleanUserIds);
        User operator = authorizationService.getCurrentOperator();

        List<User> modifiedUsers = new ArrayList<>();
        for (User target : targets) {
            Set<Role> existingRoles = roleRepository.findByUserId(target.getId());
            Set<Long> existingRoleIds = extractRoleIds(existingRoles);
            Set<Long> newRoleIds = new LinkedHashSet<>(existingRoleIds);
            newRoleIds.add(roleId);
            authorizationService.checkUserAssignRoles(operator, target, existingRoles, newRoleIds);
            if (!existingRoleIds.contains(roleId)) {
                Set<Role> updatedRoles = target.getRoles() != null
                        ? new LinkedHashSet<>(target.getRoles())
                        : new LinkedHashSet<>(existingRoles);
                updatedRoles.add(role);
                target.setRoles(updatedRoles);
                modifiedUsers.add(target);
            }
        }

        if (!modifiedUsers.isEmpty()) {
            userRepository.saveAll(modifiedUsers);
            evictCachesAfterCommit(roleId, modifiedUsers);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelUsers(Long roleId, Set<Long> userIds) {
        Role role = requireRole(roleId);
        Set<Long> cleanUserIds = normalizeUserIds(userIds, "请选择需要取消授权的用户");
        List<User> targets = requireAllUsers(cleanUserIds);
        User operator = authorizationService.getCurrentOperator();
        boolean isSuperAdminRole = Role.isSuperAdminCode(role.getCode());

        Map<Long, Set<Role>> existingRolesByUser = new LinkedHashMap<>(targets.size());
        int removingEnabledSuperAdmins = 0;
        for (User target : targets) {
            Set<Role> existingRoles = roleRepository.findByUserId(target.getId());
            existingRolesByUser.put(target.getId(), existingRoles);
            Set<Long> existingRoleIds = extractRoleIds(existingRoles);
            if (isSuperAdminRole && Boolean.TRUE.equals(target.getEnabled()) && existingRoleIds.contains(roleId)) {
                removingEnabledSuperAdmins++;
            }
        }
        if (isSuperAdminRole && removingEnabledSuperAdmins > 0) {
            int enabledSuperAdmins = userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE);
            if (enabledSuperAdmins - removingEnabledSuperAdmins < 1) {
                throw new BadRequestException("系统至少保留一个启用状态的超级管理员账号");
            }
        }

        List<User> modifiedUsers = new ArrayList<>();
        for (User target : targets) {
            Set<Role> existingRoles = existingRolesByUser.get(target.getId());
            Set<Long> existingRoleIds = extractRoleIds(existingRoles);
            Set<Long> newRoleIds = new LinkedHashSet<>(existingRoleIds);
            newRoleIds.remove(roleId);
            authorizationService.checkUserAssignRoles(operator, target, existingRoles, newRoleIds);
            if (existingRoleIds.contains(roleId)) {
                Set<Role> sourceRoles = target.getRoles() != null ? target.getRoles() : existingRoles;
                Set<Role> updatedRoles = sourceRoles.stream()
                        .filter(item -> item != null && !Objects.equals(roleId, item.getId()))
                        .collect(Collectors.toCollection(LinkedHashSet::new));
                target.setRoles(updatedRoles);
                modifiedUsers.add(target);
            }
        }

        if (!modifiedUsers.isEmpty()) {
            userRepository.saveAll(modifiedUsers);
            evictCachesAfterCommit(roleId, modifiedUsers);
        }
    }

    private Specification<User> buildAllocatedSpecification(Long roleId,
                                                            RoleUserQueryCriteria criteria,
                                                            ActionDataScope scope) {
        return (root, query, cb) -> {
            query.distinct(true);
            Join<User, Role> roleJoin = root.join("roles", JoinType.INNER);
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(roleJoin.get("id"), roleId));
            appendFilterAndScopePredicates(predicates, root, cb, criteria, scope);
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Specification<User> buildUnallocatedSpecification(Long roleId,
                                                              RoleUserQueryCriteria criteria,
                                                              ActionDataScope scope,
                                                              Long operatorId,
                                                              boolean excludeSuperAdmin) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.notEqual(root.get("id"), operatorId));

            Subquery<Long> hasRoleSubquery = query.subquery(Long.class);
            Root<User> subUser = hasRoleSubquery.from(User.class);
            Join<User, Role> subRoles = subUser.join("roles", JoinType.INNER);
            hasRoleSubquery.select(subUser.get("id"))
                    .where(cb.and(
                            cb.equal(subUser.get("id"), root.get("id")),
                            cb.equal(subRoles.get("id"), roleId)));
            predicates.add(cb.not(cb.exists(hasRoleSubquery)));

            if (excludeSuperAdmin) {
                Subquery<Long> adminSubquery = query.subquery(Long.class);
                Root<User> adminUser = adminSubquery.from(User.class);
                Join<User, Role> adminRoles = adminUser.join("roles", JoinType.INNER);
                adminSubquery.select(adminUser.get("id"))
                        .where(cb.and(
                                cb.equal(adminUser.get("id"), root.get("id")),
                                cb.equal(adminRoles.get("code"), ElConstant.SUPER_ADMIN_ROLE)));
                predicates.add(cb.not(cb.exists(adminSubquery)));
            }

            appendFilterAndScopePredicates(predicates, root, cb, criteria, scope);
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void appendFilterAndScopePredicates(List<Predicate> predicates,
                                                Root<User> root,
                                                CriteriaBuilder cb,
                                                RoleUserQueryCriteria criteria,
                                                ActionDataScope scope) {
        if (criteria.getEnabled() != null) {
            predicates.add(cb.equal(root.get("enabled"), criteria.getEnabled()));
        }
        if (StringUtils.isNotBlank(criteria.getBlurry())) {
            String pattern = "%" + criteria.getBlurry() + "%";
            predicates.add(cb.or(
                    cb.like(root.get("username"), pattern),
                    cb.like(root.get("nickName"), pattern),
                    cb.like(root.get("phone"), pattern),
                    cb.like(root.get("email"), pattern)
            ));
        }
        if (scope != null && !scope.isAll()) {
            Join<User, Dept> deptJoin = root.join("dept", JoinType.LEFT);
            Set<Long> deptIds = scope.getDeptIds();
            boolean hasDepts = deptIds != null && !deptIds.isEmpty();
            if (hasDepts && scope.isSelf()) {
                predicates.add(cb.or(
                        deptJoin.get("id").in(deptIds),
                        cb.equal(root.get("id"), scope.getOperatorId())));
            } else if (hasDepts) {
                predicates.add(deptJoin.get("id").in(deptIds));
            } else if (scope.isSelf()) {
                predicates.add(cb.equal(root.get("id"), scope.getOperatorId()));
            } else {
                predicates.add(cb.disjunction());
            }
        }
    }

    private Pageable normalizePageable(Pageable pageable) {
        if (pageable == null) {
            return PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "id"));
        }
        if (pageable.getSort().isSorted()) {
            return pageable;
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
    }

    private Role requireRole(Long roleId) {
        if (roleId == null) {
            throw new BadRequestException("角色不存在");
        }
        return roleRepository.findById(roleId)
                .orElseThrow(() -> new BadRequestException("角色不存在"));
    }

    private Set<Long> normalizeUserIds(Set<Long> userIds, String emptyMessage) {
        if (userIds == null || userIds.isEmpty() || userIds.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException(emptyMessage);
        }
        return new LinkedHashSet<>(userIds);
    }

    private List<User> requireAllUsers(Set<Long> cleanUserIds) {
        List<User> targets = userRepository.findAllById(cleanUserIds);
        if (targets == null || targets.size() != cleanUserIds.size()) {
            throw new BadRequestException("所选用户中包含不存在的账号");
        }
        return targets;
    }

    private RoleUserQueryCriteria normalizeCriteria(RoleUserQueryCriteria criteria) {
        RoleUserQueryCriteria normalized = new RoleUserQueryCriteria();
        if (criteria != null) {
            if (StringUtils.isNotBlank(criteria.getBlurry())) {
                normalized.setBlurry(criteria.getBlurry().trim());
            }
            normalized.setEnabled(criteria.getEnabled());
        }
        return normalized;
    }

    private ActionDataScope resolveAllocatedViewScope(User operator, boolean isAdmin) {
        if (isAdmin) {
            return ActionDataScope.all("roles:users", operator.getId(), operator.getUsername());
        }
        ActionDataScope listScope = authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST);
        ActionDataScope assignScope = authorizationService.resolveScope(operator, DataScopePermissions.USER_ASSIGN_ROLE);
        if (listScope.isAll() || assignScope.isAll()) {
            return ActionDataScope.all("roles:users", operator.getId(), operator.getUsername());
        }
        Set<Long> mergedDeptIds = new LinkedHashSet<>();
        if (listScope.getDeptIds() != null) {
            mergedDeptIds.addAll(listScope.getDeptIds());
        }
        if (assignScope.getDeptIds() != null) {
            mergedDeptIds.addAll(assignScope.getDeptIds());
        }
        boolean mergedSelf = listScope.isSelf() || assignScope.isSelf();
        return ActionDataScope.of("roles:users", operator.getId(), operator.getUsername(), mergedDeptIds, mergedSelf);
    }

    private void applyCancelActionFlag(RoleUserVo vo,
                                       User target,
                                       Role currentRole,
                                       User operator,
                                       boolean isAdmin,
                                       boolean hasAssignPerm,
                                       ActionDataScope assignScope,
                                       Set<Long> assignableRoleIds,
                                       boolean isSuperAdminRole,
                                       int enabledSuperAdminCount) {
        if (operator != null && Objects.equals(operator.getId(), target.getId())) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("不能修改自己的角色");
            return;
        }
        if (isSuperAdminRole && Boolean.TRUE.equals(target.getEnabled()) && enabledSuperAdminCount <= 1) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("系统至少保留一个启用状态的超级管理员账号");
            return;
        }
        if (isAdmin) {
            vo.setCanCancel(true);
            vo.setCancelDisabledReason(null);
            return;
        }
        if (!hasAssignPerm) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("当前账号缺少分配角色权限");
            return;
        }
        if (isSuperAdminRole || !assignableRoleIds.contains(currentRole.getId())) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("当前角色不在可分配白名单内");
            return;
        }
        Set<Role> targetRoles = target.getRoles();
        if (authorizationService.isAdminRoles(targetRoles)) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("没有权限修改超级管理员角色");
            return;
        }
        Long targetDeptId = target.getDept() == null ? null : target.getDept().getId();
        if (!assignScope.allowsDept(targetDeptId)) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("目标用户不在当前账号可分配角色的数据范围内");
            return;
        }
        if (hasOutOfWhitelistRole(targetRoles, assignableRoleIds)) {
            vo.setCanCancel(false);
            vo.setCancelDisabledReason("目标用户持有超出可分配白名单的角色");
            return;
        }
        vo.setCanCancel(true);
        vo.setCancelDisabledReason(null);
    }

    private boolean hasOutOfWhitelistRole(Collection<Role> roles, Set<Long> assignableRoleIds) {
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        for (Role item : roles) {
            if (item == null || item.getId() == null || !assignableRoleIds.contains(item.getId())) {
                return true;
            }
        }
        return false;
    }

    private Set<Long> extractRoleIds(Collection<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            return Collections.emptySet();
        }
        return roles.stream()
                .map(Role::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** 事务提交后再切换缓存版本，避免并发请求按尚未提交的旧角色关系重建当前缓存。 */
    private void evictCachesAfterCommit(Long roleId, List<User> users) {
        UserCacheManager.runAfterCommit(() -> evictAffectedCaches(roleId, users));
    }

    private void evictAffectedCaches(Long roleId, List<User> users) {
        redisUtils.del(CacheKey.ROLE_ID + roleId);
        for (User user : users) {
            Long userId = user.getId();
            userCacheManager.advanceAuthorizationRevision(userId);
            redisUtils.del(CacheKey.USER_ID + userId);
            userCacheManager.cleanUserCache(user.getUsername());
        }
    }

    private RoleUserVo toBaseVo(User user) {
        RoleUserVo vo = new RoleUserVo();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickName(user.getNickName());
        vo.setPhone(user.getPhone());
        vo.setDeptId(user.getDept() == null ? null : user.getDept().getId());
        vo.setDeptName(user.getDept() == null ? null : user.getDept().getName());
        vo.setEnabled(user.getEnabled());
        vo.setCreateTime(user.getCreateTime());
        return vo;
    }
}

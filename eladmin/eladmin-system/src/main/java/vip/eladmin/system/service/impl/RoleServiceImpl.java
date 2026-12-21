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

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.collection.CollectionUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.exception.EntityExistException;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Menu;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.RoleExportVo;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.MenuRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.model.resp.RoleDto;
import vip.eladmin.system.model.query.RoleQueryCriteria;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.convert.RoleMapper;
import vip.eladmin.system.convert.RoleSmallMapper;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.common.enums.DataScopeEnum;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 角色业务服务实现
 *
 * @author Zheng Jie
 * @date 2018-12-03
 */
@Service
@RequiredArgsConstructor
public class RoleServiceImpl implements RoleService {

    private final RoleRepository roleRepository;
    private final DeptRepository deptRepository;
    private final MenuRepository menuRepository;
    private final RoleMapper roleMapper;
    private final RoleSmallMapper roleSmallMapper;
    private final RedisUtils redisUtils;
    private final UserRepository userRepository;
    private final UserCacheManager userCacheManager;

    /**
     * 查询系统内全部角色（轻量摘要，按 ID 升序）
     *
     * @return 全部角色 DTO 列表
     */
    @Override
    public List<RoleDto> queryAll() {
        Sort sort = Sort.by(Sort.Direction.ASC, "id");
        List<Role> roles = roleRepository.findAll(sort);
        return roleMapper.toDto(roles);
    }

    /**
     * 按条件查询全部角色并回填菜单数量及可分配角色摘要
     *
     * @param criteria 查询条件
     * @return 角色 DTO 列表
     */
    @Override
    public List<RoleDto> queryAll(RoleQueryCriteria criteria) {
        List<Role> roles = roleRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder));
        List<RoleDto> dtos = roleMapper.toDto(roles);
        enrichRoleSummaries(roles, dtos);
        return dtos;
    }

    /**
     * 按条件分页查询角色并回填轻量列表摘要
     *
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 分页结果
     */
    @Override
    public PageResult<RoleDto> queryAll(RoleQueryCriteria criteria, Pageable pageable) {
        Page<Role> page = roleRepository.findAll((root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), pageable);
        List<Role> entities = page.getContent();
        List<RoleDto> dtos = roleMapper.toDto(entities);
        enrichRoleSummaries(entities, dtos);
        return PageUtil.toPage(dtos, page.getTotalElements());
    }

    /**
     * 按角色 ID 查询详情（优先走 Redis 缓存）
     *
     * @param id 角色 ID
     * @return 角色详情 DTO
     */
    @Override
    public RoleDto findById(long id) {
        String key = CacheKey.ROLE_ID + id;
        RoleDto dto = redisUtils.get(key, RoleDto.class);
        if (dto == null) {
            Role role = roleRepository.findById(id).orElseGet(Role::new);
            ValidationUtil.isNull(role.getId(), "角色", "id", id);
            dto = roleMapper.toDto(role);
            enrichRoleDetail(role, dto);
            redisUtils.set(key, dto, 1, TimeUnit.DAYS);
        }
        return dto;
    }

    /**
     * 一站式新增角色，校验名称唯一性、数据范围、自定义部门、可分配角色白名单及菜单权限并落库
     *
     * @param resources 待创建的角色信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Role resources) {
        if (roleRepository.findByName(resources.getName()) != null) {
            throw new EntityExistException("角色名称 [" + resources.getName() + "] 已存在");
        }
        String code = normalizeAndValidateCode(resources.getCode());
        if (Role.isSuperAdminCode(code)) {
            throw new BadRequestException("系统内置超级管理员角色编码不允许新建");
        }
        if (roleRepository.findByCode(code) != null) {
            throw new EntityExistException("角色编码 [" + code + "] 已存在");
        }
        DataScopeEnum scopeEnum = DataScopeEnum.require(resources.getDataScope());
        Set<Dept> customDepts = validateCustomDepts(scopeEnum, resources.getDeptIds());
        Set<Long> assignableRoleIds = validateAssignableRoleIds(resources.getAssignableRoleIds());
        Set<Menu> menus = resolveMenus(resources);

        resources.setCode(code);
        resources.setDataScope(scopeEnum.getCode());
        resources.setAssignableRoleIdsRaw(Role.joinIdList(assignableRoleIds));
        resources.setDepts(customDepts);
        resources.setMenus(menus == null ? new LinkedHashSet<>() : menus);
        roleRepository.save(resources);
    }

    /**
     * 一站式更新角色基础信息、编码、数据范围、自定义部门、可分配角色白名单及菜单权限，并清理相关缓存
     *
     * @param resources 待更新的角色信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Role resources) {
        Role role = roleRepository.findById(resources.getId()).orElse(null);
        if (role == null) {
            throw new BadRequestException("角色不存在");
        }
        Role role1 = roleRepository.findByName(resources.getName());
        if (role1 != null && !role1.getId().equals(role.getId())) {
            throw new EntityExistException("角色名称 [" + resources.getName() + "] 已存在");
        }
        String code = normalizeAndValidateCode(resources.getCode());
        DataScopeEnum scopeEnum = DataScopeEnum.require(resources.getDataScope());
        boolean builtInSuperAdmin = Role.isSuperAdminCode(role.getCode());
        if (builtInSuperAdmin) {
            if (!Role.isSuperAdminCode(code)) {
                throw new BadRequestException("系统内置超级管理员角色编码不允许修改");
            }
            if (scopeEnum != DataScopeEnum.ALL) {
                throw new BadRequestException("系统内置超级管理员数据范围固定为全部");
            }
            role.setName(resources.getName());
            role.setCode(code);
            role.setDataScope(scopeEnum.getCode());
            role.setDescription(resources.getDescription());
            role.setAssignableRoleIdsRaw(null);
            role.setDepts(new LinkedHashSet<>());
            roleRepository.save(role);
            delCaches(role.getId(), null);
            return;
        }
        if (Role.isSuperAdminCode(code)) {
            throw new BadRequestException("普通角色不允许使用内置超级管理员编码");
        }
        Role roleByCode = roleRepository.findByCode(code);
        if (roleByCode != null && !roleByCode.getId().equals(role.getId())) {
            throw new EntityExistException("角色编码 [" + code + "] 已存在");
        }
        Set<Dept> customDepts = validateCustomDepts(scopeEnum, resources.getDeptIds());
        Set<Long> assignableRoleIds = validateAssignableRoleIds(resources.getAssignableRoleIds());
        Set<Menu> menus = resolveMenus(resources);

        role.setName(resources.getName());
        role.setCode(code);
        role.setDataScope(scopeEnum.getCode());
        role.setDescription(resources.getDescription());
        if (resources.getAssignableRoleIds() != null) {
            role.setAssignableRoleIdsRaw(Role.joinIdList(assignableRoleIds));
        }
        role.setDepts(customDepts);
        if (menus != null) {
            role.setMenus(menus);
        }
        roleRepository.save(role);
        delCaches(role.getId(), null);
    }

    /**
     * 解绑指定菜单与所有角色的关联记录
     *
     * @param menuId 菜单 ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void untiedMenu(Long menuId) {
        roleRepository.untiedMenu(menuId);
    }

    /**
     * 批量删除角色及其部门、菜单关联，并清理其他角色可分配白名单中的残留引用
     *
     * @param ids 待删除的角色 ID 集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<Long> ids) {
        List<Role> toDelete = roleRepository.findAllById(ids);
        if (CollUtil.isNotEmpty(toDelete)) {
            for (Role role : toDelete) {
                if (role != null && Role.isSuperAdminCode(role.getCode())) {
                    throw new BadRequestException("系统内置超级管理员角色不允许删除");
                }
            }
        }
        for (Long id : ids) {
            delCaches(id, null);
        }
        if (CollUtil.isNotEmpty(toDelete)) {
            roleRepository.deleteAll(toDelete);
            roleRepository.flush();
        }
        // 清理其他角色 assignable_role_ids 中指向被删角色的残留 ID
        cleanDeletedRoleReferences(ids);
    }

    /**
     * 扫描剩余角色的可分配白名单，移除指向已删除角色的残留 ID 并刷新缓存
     *
     * @param deletedIds 本次已删除的角色 ID 集合
     */
    private void cleanDeletedRoleReferences(Set<Long> deletedIds) {
        List<Role> remainingRoles = roleRepository.findAll();
        if (CollUtil.isEmpty(remainingRoles)) {
            return;
        }
        for (Role other : remainingRoles) {
            if (other == null || StringUtils.isBlank(other.getAssignableRoleIdsRaw())) {
                continue;
            }
            Set<Long> existing = Role.parseIdList(other.getAssignableRoleIdsRaw());
            if (existing.removeAll(deletedIds)) {
                other.setAssignableRoleIdsRaw(Role.joinIdList(existing));
                roleRepository.save(other);
                delCaches(other.getId(), null);
            }
        }
    }

    /**
     * 按用户 ID 查询其持有的角色摘要列表（带 Redis 缓存）
     *
     * @param userId 用户 ID
     * @return 角色摘要列表
     */
    @Override
    public List<RoleSmallDto> findByUsersId(Long userId) {
        String key = userCacheManager.authorizationCacheKey(CacheKey.ROLE_USER, userId);
        List<RoleSmallDto> roles = redisUtils.getList(key, RoleSmallDto.class);
        if (CollUtil.isEmpty(roles)) {
            roles = roleSmallMapper.toDto(new ArrayList<>(roleRepository.findByUserId(userId)));
            redisUtils.set(key, roles, 1, TimeUnit.DAYS);
        }
        return roles;
    }

    /**
     * 汇总用户全部角色编码（带 {@code ROLE_} 前缀）与菜单权限标识，用于 Spring Security 鉴权
     *
     * @param user 目标用户 DTO
     * @return 权限标识列表
     */
    @Override
    public List<AuthorityDto> buildPermissions(UserDto user) {
        String key = userCacheManager.authorizationCacheKey(CacheKey.ROLE_AUTH, user.getId());
        List<AuthorityDto> authorityDtos = redisUtils.getList(key, AuthorityDto.class);
        if (CollUtil.isEmpty(authorityDtos)) {
            Set<Role> roles = roleRepository.findByUserId(user.getId());
            Set<String> authorities = new LinkedHashSet<>();
            boolean superAdmin = false;
            if (roles != null) {
                for (Role role : roles) {
                    if (role == null || StringUtils.isBlank(role.getCode())) {
                        continue;
                    }
                    String roleCode = role.getCode().trim();
                    authorities.add(ElConstant.ROLE_PREFIX + roleCode);
                    if (Role.isSuperAdminCode(roleCode)) {
                        superAdmin = true;
                    }
                }
                if (!superAdmin) {
                    for (Role role : roles) {
                        if (role == null || role.getMenus() == null) {
                            continue;
                        }
                        for (Menu menu : role.getMenus()) {
                            if (menu == null || StringUtils.isBlank(menu.getPermission())) {
                                continue;
                            }
                            String perm = menu.getPermission().trim();
                            if (!"admin".equalsIgnoreCase(perm)
                                    && !ElConstant.SUPER_ADMIN_ROLE.equalsIgnoreCase(perm)
                                    && !perm.toUpperCase(Locale.ROOT).startsWith(ElConstant.ROLE_PREFIX)) {
                                authorities.add(perm);
                            }
                        }
                    }
                }
            }
            authorityDtos = authorities.stream().map(AuthorityDto::new).collect(Collectors.toList());
            redisUtils.set(key, authorityDtos, 1, TimeUnit.HOURS);
        }
        return authorityDtos;
    }

    /**
     * 将角色列表导出为 Excel
     *
     * @param roles    待导出的角色 DTO 列表
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @Override
    public void download(List<RoleDto> roles, HttpServletResponse response) throws IOException {
        List<RoleExportVo> list = new ArrayList<>();
        for (RoleDto role : roles) {
            DataScopeEnum scopeEnum = DataScopeEnum.find(role.getDataScope());
            RoleExportVo vo = new RoleExportVo();
            vo.setName(role.getName());
            vo.setCode(role.getCode());
            vo.setDataScope(scopeEnum == null ? role.getDataScope() : scopeEnum.getLabel());
            vo.setAssignableRoles(Role.isSuperAdminCode(role.getCode())
                    ? "全部"
                    : (role.getAssignableRoleNames() == null ? "" : String.join("、", role.getAssignableRoleNames())));
            vo.setDescription(role.getDescription());
            vo.setCreateTime(role.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, RoleExportVo.class, response);
    }

    /**
     * 删除角色前校验是否包含内置超级管理员角色以及是否仍被用户绑定
     *
     * @param ids 待删除的角色 ID 集合
     */
    @Override
    public void verification(Set<Long> ids) {
        List<Role> roles = roleRepository.findAllById(ids);
        if (CollUtil.isNotEmpty(roles)) {
            for (Role role : roles) {
                if (role != null && Role.isSuperAdminCode(role.getCode())) {
                    throw new BadRequestException("系统内置超级管理员角色不允许删除");
                }
            }
        }
        if (userRepository.countByRoles(ids) > 0) {
            throw new BadRequestException("所选角色存在用户关联，请解除关联再试！");
        }
    }

    /**
     * 根据菜单 ID 列表查询关联角色
     *
     * @param menuIds 菜单 ID 列表
     * @return 关联角色列表
     */
    @Override
    public List<Role> findInMenuId(List<Long> menuIds) {
        return roleRepository.findInMenuId(menuIds);
    }

    /**
     * 批量回填角色列表页轻量摘要：menuCount 与 assignableRoleNames；
     * 列表不返回 menus、menuIds、deptIds 与 assignableRoleIds，编辑时再按需查单条详情。
     *
     * @param entities 对应的 JPA 角色实体列表
     * @param dtos     待回填的角色 DTO 列表
     */
    private void enrichRoleSummaries(List<Role> entities, List<RoleDto> dtos) {
        if (CollUtil.isEmpty(dtos)) {
            return;
        }
        Map<Long, Role> entityById = new HashMap<>();
        if (entities != null) {
            for (Role entity : entities) {
                if (entity != null && entity.getId() != null) {
                    entityById.put(entity.getId(), entity);
                }
            }
        }
        Set<Long> allRoleIds = new LinkedHashSet<>();
        Set<Long> normalRoleIds = new LinkedHashSet<>();
        boolean needRoleNameMap = false;
        for (RoleDto dto : dtos) {
            if (dto == null || dto.getId() == null) {
                continue;
            }
            allRoleIds.add(dto.getId());
            if (!Role.isSuperAdminCode(dto.getCode())) {
                normalRoleIds.add(dto.getId());
                Role entity = entityById.get(dto.getId());
                if (entity != null && StringUtils.isNotBlank(entity.getAssignableRoleIdsRaw())) {
                    needRoleNameMap = true;
                }
            }
        }

        Map<Long, Integer> menuCountMap = new HashMap<>();
        if (!normalRoleIds.isEmpty()) {
            List<Object[]> countRows = roleRepository.countMenusByRoleIds(normalRoleIds);
            if (countRows != null) {
                for (Object[] row : countRows) {
                    if (row != null && row.length >= 2) {
                        Long roleId = toLong(row[0]);
                        Integer count = toInt(row[1]);
                        if (roleId != null && count != null) {
                            menuCountMap.put(roleId, count);
                        }
                    }
                }
            }
        }

        Map<Long, Integer> userCountMap = new HashMap<>();
        if (!allRoleIds.isEmpty()) {
            List<Object[]> userCountRows = roleRepository.countUsersByRoleIds(allRoleIds);
            if (userCountRows != null) {
                for (Object[] row : userCountRows) {
                    if (row != null && row.length >= 2) {
                        Long roleId = toLong(row[0]);
                        Integer count = toInt(row[1]);
                        if (roleId != null && count != null) {
                            userCountMap.put(roleId, count);
                        }
                    }
                }
            }
        }

        Map<Long, String> roleNameMap = needRoleNameMap ? loadRoleNameMap() : Collections.emptyMap();

        for (RoleDto dto : dtos) {
            dto.setMenus(null);
            dto.setMenuIds(null);
            dto.setDeptIds(null);
            dto.setAssignableRoleIds(null);
            dto.setUserCount(userCountMap.getOrDefault(dto.getId(), 0));
            if (Role.isSuperAdminCode(dto.getCode())) {
                dto.setMenuCount(null);
                dto.setAssignableRoleNames(new ArrayList<>());
            } else {
                dto.setMenuCount(menuCountMap.getOrDefault(dto.getId(), 0));
                Role entity = entityById.get(dto.getId());
                Set<Long> targetRoleIds = entity == null
                        ? new LinkedHashSet<>()
                        : Role.parseIdList(entity.getAssignableRoleIdsRaw());
                dto.setAssignableRoleNames(resolveRoleNames(targetRoleIds, roleNameMap));
            }
        }
    }

    /**
     * 按需回填单条角色详情 DTO：menuIds、menuCount、deptIds（仅 CUSTOM 查询）、assignableRoleIds 与 assignableRoleNames。
     * 不在详情中回填完整 menus 集合。
     *
     * @param entity 对应的 JPA 角色实体
     * @param dto    待回填的角色 DTO
     */
    private void enrichRoleDetail(Role entity, RoleDto dto) {
        if (dto == null) {
            return;
        }
        dto.setMenus(null);
        if (Role.isSuperAdminCode(dto.getCode())) {
            dto.setMenuIds(new LinkedHashSet<>());
            dto.setMenuCount(null);
            dto.setDeptIds(new LinkedHashSet<>());
            dto.setAssignableRoleIds(new LinkedHashSet<>());
            dto.setAssignableRoleNames(new ArrayList<>());
            return;
        }

        List<Long> menuIdList = dto.getId() == null ? Collections.emptyList() : roleRepository.findMenuIdsByRoleId(dto.getId());
        Set<Long> menuIds = menuIdList == null ? new LinkedHashSet<>() : new LinkedHashSet<>(menuIdList);
        dto.setMenuIds(menuIds);
        dto.setMenuCount(menuIds.size());

        if (DataScopeEnum.CUSTOM.getCode().equals(dto.getDataScope()) && dto.getId() != null) {
            Set<Long> deptIds = roleRepository.findDeptIdsByRoleIds(Collections.singleton(dto.getId()));
            dto.setDeptIds(deptIds == null ? new LinkedHashSet<>() : new LinkedHashSet<>(deptIds));
        } else {
            dto.setDeptIds(new LinkedHashSet<>());
        }

        Set<Long> targetRoleIds = entity == null
                ? new LinkedHashSet<>()
                : Role.parseIdList(entity.getAssignableRoleIdsRaw());
        dto.setAssignableRoleIds(targetRoleIds);
        if (targetRoleIds.isEmpty()) {
            dto.setAssignableRoleNames(new ArrayList<>());
        } else {
            dto.setAssignableRoleNames(resolveRoleNames(targetRoleIds, loadRoleNameMap()));
        }
    }

    private Map<Long, String> loadRoleNameMap() {
        Map<Long, String> roleNameMap = new HashMap<>();
        List<Object[]> rows = roleRepository.findAllIdAndName();
        if (rows != null) {
            for (Object[] row : rows) {
                if (row != null && row.length >= 2) {
                    Long id = toLong(row[0]);
                    String name = row[1] == null ? null : row[1].toString();
                    if (id != null && StringUtils.isNotBlank(name)) {
                        roleNameMap.put(id, name);
                    }
                }
            }
        }
        return roleNameMap;
    }

    private List<String> resolveRoleNames(Set<Long> targetRoleIds, Map<Long, String> roleNameMap) {
        List<String> targetRoleNames = new ArrayList<>();
        if (targetRoleIds == null || targetRoleIds.isEmpty()) {
            return targetRoleNames;
        }
        for (Long targetId : targetRoleIds) {
            String name = roleNameMap.get(targetId);
            if (StringUtils.isNotBlank(name)) {
                targetRoleNames.add(name);
            }
        }
        return targetRoleNames;
    }

    /**
     * 校验自定义数据范围下的部门 ID 集合并加载托管部门实体；非 {@link DataScopeEnum#CUSTOM} 时返回空集合
     *
     * @param scopeEnum 角色数据范围枚举
     * @param deptIds   提交的自定义部门 ID 集合
     * @return 校验通过的部门实体集合
     */
    private Set<Dept> validateCustomDepts(DataScopeEnum scopeEnum, Set<Long> deptIds) {
        if (scopeEnum != DataScopeEnum.CUSTOM) {
            return new LinkedHashSet<>();
        }
        if (deptIds == null || deptIds.isEmpty() || deptIds.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("自定义数据权限必须至少选择一个有效部门");
        }
        Set<Long> cleanDeptIds = new LinkedHashSet<>(deptIds);
        List<Dept> existingDepts = deptRepository.findAllById(cleanDeptIds);
        if (existingDepts == null || existingDepts.size() != cleanDeptIds.size()) {
            throw new BadRequestException("自定义数据权限包含不存在的部门");
        }
        return new LinkedHashSet<>(existingDepts);
    }

    /**
     * 规范化并校验角色编码（非空、不得以 {@code ROLE_} 开头、仅允许字母开头的 64 位字母数字下划线连字符）
     *
     * @param rawCode 原始角色编码
     * @return 去除首尾空白后的合法角色编码
     */
    private String normalizeAndValidateCode(String rawCode) {
        if (StringUtils.isBlank(rawCode)) {
            throw new BadRequestException("角色编码不能为空");
        }
        String code = rawCode.trim();
        if (code.toUpperCase(Locale.ROOT).startsWith(ElConstant.ROLE_PREFIX)) {
            throw new BadRequestException("角色编码不能以 ROLE_ 开头");
        }
        if (!code.matches("[A-Za-z][A-Za-z0-9_-]{0,63}")) {
            throw new BadRequestException("角色编码须以字母开头，最多 64 位，可包含字母、数字、下划线和连字符");
        }
        return code;
    }

    /**
     * 校验可分配角色白名单 ID 集合无空值、均存在于数据库，且不包含内置超级管理员角色
     *
     * @param assignableRoleIds 提交的可分配角色 ID 集合
     * @return 去重校验后的角色 ID 集合
     */
    private Set<Long> validateAssignableRoleIds(Set<Long> assignableRoleIds) {
        if (assignableRoleIds == null || assignableRoleIds.isEmpty()) {
            return Collections.emptySet();
        }
        if (assignableRoleIds.stream().anyMatch(Objects::isNull)) {
            throw new BadRequestException("可分配角色白名单包含无效的角色ID");
        }
        Set<Long> cleanIds = new LinkedHashSet<>(assignableRoleIds);
        List<Role> existingRoles = roleRepository.findAllById(cleanIds);
        if (existingRoles == null || existingRoles.size() != cleanIds.size()) {
            throw new BadRequestException("可分配角色白名单包含不存在的角色");
        }
        for (Role item : existingRoles) {
            if (item != null && Role.isSuperAdminCode(item.getCode())) {
                throw new BadRequestException("可分配角色白名单不允许包含系统内置超级管理员角色");
            }
        }
        return cleanIds;
    }

    /**
     * 解析并校验角色提交的菜单集合：优先使用 {@code menuIds}，未传时回退读取 {@code menus}
     *
     * @param resources 角色请求体
     * @return 校验通过的托管菜单实体集合；若两字段均未传则返回 {@code null}（更新时表示不修改菜单）
     */
    private Set<Menu> resolveMenus(Role resources) {
        Set<Long> targetMenuIds = null;
        if (resources.getMenuIds() != null) {
            if (resources.getMenuIds().stream().anyMatch(Objects::isNull)) {
                throw new BadRequestException("菜单权限包含无效的菜单ID");
            }
            targetMenuIds = new LinkedHashSet<>(resources.getMenuIds());
        } else if (resources.getMenus() != null) {
            targetMenuIds = new LinkedHashSet<>();
            for (Menu menu : resources.getMenus()) {
                if (menu == null || menu.getId() == null) {
                    throw new BadRequestException("菜单权限包含无效的菜单ID");
                }
                targetMenuIds.add(menu.getId());
            }
        }
        if (targetMenuIds == null) {
            return null;
        }
        if (targetMenuIds.isEmpty()) {
            return new LinkedHashSet<>();
        }
        List<Menu> existingMenus = menuRepository.findAllById(targetMenuIds);
        if (existingMenus == null || existingMenus.size() != targetMenuIds.size()) {
            throw new BadRequestException("菜单权限包含不存在的菜单");
        }
        return new LinkedHashSet<>(existingMenus);
    }

    /**
     * 将数据库查询返回的主键值安全转换为 {@link Long}
     *
     * @param val 原始列值
     * @return 转换后的长整型值，{@code null} 时返回 {@code null}
     */
    private Long toLong(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).longValue();
        }
        return Long.valueOf(val.toString());
    }

    /**
     * 将数据库聚合统计返回值安全转换为 {@link Integer}
     *
     * @param val 原始列值
     * @return 转换后的整型值，{@code null} 时返回 {@code null}
     */
    private Integer toInt(Object val) {
        if (val == null) {
            return null;
        }
        if (val instanceof Number) {
            return ((Number) val).intValue();
        }
        return Integer.valueOf(val.toString());
    }

    /**
     * 清理指定角色及受其影响用户的权限、菜单和角色缓存
     *
     * @param id    角色 ID
     * @param users 已知关联用户列表；为空时自动按角色 ID 查询
     */
    public void delCaches(Long id, List<User> users) {
        users = CollectionUtil.isEmpty(users) ? userRepository.findByRoleId(id) : users;
        final Set<Long> userIds = new LinkedHashSet<>();
        final Set<String> usernames = new LinkedHashSet<>();
        if (CollectionUtil.isNotEmpty(users)) {
            for (User item : users) {
                if (item == null) {
                    continue;
                }
                if (item.getId() != null) {
                    userIds.add(item.getId());
                }
                if (StringUtils.isNotBlank(item.getUsername())) {
                    usernames.add(item.getUsername());
                }
            }
        }
        UserCacheManager.runAfterCommit(() -> {
            userIds.forEach(userCacheManager::advanceAuthorizationRevision);
            usernames.forEach(userCacheManager::cleanUserCache);
            redisUtils.del(CacheKey.ROLE_ID + id);
        });
    }
}

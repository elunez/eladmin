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
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.DeptExportVo;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.DeptService;
import vip.eladmin.system.model.resp.DeptDto;
import vip.eladmin.system.model.query.DeptQueryCriteria;
import vip.eladmin.system.convert.DeptMapper;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.utils.ExcelUtil;
import vip.eladmin.common.utils.QueryHelp;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.common.utils.StringUtils;
import vip.eladmin.common.utils.ValidationUtil;
import vip.eladmin.common.model.ActionDataScope;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 部门业务服务实现
 *
 * @author Zheng Jie
 * @date 2019-03-25
 */
@Service
@RequiredArgsConstructor
public class DeptServiceImpl implements DeptService {

    private static final Set<String> ALLOWED_DEPT_QUERY_PERMISSIONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            DataScopePermissions.DEPT_LIST,
            DataScopePermissions.DEPT_ADD,
            DataScopePermissions.DEPT_EDIT,
            DataScopePermissions.USER_LIST,
            DataScopePermissions.USER_ADD,
            DataScopePermissions.USER_EDIT
    )));

    private final DeptRepository deptRepository;
    private final DeptMapper deptMapper;
    private final UserRepository userRepository;
    private final RedisUtils redisUtils;
    private final RoleRepository roleRepository;
    private final AuthorizationService authorizationService;

    /**
     * 按当前操作人在指定权限场景下的数据范围查询部门列表（支持懒加载首层裁剪及仅本人场景兜底）
     *
     * @param criteria 查询条件（可携带 {@code permission} 指定校验场景）
     * @param isQuery  是否为页面树形列表查询（{@code true} 时在无筛选条件下仅返回当前可见顶层节点）
     * @return 可见部门 DTO 列表
     * @throws Exception 反射检查查询条件字段时可能抛出
     */
    @Override
    public List<DeptDto> queryAll(DeptQueryCriteria criteria, Boolean isQuery) throws Exception {
        Sort sort = Sort.by(Sort.Direction.ASC, "deptSort");
        User operator = authorizationService.getCurrentOperator();
        String permission = resolveDeptQueryPermission(operator, criteria);
        ActionDataScope scope = authorizationService.resolveScope(operator, permission);

        boolean hasSearchFilter = hasSearchFilter(criteria);
        if (scope.isAll()) {
            if (Boolean.TRUE.equals(isQuery) && !hasSearchFilter) {
                criteria.setPidIsNull(true);
            }
            criteria.setIds(null);
            return deptMapper.toDto(deptRepository.findAll(
                    (root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), sort));
        }

        Set<Long> allowedDeptIds = new LinkedHashSet<>(scope.getDeptIds());
        Long operatorDeptId = operator.getDept() == null ? null : operator.getDept().getId();
        // 仅本人查看用户场景下，允许左侧部门树展示本人所属部门节点（用户数据仍严格按 user_id 过滤）
        if (allowedDeptIds.isEmpty() && scope.isSelf() && operatorDeptId != null
                && DataScopePermissions.USER_LIST.equals(permission)) {
            allowedDeptIds.add(operatorDeptId);
        }
        if (allowedDeptIds.isEmpty()) {
            return Collections.emptyList();
        }

        criteria.setPidIsNull(null);
        criteria.setIds(new ArrayList<>(allowedDeptIds));
        List<DeptDto> list = deptMapper.toDto(deptRepository.findAll(
                (root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), sort));
        if (Boolean.TRUE.equals(isQuery) && !hasSearchFilter) {
            return deduplicationAndAdjustSubCount(list);
        }
        return list;
    }

    /**
     * 按当前操作人数据范围查询部门全量树（无筛选条件时按可见节点重算 {@code subCount}，筛选时保留命中的匹配节点）
     *
     * @param criteria 查询条件
     * @return 部门树根节点 DTO 列表
     * @throws Exception 反射检查查询条件字段时可能抛出
     */
    @Override
    public List<DeptDto> queryTree(DeptQueryCriteria criteria) throws Exception {
        DeptQueryCriteria effectiveCriteria = criteria == null ? new DeptQueryCriteria() : criteria;
        effectiveCriteria.setPidIsNull(null);
        List<DeptDto> list = queryAll(effectiveCriteria, false);
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyList();
        }
        return assembleDeptTree(list, !hasTreeFilter(effectiveCriteria));
    }

    /**
     * 判断部门全量树查询是否携带业务过滤条件（用于决定是否按可见子节点重算 {@code subCount}）
     *
     * @param criteria 查询条件
     * @return 存在有效业务筛选条件返回 true
     */
    private boolean hasTreeFilter(DeptQueryCriteria criteria) {
        return criteria != null && (StringUtils.isNotBlank(criteria.getName())
                || criteria.getEnabled() != null
                || criteria.getPid() != null
                || CollUtil.isNotEmpty(criteria.getCreateTime()));
    }

    /**
     * 将扁平部门 DTO 列表组装为父子嵌套树，父节点不可见或被筛选排除的节点自动作为根节点返回
     *
     * @param deptList            已按数据范围与条件过滤的部门 DTO 列表
     * @param recalculateSubCount 是否将 {@code subCount} 重算为当前可见直接子节点数
     * @return 树根节点 DTO 列表
     */
    private List<DeptDto> assembleDeptTree(List<DeptDto> deptList, boolean recalculateSubCount) {
        Map<Long, DeptDto> byId = new LinkedHashMap<>(deptList.size());
        for (DeptDto dept : deptList) {
            if (dept == null || dept.getId() == null) {
                continue;
            }
            dept.setChildren(null);
            if (recalculateSubCount) {
                dept.setSubCount(0);
            }
            byId.put(dept.getId(), dept);
        }
        List<DeptDto> roots = new ArrayList<>();
        for (DeptDto dept : byId.values()) {
            DeptDto parent = dept.getPid() == null ? null : byId.get(dept.getPid());
            if (parent != null && !Objects.equals(parent.getId(), dept.getId())) {
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(dept);
                if (recalculateSubCount) {
                    parent.setSubCount(parent.getChildren().size());
                }
            } else {
                roots.add(dept);
            }
        }
        return roots;
    }

    /**
     * 解析本次部门查询应依据的权限码：显式传入时校验白名单，未传时优先 {@code dept:list} 并回退至 {@code user:list}
     *
     * @param operator 当前操作人
     * @param criteria 查询条件
     * @return 生效的操作权限码
     */
    private String resolveDeptQueryPermission(User operator, DeptQueryCriteria criteria) {
        if (criteria != null && StringUtils.isNotBlank(criteria.getPermission())) {
            String permission = criteria.getPermission().trim();
            if (!ALLOWED_DEPT_QUERY_PERMISSIONS.contains(permission)) {
                throw new BadRequestException("不支持的部门查询权限场景：" + permission);
            }
            return permission;
        }
        if (authorizationService.hasPermission(operator, DataScopePermissions.DEPT_LIST)) {
            return DataScopePermissions.DEPT_LIST;
        }
        return DataScopePermissions.USER_LIST;
    }

    /**
     * 判断部门查询条件中是否包含除默认控制字段外的有效业务过滤项（如名称、时间范围、pid 等）
     *
     * @param criteria 查询条件对象
     * @return 存在有效业务筛选条件返回 true
     * @throws IllegalAccessException 反射读取字段值失败时抛出
     */
    private boolean hasSearchFilter(DeptQueryCriteria criteria) throws IllegalAccessException {
        if (criteria == null) {
            return false;
        }
        List<Field> fields = QueryHelp.getAllFields(criteria.getClass(), new ArrayList<>());
        Set<String> ignoredFields = new HashSet<>(Arrays.asList("pidIsNull", "enabled", "ids", "permission"));
        for (Field field : fields) {
            if (ignoredFields.contains(field.getName())) {
                continue;
            }
            field.setAccessible(true);
            Object val = field.get(criteria);
            if (val instanceof String) {
                if (StringUtils.isNotBlank((String) val)) {
                    return true;
                }
            } else if (val instanceof Collection) {
                if (!((Collection<?>) val).isEmpty()) {
                    return true;
                }
            } else if (ObjectUtil.isNotNull(val)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 按部门 ID 查询详情（优先走 Redis 缓存）
     *
     * @param id 部门 ID
     * @return 部门 DTO
     */
    @Override
    public DeptDto findById(Long id) {
        String key = CacheKey.DEPT_ID + id;
        Dept dept = redisUtils.get(key, Dept.class);
        if (dept == null) {
            dept = deptRepository.findById(id).orElseGet(Dept::new);
            ValidationUtil.isNull(dept.getId(), "部门", "id", id);
            redisUtils.set(key, dept, 1, TimeUnit.DAYS);
        }
        return deptMapper.toDto(dept);
    }

    /**
     * 查询指定上级部门的直接子部门列表
     *
     * @param pid 上级部门 ID
     * @return 直接子部门列表
     */
    @Override
    public List<Dept> findByPid(long pid) {
        return deptRepository.findByPid(pid);
    }

    /**
     * 按角色 ID 查询自定义部门集合
     *
     * @param id 角色 ID
     * @return 自定义部门集合
     */
    @Override
    public Set<Dept> findByRoleId(Long id) {
        return deptRepository.findByRoleId(id);
    }

    /**
     * 新增部门并校验操作人 {@code dept:add} 数据范围，同步维护上级部门子节点计数与缓存
     *
     * @param resources 待新增的部门信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void create(Dept resources) {
        if (resources == null) {
            throw new BadRequestException("部门信息不能为空");
        }
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = authorizationService.resolveScope(operator, DataScopePermissions.DEPT_ADD);
        Long pid = resources.getPid();
        if (!scope.isAll()) {
            if (scope.getDeptIds().isEmpty()) {
                throw new BadRequestException("无权在当前数据范围内新增部门");
            }
            if (pid == null) {
                throw new BadRequestException("仅全部数据范围管理员可创建顶级部门");
            }
            if (!scope.getDeptIds().contains(pid)) {
                throw new BadRequestException("无权在该上级部门下新增子部门");
            }
        }
        if (pid != null && !deptRepository.findById(pid).isPresent()) {
            throw new BadRequestException("上级部门不存在");
        }
        resources.setSubCount(0);
        deptRepository.save(resources);
        updateSubCnt(pid);
        delCaches(pid);
    }

    /**
     * 更新部门信息，校验 {@code dept:edit} 数据范围与跨子树移动边界，防成环并同步刷新子节点计数与缓存
     *
     * @param resources 待更新的部门信息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Dept resources) {
        if (resources == null || resources.getId() == null) {
            throw new BadRequestException("部门ID不能为空");
        }
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT);
        if (!scope.isAll() && !scope.getDeptIds().contains(resources.getId())) {
            throw new BadRequestException("无权修改数据范围外的部门");
        }
        Dept dept = deptRepository.findById(resources.getId()).orElseGet(Dept::new);
        ValidationUtil.isNull(dept.getId(), "部门", "id", resources.getId());
        Long oldPid = dept.getPid();
        Long newPid = resources.getPid();
        if (newPid != null && dept.getId().equals(newPid)) {
            throw new BadRequestException("上级不能为自己");
        }
        if (!Objects.equals(oldPid, newPid)) {
            if (!scope.isAll()) {
                if (newPid == null) {
                    throw new BadRequestException("仅全部数据范围管理员可将部门设为顶级部门");
                }
                if (oldPid == null || !scope.getDeptIds().contains(oldPid)) {
                    throw new BadRequestException("无权变更当前数据范围边界部门的上级部门");
                }
                if (!scope.getDeptIds().contains(newPid)) {
                    throw new BadRequestException("无权将部门移动到数据范围外的上级部门");
                }
                Set<Long> subtreeIds = authorizationService.expandDeptAndChildren(dept.getId());
                if (!scope.getDeptIds().containsAll(subtreeIds)) {
                    throw new BadRequestException("无权移动包含数据范围外子部门的部门");
                }
            }
            if (newPid != null) {
                Dept newParent = deptRepository.findById(newPid).orElse(null);
                if (newParent == null) {
                    throw new BadRequestException("上级部门不存在");
                }
                // 多级成环校验：防止将上级设置为自身任意后代节点导致递归栈溢出
                Long parentId = newParent.getPid();
                Set<Long> visited = new HashSet<>();
                visited.add(newPid);
                while (parentId != null) {
                    if (parentId.equals(dept.getId()) || !visited.add(parentId)) {
                        throw new BadRequestException("部门上级不能形成循环");
                    }
                    Dept parent = deptRepository.findById(parentId).orElse(null);
                    if (parent == null) {
                        break;
                    }
                    parentId = parent.getPid();
                }
            }
        }
        dept.setName(resources.getName());
        dept.setDeptSort(resources.getDeptSort());
        dept.setEnabled(resources.getEnabled());
        dept.setPid(newPid);
        deptRepository.save(dept);
        updateSubCnt(oldPid);
        updateSubCnt(newPid);
        delCaches(dept.getId());
        if (oldPid != null) {
            delCaches(oldPid);
        }
        if (newPid != null && !newPid.equals(oldPid)) {
            delCaches(newPid);
        }
    }

    /**
     * 批量删除部门集合，校验 {@code dept:del} 数据范围，同步清理缓存并更新父节点子节点计数
     *
     * @param deptDtos 待删除的部门 DTO 集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Set<DeptDto> deptDtos) {
        if (CollUtil.isEmpty(deptDtos)) {
            return;
        }
        Set<Long> deptIds = deptDtos.stream()
                .filter(Objects::nonNull)
                .map(DeptDto::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        checkDeleteScope(deptIds);
        for (DeptDto deptDto : deptDtos) {
            if (deptDto == null || deptDto.getId() == null) {
                continue;
            }
            delCaches(deptDto.getId());
            deptRepository.deleteById(deptDto.getId());
            updateSubCnt(deptDto.getPid());
        }
    }

    /**
     * 按部门 ID 集合先校验 {@code dept:del} 数据范围，再展开全部子孙部门校验范围与关联关系后删除
     *
     * @param ids 待删除的部门 ID 集合
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(Set<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new BadRequestException("请选择需要删除的部门");
        }
        Set<Long> targetIds = ids.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (targetIds.isEmpty()) {
            throw new BadRequestException("请选择需要删除的部门");
        }
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = authorizationService.resolveScope(operator, DataScopePermissions.DEPT_DEL);
        if (!scope.isAll() && !scope.getDeptIds().containsAll(targetIds)) {
            throw new BadRequestException("无权删除数据范围外的部门");
        }
        Set<DeptDto> deptDtos = new LinkedHashSet<>();
        Set<Long> visited = new HashSet<>();
        for (Long id : targetIds) {
            Dept current = deptRepository.findById(id).orElse(null);
            if (current == null || current.getId() == null || !visited.add(current.getId())) {
                continue;
            }
            deptDtos.add(deptMapper.toDto(current));
            collectSubDeptDtos(current.getId(), deptDtos, visited);
        }
        if (deptDtos.isEmpty()) {
            return;
        }
        if (!scope.isAll()) {
            for (DeptDto deptDto : deptDtos) {
                if (!scope.getDeptIds().contains(deptDto.getId())) {
                    throw new BadRequestException("无权删除包含数据范围外子部门的部门");
                }
            }
        }
        verification(deptDtos);
        delete(deptDtos);
    }

    private void checkDeleteScope(Collection<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return;
        }
        User operator = authorizationService.getCurrentOperator();
        ActionDataScope scope = authorizationService.resolveScope(operator, DataScopePermissions.DEPT_DEL);
        if (!scope.isAll() && !scope.getDeptIds().containsAll(deptIds)) {
            throw new BadRequestException("无权删除数据范围外的部门");
        }
    }

    private void collectSubDeptDtos(Long pid, Set<DeptDto> deptDtos, Set<Long> visited) {
        List<Dept> children = deptRepository.findByPid(pid);
        if (CollUtil.isEmpty(children)) {
            return;
        }
        for (Dept child : children) {
            if (child == null || child.getId() == null || !visited.add(child.getId())) {
                continue;
            }
            deptDtos.add(deptMapper.toDto(child));
            collectSubDeptDtos(child.getId(), deptDtos, visited);
        }
    }

    /**
     * 将部门列表导出为 Excel
     *
     * @param deptDtos 待导出的部门 DTO 列表
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    @Override
    public void download(List<DeptDto> deptDtos, HttpServletResponse response) throws IOException {
        List<DeptExportVo> list = new ArrayList<>();
        for (DeptDto deptDTO : deptDtos) {
            DeptExportVo vo = new DeptExportVo();
            vo.setName(deptDTO.getName());
            vo.setEnabled(Boolean.TRUE.equals(deptDTO.getEnabled()) ? "启用" : "停用");
            vo.setCreateTime(deptDTO.getCreateTime());
            list.add(vo);
        }
        ExcelUtil.exportExcel(list, DeptExportVo.class, response);
    }

    /**
     * 递归收集指定部门列表及其全部下级子部门，用于级联删除与关联校验
     *
     * @param menuList 当前层级的部门列表
     * @param deptDtos 结果累积集合
     * @return 包含全部后代部门的 DTO 集合
     */
    @Override
    public Set<DeptDto> getDeleteDepts(List<Dept> menuList, Set<DeptDto> deptDtos) {
        for (Dept dept : menuList) {
            deptDtos.add(deptMapper.toDto(dept));
            List<Dept> depts = deptRepository.findByPid(dept.getId());
            if (CollUtil.isNotEmpty(depts)) {
                getDeleteDepts(depts, deptDtos);
            }
        }
        return deptDtos;
    }

    /**
     * 递归向上收集指定部门的同级部门与各级祖先部门，用于编辑弹窗回显完整层级路径
     *
     * @param deptDto 当前部门节点 DTO
     * @param depts   结果累积列表
     * @return 包含同级及所有祖先节点的部门 DTO 列表
     */
    @Override
    public List<DeptDto> getSuperior(DeptDto deptDto, List<Dept> depts) {
        return getSuperior(deptDto, depts, new HashSet<>());
    }

    private List<DeptDto> getSuperior(DeptDto deptDto, List<Dept> depts, Set<Long> visited) {
        if (deptDto == null || (deptDto.getId() != null && !visited.add(deptDto.getId()))) {
            return deptMapper.toDto(depts);
        }
        if (deptDto.getPid() == null) {
            depts.addAll(deptRepository.findByPidIsNull());
            return deptMapper.toDto(depts);
        }
        depts.addAll(deptRepository.findByPid(deptDto.getPid()));
        if (visited.contains(deptDto.getPid())) {
            return deptMapper.toDto(depts);
        }
        return getSuperior(findById(deptDto.getPid()), depts, visited);
    }

    /**
     * 按当前操作人在指定权限场景下的数据范围构建同级与上级部门树；
     * 非全量范围时严格限定在可见部门集合内建树，避免泄露越权的上级或兄弟部门
     *
     * @param ids        当前选中或正在编辑的部门 ID 列表
     * @param exclude    是否排除 {@code ids} 自身及其下级部门（编辑部门选上级时防止成环）
     * @param permission 权限场景码（如 {@code user:edit}、{@code dept:list}）
     * @return 包含 {@code totalElements} 与 {@code content} 的树形结构 Map
     */
    @Override
    public Object getSuperiorTree(List<Long> ids, Boolean exclude, String permission) {
        User operator = authorizationService.getCurrentOperator();
        DeptQueryCriteria permissionCarrier = new DeptQueryCriteria();
        permissionCarrier.setPermission(permission);
        String effectivePermission = resolveDeptQueryPermission(operator, permissionCarrier);
        ActionDataScope scope = authorizationService.resolveScope(operator, effectivePermission);

        if (scope.isAll()) {
            Set<DeptDto> deptSet = new LinkedHashSet<>();
            if (CollUtil.isNotEmpty(ids)) {
                for (Long id : ids) {
                    Dept deptEntity = deptRepository.findById(id).orElse(null);
                    if (deptEntity == null) {
                        continue;
                    }
                    DeptDto deptDto = deptMapper.toDto(deptEntity);
                    List<DeptDto> depts = getSuperior(deptDto, new ArrayList<>());
                    if (Boolean.TRUE.equals(exclude)) {
                        for (DeptDto data : depts) {
                            if (data.getId().equals(deptDto.getPid())) {
                                int currentSub = data.getSubCount() == null ? 0 : data.getSubCount();
                                data.setSubCount(Math.max(0, currentSub - 1));
                            }
                        }
                        // 编辑部门时不显示自己以及自己下级的数据，避免出现 PID 数据环形问题
                        depts = depts.stream().filter(i -> !ids.contains(i.getId())).collect(Collectors.toList());
                    }
                    deptSet.addAll(depts);
                }
            }
            return buildTree(new ArrayList<>(deptSet));
        }

        Set<Long> allowedDeptIds = new LinkedHashSet<>(scope.getDeptIds());
        Long operatorDeptId = operator.getDept() == null ? null : operator.getDept().getId();
        if (allowedDeptIds.isEmpty() && scope.isSelf() && operatorDeptId != null
                && (DataScopePermissions.USER_LIST.equals(effectivePermission)
                || DataScopePermissions.USER_EDIT.equals(effectivePermission))) {
            allowedDeptIds.add(operatorDeptId);
        }
        if (Boolean.TRUE.equals(exclude) && CollUtil.isNotEmpty(ids)) {
            for (Long id : ids) {
                Dept dept = deptRepository.findById(id).orElse(null);
                if (dept != null) {
                    Set<DeptDto> toExclude = getDeleteDepts(Collections.singletonList(dept), new HashSet<>());
                    toExclude.stream().map(DeptDto::getId).forEach(allowedDeptIds::remove);
                } else {
                    allowedDeptIds.remove(id);
                }
            }
        }
        if (allowedDeptIds.isEmpty()) {
            Map<String, Object> empty = new HashMap<>(2);
            empty.put("totalElements", 0);
            empty.put("content", new ArrayList<>());
            return empty;
        }

        Sort sort = Sort.by(Sort.Direction.ASC, "deptSort");
        DeptQueryCriteria criteria = new DeptQueryCriteria();
        criteria.setIds(new ArrayList<>(allowedDeptIds));
        List<DeptDto> allowedDepts = deptMapper.toDto(deptRepository.findAll(
                (root, criteriaQuery, criteriaBuilder) -> QueryHelp.getPredicate(root, criteria, criteriaBuilder), sort));
        return buildScopedTree(allowedDepts);
    }

    /**
     * 仅基于当前可见部门列表组装父子层级树，并按可见子节点数重写 {@code subCount}，避免前端对不可见子树显示展开箭头
     *
     * @param deptList 已按数据权限过滤后的可见部门 DTO 列表
     * @return 包含 {@code totalElements} 与 {@code content} 的树形结构 Map
     */
    private Map<String, Object> buildScopedTree(List<DeptDto> deptList) {
        if (CollUtil.isEmpty(deptList)) {
            Map<String, Object> empty = new HashMap<>(2);
            empty.put("totalElements", 0);
            empty.put("content", new ArrayList<>());
            return empty;
        }
        Map<Long, DeptDto> byId = new LinkedHashMap<>();
        for (DeptDto dept : deptList) {
            dept.setChildren(null);
            dept.setSubCount(0);
            byId.put(dept.getId(), dept);
        }
        List<DeptDto> roots = new ArrayList<>();
        for (DeptDto dept : byId.values()) {
            DeptDto parent = dept.getPid() == null ? null : byId.get(dept.getPid());
            if (parent != null) {
                if (parent.getChildren() == null) {
                    parent.setChildren(new ArrayList<>());
                }
                parent.getChildren().add(dept);
                parent.setSubCount(parent.getChildren().size());
            } else {
                roots.add(dept);
            }
        }
        Map<String, Object> result = new HashMap<>(2);
        result.put("totalElements", byId.size());
        result.put("content", roots);
        return result;
    }

    /**
     * 将扁平部门 DTO 列表组装为树形结构返回体
     *
     * @param deptDtos 部门 DTO 列表
     * @return 包含 {@code totalElements} 与 {@code content} 的结果 Map
     */
    @Override
    public Object buildTree(List<DeptDto> deptDtos) {
        Set<DeptDto> trees = new LinkedHashSet<>();
        Set<DeptDto> depts = new LinkedHashSet<>();
        List<String> deptNames = deptDtos.stream().map(DeptDto::getName).collect(Collectors.toList());
        boolean isChild;
        for (DeptDto deptDTO : deptDtos) {
            isChild = false;
            if (deptDTO.getPid() == null) {
                trees.add(deptDTO);
            }
            for (DeptDto it : deptDtos) {
                if (it.getPid() != null && deptDTO.getId().equals(it.getPid())) {
                    isChild = true;
                    if (deptDTO.getChildren() == null) {
                        deptDTO.setChildren(new ArrayList<>());
                    }
                    deptDTO.getChildren().add(it);
                }
            }
            if (isChild) {
                depts.add(deptDTO);
            } else if (deptDTO.getPid() != null) {
                Dept parent = deptRepository.findById(deptDTO.getPid()).orElse(null);
                if (parent == null || !deptNames.contains(parent.getName())) {
                    depts.add(deptDTO);
                }
            }
        }

        if (CollectionUtil.isEmpty(trees)) {
            trees = depts;
        }
        Map<String, Object> map = new HashMap<>(2);
        map.put("totalElements", deptDtos.size());
        map.put("content", CollectionUtil.isEmpty(trees) ? deptDtos : trees);
        return map;
    }

    /**
     * 删除部门前校验是否存在关联用户或角色自定义数据权限引用
     *
     * @param deptDtos 待删除的部门 DTO 集合
     */
    @Override
    public void verification(Set<DeptDto> deptDtos) {
        Set<Long> deptIds = deptDtos.stream().map(DeptDto::getId).collect(Collectors.toSet());
        if (userRepository.countByDepts(deptIds) > 0) {
            throw new BadRequestException("所选部门存在用户关联，请解除后再试！");
        }
        if (roleRepository.countByDepts(deptIds) > 0) {
            throw new BadRequestException("所选部门存在角色自定义数据权限关联，请解除后再试！");
        }
    }

    /**
     * 重新统计并回写指定部门的直接子部门数量
     *
     * @param deptId 部门 ID
     */
    private void updateSubCnt(Long deptId) {
        if (deptId != null) {
            int count = deptRepository.countByPid(deptId);
            deptRepository.updateSubCntById(count, deptId);
        }
    }

    /**
     * 对可见部门集合去重并提取当前视野内的顶层根节点，同时将每个节点的 {@code subCount} 修正为可见子节点数
     *
     * @param list 按数据权限查出的可见部门列表
     * @return 可见视野内的顶层部门 DTO 列表
     */
    private List<DeptDto> deduplicationAndAdjustSubCount(List<DeptDto> list) {
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyList();
        }
        Set<Long> visibleIds = list.stream().map(DeptDto::getId).collect(Collectors.toSet());
        Map<Long, Long> visibleChildCounts = list.stream()
                .filter(d -> d.getPid() != null)
                .collect(Collectors.groupingBy(DeptDto::getPid, Collectors.counting()));
        List<DeptDto> roots = new ArrayList<>();
        for (DeptDto dept : list) {
            dept.setSubCount(visibleChildCounts.getOrDefault(dept.getId(), 0L).intValue());
            if (dept.getPid() == null || !visibleIds.contains(dept.getPid())) {
                roots.add(dept);
            }
        }
        return roots;
    }

    /**
     * 清理指定部门缓存
     *
     * @param id 部门 ID
     */
    public void delCaches(Long id) {
        if (id != null) {
            redisUtils.del(CacheKey.DEPT_ID + id);
        }
    }
}

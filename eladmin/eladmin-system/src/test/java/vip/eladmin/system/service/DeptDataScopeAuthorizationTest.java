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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.controller.DeptController;
import vip.eladmin.system.convert.DeptMapper;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.query.DeptQueryCriteria;
import vip.eladmin.system.model.resp.DeptDto;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.impl.DeptServiceImpl;

import jakarta.servlet.http.HttpServletResponse;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 部门增删改数据权限校验与级联防越权单元测试（关联 Issue #948）
 */
@ExtendWith(MockitoExtension.class)
class DeptDataScopeAuthorizationTest {

    @Mock
    private DeptRepository deptRepository;
    @Mock
    private DeptMapper deptMapper;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RedisUtils redisUtils;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private AuthorizationService authorizationService;

    private DeptServiceImpl deptService;

    @BeforeEach
    void setUp() {
        deptService = new DeptServiceImpl(deptRepository, deptMapper, userRepository, redisUtils, roleRepository, authorizationService);
    }

    @Test
    void updateRejectsExternalDepartmentReparenting() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_EDIT, 10L, "deptMgr", sets(7L), false));

        Dept updateReq = dept(8L, 7L, "华北分部");

        assertThrows(BadRequestException.class, () -> deptService.update(updateReq));
        verify(deptRepository, never()).save(any(Dept.class));
    }

    @Test
    void updateRejectsMovingToOutOfScopeParentOrTopLevel() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_EDIT, 10L, "deptMgr", sets(7L, 11L), false));
        when(deptRepository.findById(11L)).thenReturn(Optional.of(dept(11L, 7L, "开发组")));

        assertThrows(BadRequestException.class, () -> deptService.update(dept(11L, 8L, "开发组")));
        assertThrows(BadRequestException.class, () -> deptService.update(dept(11L, null, "开发组")));
        verify(deptRepository, never()).save(any(Dept.class));
    }

    @Test
    void updateRejectsMovingBoundaryRootButAllowsRenamingWithoutPidChange() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_EDIT, 10L, "deptMgr", sets(7L, 8L), false));
        Dept existing = dept(8L, 1L, "华北分部");
        when(deptRepository.findById(8L)).thenReturn(Optional.of(existing));

        assertThrows(BadRequestException.class, () -> deptService.update(dept(8L, 7L, "华北分部")));
        verify(deptRepository, never()).save(any(Dept.class));

        Dept renameReq = dept(8L, 1L, "华北分部-调整");
        deptService.update(renameReq);
        verify(deptRepository).save(existing);
        assertEquals("华北分部-调整", existing.getName());
        assertEquals(Long.valueOf(1L), existing.getPid());
    }

    @Test
    void updateRejectsMovingDeptWithOutOfScopeDescendant() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_EDIT, 10L, "deptMgr", sets(7L, 10L, 11L), false));
        when(deptRepository.findById(11L)).thenReturn(Optional.of(dept(11L, 10L, "平台组")));
        when(authorizationService.expandDeptAndChildren(11L)).thenReturn(sets(11L, 99L));

        assertThrows(BadRequestException.class, () -> deptService.update(dept(11L, 7L, "平台组")));
        verify(deptRepository, never()).save(any(Dept.class));
    }

    @Test
    void updateAllowsMovingWithinOwnedSubtree() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_EDIT, 10L, "deptMgr", sets(7L, 11L, 12L), false));

        Dept existing = dept(12L, 7L, "前端小组");
        Dept newParent = dept(11L, 7L, "研发部");
        when(deptRepository.findById(12L)).thenReturn(Optional.of(existing));
        when(deptRepository.findById(11L)).thenReturn(Optional.of(newParent));
        when(deptRepository.findById(7L)).thenReturn(Optional.of(dept(7L, null, "华南分部")));
        when(authorizationService.expandDeptAndChildren(12L)).thenReturn(sets(12L));
        when(deptRepository.countByPid(7L)).thenReturn(1);
        when(deptRepository.countByPid(11L)).thenReturn(1);

        deptService.update(dept(12L, 11L, "前端小组-新"));

        verify(deptRepository).save(existing);
        assertEquals(Long.valueOf(11L), existing.getPid());
        assertEquals("前端小组-新", existing.getName());
        verify(deptRepository).updateSubCntById(1, 7L);
        verify(deptRepository).updateSubCntById(1, 11L);
        verify(redisUtils).del(CacheKey.DEPT_ID + 12L);
        verify(redisUtils).del(CacheKey.DEPT_ID + 7L);
        verify(redisUtils).del(CacheKey.DEPT_ID + 11L);
    }

    @Test
    void updateRejectsMultiLevelCycleAndMissingParentForAdmin() {
        User admin = user(1L, "admin", 1L);
        when(authorizationService.getCurrentOperator()).thenReturn(admin);
        when(authorizationService.resolveScope(admin, DataScopePermissions.DEPT_EDIT))
                .thenReturn(ActionDataScope.all(DataScopePermissions.DEPT_EDIT, 1L, "admin"));

        Dept root = dept(7L, null, "华南分部");
        Dept child = dept(11L, 7L, "研发部");
        Dept grandChild = dept(12L, 11L, "后端组");
        when(deptRepository.findById(7L)).thenReturn(Optional.of(root));
        when(deptRepository.findById(12L)).thenReturn(Optional.of(grandChild));
        when(deptRepository.findById(11L)).thenReturn(Optional.of(child));
        when(deptRepository.findById(999L)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> deptService.update(dept(7L, 12L, "华南分部")));
        assertThrows(BadRequestException.class, () -> deptService.update(dept(7L, 999L, "华南分部")));
        verify(deptRepository, never()).save(any(Dept.class));
    }

    @Test
    void createEnforcesDeptAddDataScopeAndParentExistence() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_ADD))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_ADD, 10L, "deptMgr", sets(7L), false));

        assertThrows(BadRequestException.class, () -> deptService.create(dept(null, null, "非法顶级")));
        assertThrows(BadRequestException.class, () -> deptService.create(dept(null, 8L, "跨部门新增")));
        verify(deptRepository, never()).save(any(Dept.class));

        when(deptRepository.findById(7L)).thenReturn(Optional.of(dept(7L, null, "华南分部")));
        when(deptRepository.countByPid(7L)).thenReturn(1);
        Dept allowedCreate = dept(null, 7L, "新建测试组");
        deptService.create(allowedCreate);
        verify(deptRepository).save(allowedCreate);
        verify(redisUtils).del(CacheKey.DEPT_ID + 7L);

        User admin = user(1L, "admin", 1L);
        when(authorizationService.getCurrentOperator()).thenReturn(admin);
        when(authorizationService.resolveScope(admin, DataScopePermissions.DEPT_ADD))
                .thenReturn(ActionDataScope.all(DataScopePermissions.DEPT_ADD, 1L, "admin"));
        Dept adminTop = dept(null, null, "新总部");
        deptService.create(adminTop);
        verify(deptRepository).save(adminTop);
    }

    @Test
    void deleteByIdsEnforcesDeptDelScopeBeforeAssociationVerification() {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_DEL))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_DEL, 10L, "deptMgr", sets(7L, 11L, 12L), false));

        // 直接删范围外部门 8：应在关联校验前拒绝
        assertThrows(BadRequestException.class, () -> deptService.deleteByIds(sets(8L)));
        verify(userRepository, never()).countByDepts(anySet());

        // 删范围内 11，但展开后包含范围外子部门 99：应在关联校验前拒绝
        Dept dept11 = dept(11L, 7L, "研发部");
        Dept dept99 = dept(99L, 11L, "外部子部门");
        when(deptRepository.findById(11L)).thenReturn(Optional.of(dept11));
        when(deptRepository.findByPid(11L)).thenReturn(Collections.singletonList(dept99));
        when(deptMapper.toDto(dept11)).thenReturn(deptDto(11L, 7L, "研发部"));
        when(deptMapper.toDto(dept99)).thenReturn(deptDto(99L, 11L, "外部子部门"));
        assertThrows(BadRequestException.class, () -> deptService.deleteByIds(sets(11L)));
        verify(userRepository, never()).countByDepts(anySet());

        // 删完全在范围内且无关联的部门 12
        Dept dept12 = dept(12L, 11L, "前端小组");
        when(deptRepository.findById(12L)).thenReturn(Optional.of(dept12));
        when(deptRepository.findByPid(12L)).thenReturn(Collections.emptyList());
        when(deptMapper.toDto(dept12)).thenReturn(deptDto(12L, 11L, "前端小组"));
        when(userRepository.countByDepts(sets(12L))).thenReturn(0);
        when(roleRepository.countByDepts(sets(12L))).thenReturn(0);
        when(deptRepository.countByPid(11L)).thenReturn(0);

        deptService.deleteByIds(sets(12L));
        verify(deptRepository).deleteById(12L);
        verify(redisUtils).del(CacheKey.DEPT_ID + 12L);
    }

    @Test
    void exportDeptForcesDeptListPermission() throws Exception {
        DeptService mockDeptService = mock(DeptService.class);
        DeptController controller = new DeptController(mockDeptService);
        HttpServletResponse response = mock(HttpServletResponse.class);
        DeptQueryCriteria criteria = new DeptQueryCriteria();
        criteria.setPermission(DataScopePermissions.USER_LIST);
        when(mockDeptService.queryAll(any(DeptQueryCriteria.class), eq(false))).thenReturn(Collections.emptyList());

        controller.exportDept(response, criteria);

        ArgumentCaptor<DeptQueryCriteria> captor = ArgumentCaptor.forClass(DeptQueryCriteria.class);
        verify(mockDeptService).queryAll(captor.capture(), eq(false));
        assertEquals(DataScopePermissions.DEPT_LIST, captor.getValue().getPermission());
        verify(mockDeptService).download(anyList(), eq(response));
    }

    @Test
    void queryTreeBuildsFullHierarchyForAllScope() throws Exception {
        User admin = user(1L, "admin", 1L);
        when(authorizationService.getCurrentOperator()).thenReturn(admin);
        when(authorizationService.hasPermission(admin, DataScopePermissions.DEPT_LIST)).thenReturn(true);
        when(authorizationService.resolveScope(admin, DataScopePermissions.DEPT_LIST))
                .thenReturn(ActionDataScope.all(DataScopePermissions.DEPT_LIST, 1L, "admin"));

        DeptDto root = deptDto(1L, null, "总公司");
        root.setSubCount(99);
        DeptDto branch = deptDto(7L, 1L, "华南分部");
        branch.setSubCount(0);
        DeptDto team = deptDto(11L, 7L, "研发组");
        team.setSubCount(5);

        when(deptRepository.findAll(ArgumentMatchers.<Specification<Dept>>any(), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        when(deptMapper.toDto(anyList())).thenReturn(Arrays.asList(root, branch, team));

        DeptQueryCriteria criteria = new DeptQueryCriteria();
        criteria.setPidIsNull(true);
        List<DeptDto> tree = deptService.queryTree(criteria);

        assertNull(criteria.getPidIsNull());
        assertEquals(1, tree.size());
        assertEquals(Long.valueOf(1L), tree.get(0).getId());
        assertEquals(Integer.valueOf(1), tree.get(0).getSubCount());
        assertNotNull(tree.get(0).getChildren());
        assertEquals(Long.valueOf(7L), tree.get(0).getChildren().get(0).getId());
        assertEquals(Integer.valueOf(1), tree.get(0).getChildren().get(0).getSubCount());
        assertEquals(Long.valueOf(11L), tree.get(0).getChildren().get(0).getChildren().get(0).getId());
        assertEquals(Integer.valueOf(0), tree.get(0).getChildren().get(0).getChildren().get(0).getSubCount());
    }

    @Test
    void queryTreeScopesToAllowedDeptsAndPromotesOrphanRoots() throws Exception {
        User operator = user(10L, "deptMgr", 7L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.hasPermission(operator, DataScopePermissions.DEPT_LIST)).thenReturn(true);
        when(authorizationService.resolveScope(operator, DataScopePermissions.DEPT_LIST))
                .thenReturn(ActionDataScope.of(DataScopePermissions.DEPT_LIST, 10L, "deptMgr", sets(7L, 11L), false));

        DeptDto branch = deptDto(7L, 1L, "华南分部");
        branch.setSubCount(5);
        DeptDto team = deptDto(11L, 7L, "研发组");
        team.setSubCount(2);

        when(deptRepository.findAll(ArgumentMatchers.<Specification<Dept>>any(), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        when(deptMapper.toDto(anyList())).thenReturn(Arrays.asList(branch, team));

        DeptQueryCriteria criteria = new DeptQueryCriteria();
        List<DeptDto> tree = deptService.queryTree(criteria);

        assertEquals(Arrays.asList(7L, 11L), criteria.getIds());
        assertEquals(1, tree.size());
        assertEquals(Long.valueOf(7L), tree.get(0).getId());
        assertEquals(Integer.valueOf(1), tree.get(0).getSubCount());
        assertEquals(1, tree.get(0).getChildren().size());
        assertEquals(Long.valueOf(11L), tree.get(0).getChildren().get(0).getId());
        assertEquals(Integer.valueOf(0), tree.get(0).getChildren().get(0).getSubCount());
    }

    @Test
    void queryTreePreservesMatchedNodesWhenFiltering() throws Exception {
        User admin = user(1L, "admin", 1L);
        when(authorizationService.getCurrentOperator()).thenReturn(admin);
        when(authorizationService.hasPermission(admin, DataScopePermissions.DEPT_LIST)).thenReturn(true);
        when(authorizationService.resolveScope(admin, DataScopePermissions.DEPT_LIST))
                .thenReturn(ActionDataScope.all(DataScopePermissions.DEPT_LIST, 1L, "admin"));

        DeptDto matchedChild = deptDto(11L, 7L, "研发组");
        matchedChild.setSubCount(2);
        when(deptRepository.findAll(ArgumentMatchers.<Specification<Dept>>any(), any(Sort.class)))
                .thenReturn(Collections.emptyList());
        when(deptMapper.toDto(anyList())).thenReturn(Collections.singletonList(matchedChild));

        DeptQueryCriteria criteria = new DeptQueryCriteria();
        criteria.setName("研发");
        List<DeptDto> tree = deptService.queryTree(criteria);

        assertEquals(1, tree.size());
        assertEquals(Long.valueOf(11L), tree.get(0).getId());
        assertEquals(Integer.valueOf(2), tree.get(0).getSubCount());
        assertNull(tree.get(0).getChildren());
    }

    private static User user(Long id, String username, Long deptId) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setDept(dept(deptId, null, "dept-" + deptId));
        return u;
    }

    private static Dept dept(Long id, Long pid, String name) {
        Dept d = new Dept();
        d.setId(id);
        d.setPid(pid);
        d.setName(name);
        d.setDeptSort(1);
        d.setEnabled(true);
        return d;
    }

    private static DeptDto deptDto(Long id, Long pid, String name) {
        DeptDto dto = new DeptDto();
        dto.setId(id);
        dto.setPid(pid);
        dto.setName(name);
        dto.setDeptSort(1);
        dto.setEnabled(true);
        return dto;
    }

    private static Set<Long> sets(Long... ids) {
        return new LinkedHashSet<>(Arrays.asList(ids));
    }
}

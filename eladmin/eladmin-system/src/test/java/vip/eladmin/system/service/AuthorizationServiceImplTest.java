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

import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.entity.Dept;
import vip.eladmin.system.model.entity.Menu;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.model.resp.DeptSmallDto;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.service.impl.AuthorizationServiceImpl;
import vip.eladmin.system.convert.RoleSmallMapper;
import vip.eladmin.common.model.ActionDataScope;
import vip.eladmin.common.enums.DataScopeEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * {@link AuthorizationServiceImpl} 分操作数据范围聚合、角色白名单及行级操作标记单元测试
 */
@ExtendWith(MockitoExtension.class)
class AuthorizationServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private DeptRepository deptRepository;
    @Mock
    private RoleSmallMapper roleSmallMapper;

    private AuthorizationServiceImpl authorizationService;

    @BeforeEach
    void setUp() {
        authorizationService = new AuthorizationServiceImpl(userRepository, roleRepository, deptRepository, roleSmallMapper);
    }

    @Test
    void multiRoleScopeMergesStrictlyPerPermissionWithoutCrossPollution() {
        User operator = buildUser(10L, "subadmin", 7L, false);
        Role readAllRole = buildRole(2L, DataScopeEnum.ALL.getCode(), null, "user:list");
        Role deptEditRole = buildRole(3L, DataScopeEnum.DEPT.getCode(), "5", "user:list", "user:edit", "user:assignRole");

        when(roleRepository.findByUserId(10L)).thenReturn(new LinkedHashSet<>(Arrays.asList(readAllRole, deptEditRole)));

        ActionDataScope listScope = authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST);
        ActionDataScope editScope = authorizationService.resolveScope(operator, DataScopePermissions.USER_EDIT);
        ActionDataScope delScope = authorizationService.resolveScope(operator, DataScopePermissions.USER_DEL);

        assertTrue(listScope.isAll());
        assertFalse(editScope.isAll());
        assertEquals(Collections.singleton(7L), editScope.getDeptIds());
        assertTrue(delScope.isDenied());
    }

    @Test
    void deptAndChildAndCustomScopesUnionCorrectly() {
        User operator = buildUser(10L, "mgr", 7L, false);
        Role childRole = buildRole(3L, DataScopeEnum.DEPT_AND_CHILD.getCode(), null, "user:list");
        Role customRole = buildRole(4L, DataScopeEnum.CUSTOM.getCode(), null, "user:list");

        when(roleRepository.findByUserId(10L)).thenReturn(new LinkedHashSet<>(Arrays.asList(childRole, customRole)));
        when(roleRepository.findDeptIdsByRoleIds(Collections.singleton(4L))).thenReturn(Collections.singleton(9L));
        when(deptRepository.findAll()).thenReturn(Arrays.asList(
                buildDept(7L, null),
                buildDept(8L, 7L),
                buildDept(9L, null)
        ));

        ActionDataScope scope = authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST);
        assertEquals(new LinkedHashSet<>(Arrays.asList(9L, 7L, 8L)), scope.getDeptIds());
    }

    @Test
    void checkUserCreateAllowsRolelessInDeptAndRejectsOutOfWhitelistRole() {
        User operator = buildUser(10L, "subadmin", 7L, false);
        Role mgrRole = buildRole(3L, DataScopeEnum.DEPT.getCode(), "5", "user:add", "user:assignRole");
        when(roleRepository.findByUserId(10L)).thenReturn(Collections.singleton(mgrRole));

        User roleless = buildUser(null, "newbie", 7L, false);
        roleless.setRoles(Collections.emptySet());
        assertDoesNotThrow(() -> authorizationService.checkUserCreate(operator, roleless));

        User forbiddenRoleUser = buildUser(null, "escalate", 7L, false);
        Role forbiddenRole = buildRole(6L, DataScopeEnum.ALL.getCode(), null);
        forbiddenRoleUser.setRoles(Collections.singleton(forbiddenRole));
        when(roleRepository.findAllById(Collections.singleton(6L))).thenReturn(Collections.singletonList(forbiddenRole));

        assertThrows(BadRequestException.class, () -> authorizationService.checkUserCreate(operator, forbiddenRoleUser));
    }

    @Test
    void checkUserAssignRolesRejectsSelfAndOutOfWhitelistTarget() {
        User operator = buildUser(10L, "subadmin", 7L, false);
        assertThrows(BadRequestException.class, () ->
                authorizationService.checkUserAssignRoles(operator, operator, Collections.emptyList(), Collections.emptySet()));

        User target = buildUser(20L, "emp", 7L, false);
        Role mgrRole = buildRole(3L, DataScopeEnum.DEPT.getCode(), "5", "user:assignRole");
        Role targetHighRole = buildRole(9L, DataScopeEnum.ALL.getCode(), null);
        when(roleRepository.findByUserId(10L)).thenReturn(Collections.singleton(mgrRole));

        assertThrows(BadRequestException.class, () ->
                authorizationService.checkUserAssignRoles(operator, target, Collections.singleton(targetHighRole), Collections.emptySet()));
    }

    @Test
    void preventsDisablingDemotingOrDeletingLastEnabledSuperAdmin() {
        User superAdmin = buildUser(1L, "admin", 7L, true);
        superAdmin.setEnabled(true);
        Role superAdminRole = buildRoleWithCode(1L, ElConstant.SUPER_ADMIN_ROLE, DataScopeEnum.ALL.getCode(), null);
        Role normalRole = buildRoleWithCode(2L, "user", DataScopeEnum.DEPT.getCode(), null);

        User disableReq = buildUser(1L, "admin", 7L, true);
        disableReq.setEnabled(false);
        when(userRepository.countEnabledByRoleCode(ElConstant.SUPER_ADMIN_ROLE)).thenReturn(1);
        assertThrows(BadRequestException.class, () ->
                authorizationService.checkUserUpdate(superAdmin, superAdmin, Collections.singleton(superAdminRole), disableReq));

        User anotherAdmin = buildUser(9L, "admin2", 7L, true);
        anotherAdmin.setEnabled(true);
        when(roleRepository.findAllById(Collections.singleton(2L))).thenReturn(Collections.singletonList(normalRole));
        assertThrows(BadRequestException.class, () ->
                authorizationService.checkUserAssignRoles(superAdmin, anotherAdmin,
                        Collections.singleton(superAdminRole), Collections.singleton(2L)));

        when(roleRepository.findByUserId(9L)).thenReturn(Collections.singleton(superAdminRole));
        assertThrows(BadRequestException.class, () ->
                authorizationService.checkUserDelete(superAdmin, Collections.singletonList(anotherAdmin)));
    }

    @Test
    void populateUserActionFlagsComputesPerRowPermissionsAccurately() {
        User operator = buildUser(10L, "subadmin", 7L, false);
        Role readAllRole = buildRole(2L, DataScopeEnum.ALL.getCode(), null, "user:list");
        Role deptEditRole = buildRole(3L, DataScopeEnum.DEPT.getCode(), "5", "user:list", "user:edit", "user:assignRole");
        when(roleRepository.findByUserId(10L)).thenReturn(new LinkedHashSet<>(Arrays.asList(readAllRole, deptEditRole)));

        UserDto adminRow = buildUserDto(1L, 7L, true);
        UserDto sameDeptAllowed = buildUserDto(20L, 7L, false, 5L);
        UserDto sameDeptOutOfWhitelist = buildUserDto(21L, 7L, false, 9L);
        UserDto otherDeptAllowed = buildUserDto(22L, 8L, false, 5L);

        authorizationService.populateUserActionFlags(operator,
                Arrays.asList(adminRow, sameDeptAllowed, sameDeptOutOfWhitelist, otherDeptAllowed));

        assertFalse(adminRow.getCanEdit());
        assertFalse(adminRow.getCanAssignRole());

        assertTrue(sameDeptAllowed.getCanEdit());
        assertTrue(sameDeptAllowed.getCanAssignRole());
        assertFalse(sameDeptAllowed.getCanDelete());
        assertFalse(sameDeptAllowed.getCanResetPwd());

        assertFalse(sameDeptOutOfWhitelist.getCanEdit());
        assertFalse(sameDeptOutOfWhitelist.getCanAssignRole());

        assertFalse(otherDeptAllowed.getCanEdit());
        assertFalse(otherDeptAllowed.getCanAssignRole());
    }

    private User buildUser(Long id, String username, Long deptId, boolean isAdmin) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(true);
        if (deptId != null) {
            Dept dept = new Dept();
            dept.setId(deptId);
            user.setDept(dept);
        }
        if (isAdmin) {
            user.setRoles(Collections.singleton(buildRoleWithCode(1L, ElConstant.SUPER_ADMIN_ROLE, DataScopeEnum.ALL.getCode(), null)));
        }
        return user;
    }

    private UserDto buildUserDto(Long id, Long deptId, boolean isAdmin, Long... roleIds) {
        UserDto dto = new UserDto();
        dto.setId(id);
        if (deptId != null) {
            DeptSmallDto dept = new DeptSmallDto();
            dept.setId(deptId);
            dto.setDept(dept);
        }
        Set<RoleSmallDto> roles = new LinkedHashSet<>();
        if (isAdmin && roleIds.length == 0) {
            RoleSmallDto superAdminRole = new RoleSmallDto();
            superAdminRole.setId(1L);
            superAdminRole.setCode(ElConstant.SUPER_ADMIN_ROLE);
            roles.add(superAdminRole);
        }
        for (Long roleId : roleIds) {
            RoleSmallDto role = new RoleSmallDto();
            role.setId(roleId);
            role.setCode(isAdmin && roleId == 1L ? ElConstant.SUPER_ADMIN_ROLE : "role_" + roleId);
            roles.add(role);
        }
        dto.setRoles(roles);
        return dto;
    }

    private Role buildRole(Long id, String dataScope, String assignableRoleIdsRaw, String... permissions) {
        return buildRoleWithCode(id, "role_" + id, dataScope, assignableRoleIdsRaw, permissions);
    }

    private Role buildRoleWithCode(Long id, String code, String dataScope, String assignableRoleIdsRaw, String... permissions) {
        Role role = new Role();
        role.setId(id);
        role.setCode(code);
        role.setDataScope(dataScope);
        role.setAssignableRoleIdsRaw(assignableRoleIdsRaw);
        Set<Menu> menus = new LinkedHashSet<>();
        long menuId = (id == null ? 1L : id) * 100;
        for (String perm : permissions) {
            Menu menu = new Menu();
            menu.setId(menuId++);
            menu.setPermission(perm);
            menus.add(menu);
        }
        role.setMenus(menus);
        return role;
    }

    private Dept buildDept(Long id, Long pid) {
        Dept dept = new Dept();
        dept.setId(id);
        dept.setPid(pid);
        return dept;
    }
}

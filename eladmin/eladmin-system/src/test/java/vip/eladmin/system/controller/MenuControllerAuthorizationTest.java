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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import vip.eladmin.common.constant.CacheKey;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.common.utils.RedisUtils;
import vip.eladmin.system.auth.service.UserCacheManager;
import vip.eladmin.system.convert.MenuMapper;
import vip.eladmin.system.convert.RoleMapper;
import vip.eladmin.system.convert.RoleSmallMapper;
import vip.eladmin.system.model.entity.Menu;
import vip.eladmin.system.model.entity.Role;
import vip.eladmin.system.model.entity.User;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.MenuDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.repository.DeptRepository;
import vip.eladmin.system.repository.MenuRepository;
import vip.eladmin.system.repository.RoleRepository;
import vip.eladmin.system.repository.UserRepository;
import vip.eladmin.system.service.MenuService;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.impl.AuthorizationServiceImpl;
import vip.eladmin.system.service.impl.MenuServiceImpl;
import vip.eladmin.system.service.impl.RoleServiceImpl;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.*;

/**
 * 菜单写操作超管权限校验与保留权限标识纵深防御单元测试（关联 Issue #947）
 */
@ExtendWith(MockitoExtension.class)
class MenuControllerAuthorizationTest {

    @Mock
    private MenuService menuService;
    @Mock
    private MenuMapper menuMapper;
    @Mock
    private UserRepository userRepository;
    @Mock
    private RoleRepository roleRepository;
    @Mock
    private DeptRepository deptRepository;
    @Mock
    private MenuRepository menuRepository;
    @Mock
    private RoleMapper roleMapper;
    @Mock
    private RoleSmallMapper roleSmallMapper;
    @Mock
    private RoleService roleService;
    @Mock
    private RedisUtils redisUtils;
    @Mock
    private UserCacheManager userCacheManager;

    private AuthorizationServiceImpl authorizationService;
    private MenuController menuController;
    private MenuServiceImpl realMenuService;
    private RoleServiceImpl realRoleService;

    @BeforeEach
    void setUp() {
        authorizationService = spy(new AuthorizationServiceImpl(userRepository, roleRepository, deptRepository, roleSmallMapper));
        menuController = new MenuController(menuService, menuMapper, authorizationService);
        realMenuService = new MenuServiceImpl(menuRepository, userRepository, menuMapper, roleService, redisUtils, userCacheManager);
        realRoleService = new RoleServiceImpl(roleRepository, deptRepository, menuRepository, roleMapper, roleSmallMapper, redisUtils, userRepository, userCacheManager);
    }

    @Test
    void nonAdminCannotCreateUpdateOrDeleteMenus() {
        User operator = buildUser(10L, "delegated", false);
        doReturn(operator).when(authorizationService).getCurrentOperator();

        Menu createReq = buildMenu(null, "越权按钮", "user:list", 2);
        Menu updateReq = buildMenu(53L, "菜单编辑", "user:list", 2);
        Set<Long> deleteIds = Collections.singleton(53L);

        assertThrows(BadRequestException.class, () -> menuController.createMenu(createReq));
        assertThrows(BadRequestException.class, () -> menuController.updateMenu(updateReq));
        assertThrows(BadRequestException.class, () -> menuController.deleteMenu(deleteIds));
        verifyNoInteractions(menuService);
    }

    @Test
    void adminCanCreateUpdateAndDeleteMenus() {
        User admin = buildUser(1L, "admin", true);
        doReturn(admin).when(authorizationService).getCurrentOperator();

        Menu createReq = buildMenu(null, "测试菜单", "test:list", 1);
        ResponseEntity<Object> createResp = menuController.createMenu(createReq);
        assertEquals(HttpStatus.CREATED, createResp.getStatusCode());
        verify(menuService).create(createReq);

        Menu updateReq = buildMenu(53L, "菜单编辑", "menu:edit", 2);
        ResponseEntity<Object> updateResp = menuController.updateMenu(updateReq);
        assertEquals(HttpStatus.NO_CONTENT, updateResp.getStatusCode());
        verify(menuService).update(updateReq);

        Menu target = buildMenu(53L, "菜单编辑", "menu:edit", 2);
        when(menuService.getMenus(53L)).thenReturn(Collections.emptyList());
        when(menuService.findOne(53L)).thenReturn(target);
        when(menuMapper.toEntity(Collections.emptyList())).thenReturn(Collections.emptyList());
        when(menuService.getChildMenus(anyList(), anySet())).thenAnswer(invocation -> invocation.getArgument(1));

        ResponseEntity<Object> deleteResp = menuController.deleteMenu(Collections.singleton(53L));
        assertEquals(HttpStatus.OK, deleteResp.getStatusCode());
        verify(menuService).delete(anySet());
    }

    @Test
    void adminDeleteMenusRejectsEmptyIds() {
        User admin = buildUser(1L, "admin", true);
        doReturn(admin).when(authorizationService).getCurrentOperator();

        assertThrows(BadRequestException.class, () -> menuController.deleteMenu(Collections.emptySet()));
        verifyNoInteractions(menuService);
    }

    @Test
    void menuServiceRejectsReservedAdminPermissionOnCreateAndUpdate() {
        Menu createReq = buildMenu(null, "提权菜单", "admin", 2);
        assertThrows(BadRequestException.class, () -> realMenuService.create(createReq));

        Menu rolePrefixedReq = buildMenu(null, "前缀绕过", "ROLE_super_admin", 2);
        assertThrows(BadRequestException.class, () -> realMenuService.create(rolePrefixedReq));

        Menu updateReq = buildMenu(53L, "提权按钮", " super_admin ", 2);
        assertThrows(BadRequestException.class, () -> realMenuService.update(updateReq));

        verifyNoInteractions(menuRepository);
    }

    @Test
    void buildPermissionsFiltersOutReservedAdminAndSeparatesRolesFromPermissions() {
        UserDto userDto = new UserDto();
        userDto.setId(20L);

        Menu normalMenu = buildMenu(101L, "菜单列表", "menu:list", 1);
        Menu reservedMenu = buildMenu(102L, "越权菜单", " Admin ", 2);
        Menu rolePrefixedMenu = buildMenu(103L, "越权角色前缀", "ROLE_super_admin", 2);
        Role role = new Role();
        role.setId(2L);
        role.setCode("dept_mgr");
        role.setMenus(new LinkedHashSet<>(Arrays.asList(normalMenu, reservedMenu, rolePrefixedMenu)));

        when(userCacheManager.authorizationCacheKey(CacheKey.ROLE_AUTH, 20L)).thenReturn(CacheKey.ROLE_AUTH + 20L);
        when(redisUtils.getList(CacheKey.ROLE_AUTH + 20L, AuthorityDto.class)).thenReturn(null);
        when(roleRepository.findByUserId(20L)).thenReturn(Collections.singleton(role));

        List<AuthorityDto> authorities = realRoleService.buildPermissions(userDto);
        assertEquals(2, authorities.size());
        assertEquals(ElConstant.ROLE_PREFIX + "dept_mgr", authorities.get(0).getAuthority());
        assertEquals("menu:list", authorities.get(1).getAuthority());
    }

    @Test
    void rejectsMountingUnderButtonAndDowngradingParentToButton() {
        Menu buttonParent = buildMenu(53L, "用户新增", "user:add", 2);
        Menu childReq = buildMenu(null, "非法子项", "user:sub", 2);
        childReq.setPid(53L);
        when(menuRepository.findByTitle("非法子项")).thenReturn(null);
        when(menuRepository.findById(53L)).thenReturn(Optional.of(buttonParent));

        assertThrows(BadRequestException.class, () -> realMenuService.create(childReq));

        Menu existingMenu = buildMenu(2L, "用户管理", "user:list", 1);
        Menu toButtonReq = buildMenu(2L, "用户管理", "user:list", 2);
        when(menuRepository.findById(2L)).thenReturn(Optional.of(existingMenu));
        when(menuRepository.countByPid(2L)).thenReturn(3);

        assertThrows(BadRequestException.class, () -> realMenuService.update(toButtonReq));
    }

    @Test
    void normalizeButtonClearsRedundantFieldsAndBuildTreePreservesOrphanMatches() {
        Menu buttonReq = buildMenu(null, " 测试按钮 ", " test:btn ", 2);
        buttonReq.setIcon("user");
        buttonReq.setPath("invalid-path");
        buttonReq.setComponent("system/user/index");
        buttonReq.setComponentName("User");
        buttonReq.setIFrame(true);
        buttonReq.setCache(true);
        buttonReq.setHidden(true);
        when(menuRepository.findByTitle("测试按钮")).thenReturn(null);

        assertDoesNotThrow(() -> realMenuService.create(buttonReq));
        assertNull(buttonReq.getIcon());
        assertNull(buttonReq.getPath());
        assertNull(buttonReq.getComponent());
        assertNull(buttonReq.getComponentName());
        assertEquals("test:btn", buttonReq.getPermission());
        assertFalse(buttonReq.getIFrame());
        assertFalse(buttonReq.getCache());
        assertFalse(buttonReq.getHidden());

        MenuDto rootDir = new MenuDto();
        rootDir.setId(1L);
        rootDir.setTitle("系统管理");
        rootDir.setType(0);

        MenuDto orphanBtn = new MenuDto();
        orphanBtn.setId(53L);
        orphanBtn.setPid(99L);
        orphanBtn.setTitle("新增用户");
        orphanBtn.setPermission("user:add");
        orphanBtn.setType(2);

        List<MenuDto> tree = realMenuService.buildTree(Arrays.asList(rootDir, orphanBtn));
        assertEquals(2, tree.size());
        assertEquals(1L, tree.get(0).getId());
        assertEquals(53L, tree.get(1).getId());
    }

    private User buildUser(Long id, String username, boolean isAdmin) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        Role role = new Role();
        role.setId(isAdmin ? 1L : 2L);
        role.setCode(isAdmin ? ElConstant.SUPER_ADMIN_ROLE : "user");
        user.setRoles(Collections.singleton(role));
        return user;
    }

    private Menu buildMenu(Long id, String title, String permission, int type) {
        Menu menu = new Menu();
        menu.setId(id);
        menu.setTitle(title);
        menu.setPermission(permission);
        menu.setType(type);
        menu.setIFrame(false);
        return menu;
    }
}

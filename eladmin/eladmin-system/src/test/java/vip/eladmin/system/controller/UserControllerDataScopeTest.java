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

import vip.eladmin.system.model.entity.User;
import vip.eladmin.common.api.ConfigApi;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.service.AuthorizationService;
import vip.eladmin.system.service.DataScopePermissions;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.service.VerifyService;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.model.query.UserQueryCriteria;
import vip.eladmin.system.model.req.UserRolesAssignDto;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.common.utils.PageUtil;
import vip.eladmin.common.model.ActionDataScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link UserController} 数据权限短路、部门展开、行级标记填充及独立分配角色单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserControllerDataScopeTest {

    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private UserService userService;
    @Mock
    private AuthorizationService authorizationService;
    @Mock
    private VerifyService verifyService;
    @Mock
    private ConfigApi configApi;

    private UserController controller;

    @BeforeEach
    void setUp() {
        controller = new UserController(passwordEncoder, userService, authorizationService, verifyService, configApi);
    }

    @Test
    void queryUserShortCircuitsWhenDataScopeDenied() {
        User operator = new User();
        operator.setId(2L);
        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST))
                .thenReturn(ActionDataScope.denied(DataScopePermissions.USER_LIST, 2L));

        ResponseEntity<PageResult<UserDto>> response = controller.queryUser(new UserQueryCriteria(), PageRequest.of(0, 10));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(0L, response.getBody().getTotalElements());
        verifyNoInteractions(userService);
    }

    @Test
    void queryUserExpandsDeptAndPopulatesActionFlags() {
        User operator = new User();
        operator.setId(2L);
        UserQueryCriteria criteria = new UserQueryCriteria();
        criteria.setDeptId(7L);
        Pageable pageable = PageRequest.of(0, 10);

        UserDto row = new UserDto();
        row.setId(3L);
        PageResult<UserDto> pageResult = PageUtil.toPage(Collections.singletonList(row), 1L);

        when(authorizationService.getCurrentOperator()).thenReturn(operator);
        when(authorizationService.expandDeptAndChildren(7L)).thenReturn(new LinkedHashSet<>(Arrays.asList(7L, 8L)));
        when(authorizationService.resolveScope(operator, DataScopePermissions.USER_LIST))
                .thenReturn(ActionDataScope.of(DataScopePermissions.USER_LIST, 2L, Collections.singleton(7L), false));
        when(userService.queryAll(eq(criteria), eq(pageable))).thenReturn(pageResult);

        ResponseEntity<PageResult<UserDto>> response = controller.queryUser(criteria, pageable);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(new LinkedHashSet<>(Arrays.asList(7L, 8L)), criteria.getDeptIds());
        verify(authorizationService).populateUserActionFlags(operator, pageResult.getContent());
    }

    @Test
    void assignUserRolesDelegatesToService() {
        UserRolesAssignDto body = new UserRolesAssignDto();
        body.setRoleIds(new LinkedHashSet<>(Collections.singletonList(2L)));

        ResponseEntity<Object> response = controller.assignUserRoles(5L, body);

        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        verify(userService).assignRoles(5L, body.getRoleIds());
    }

    @Test
    void createUserRejectsNonNullId() {
        User payload = new User();
        payload.setId(1L);
        payload.setUsername("pwned_admin");

        BadRequestException ex = assertThrows(BadRequestException.class, () -> controller.createUser(payload));
        assertTrue(ex.getMessage().contains("不能包含 ID"));
        verifyNoInteractions(userService, configApi, passwordEncoder);
    }
}

package vip.eladmin.system.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.UserService;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link UserDetailsServiceImpl} 规范用户名一致性校验与别名拒绝单元测试
 */
@ExtendWith(MockitoExtension.class)
class UserDetailsServiceImplTest {

    @Mock
    private UserService userService;
    @Mock
    private RoleService roleService;
    @Mock
    private UserCacheManager userCacheManager;

    private UserDetailsServiceImpl userDetailsService;

    @BeforeEach
    void setUp() {
        userDetailsService = new UserDetailsServiceImpl(userService, roleService, userCacheManager);
    }

    @Test
    void loadUserForLoginRejectsAccentAliasAndDoesNotWriteCache() {
        UserDto canonicalUser = buildUser(1L, "admin", true);
        when(userCacheManager.getUserCache("\u00e1dm\u00edn")).thenReturn(null);
        when(userService.getLoginData("\u00e1dm\u00edn")).thenReturn(canonicalUser);

        assertNull(userDetailsService.loadUserForLogin("\u00e1dm\u00edn"));
        verifyNoInteractions(roleService);
        verify(userCacheManager, never()).addUserCache(any(), any());
    }

    @Test
    void loadUserForLoginAcceptsCaseVariantAndCachesByCanonicalUsername() {
        UserDto canonicalUser = buildUser(1L, "admin", true);
        List<AuthorityDto> authorities = Collections.singletonList(new AuthorityDto("ROLE_super_admin"));
        when(userCacheManager.getUserCache("Admin")).thenReturn(null);
        when(userService.getLoginData("Admin")).thenReturn(canonicalUser);
        when(userCacheManager.authorizationRevision(1L)).thenReturn(4L);
        when(roleService.buildPermissions(canonicalUser)).thenReturn(authorities);

        JwtUserDto result = userDetailsService.loadUserForLogin("Admin");

        assertNotNull(result);
        assertEquals("admin", result.getUsername());
        assertEquals(4L, result.getAuthorizationRevision());
        verify(userCacheManager).addUserCache(eq("admin"), eq(result));
    }

    @Test
    void loadUserByUsernameRejectsAccentAlias() {
        UserDto canonicalUser = buildUser(1L, "admin", true);
        when(userCacheManager.getUserCache("\u00e1dm\u00edn")).thenReturn(null);
        when(userService.getLoginData("\u00e1dm\u00edn")).thenReturn(canonicalUser);

        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> userDetailsService.loadUserByUsername("\u00e1dm\u00edn"));
        assertEquals("用户不存在", ex.getMessage());
        verifyNoInteractions(roleService);
        verify(userCacheManager, never()).addUserCache(any(), any());
    }

    private UserDto buildUser(Long id, String username, boolean enabled) {
        UserDto user = new UserDto();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(enabled);
        user.setPassword("$2a$10$hash");
        return user;
    }
}

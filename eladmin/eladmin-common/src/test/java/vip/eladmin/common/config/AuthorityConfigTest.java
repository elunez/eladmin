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
package vip.eladmin.common.config;

import org.junit.jupiter.api.Test;
import vip.eladmin.common.constant.ElConstant;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AuthorityConfig} 权限标识与角色编码鉴权单元测试（含超级管理员默认放行与命名空间隔离）
 */
class AuthorityConfigTest {

    private AuthorityConfig configWith(String... authorities) {
        final Set<String> authSet = new LinkedHashSet<>(Arrays.asList(authorities));
        return new AuthorityConfig() {
            @Override
            Set<String> getCurrentAuthorities() {
                return authSet;
            }
        };
    }

    @Test
    void superAdminPassesAllPermissionAndRoleChecks() {
        AuthorityConfig config = configWith(ElConstant.SUPER_ADMIN_AUTHORITY);
        assertTrue(config.isSuperAdmin());
        assertTrue(config.check());
        assertTrue(config.check("user:list", "menu:edit"));
        assertTrue(config.hasRole("finance"));
        assertTrue(config.hasAnyRole("ops", "auditor"));
    }

    @Test
    void emptyCheckAllowsSuperAdminOnly() {
        AuthorityConfig normal = configWith(ElConstant.ROLE_PREFIX + "user", "user:list");
        assertFalse(normal.isSuperAdmin());
        assertFalse(normal.check());
    }

    @Test
    void isolatesRolePrefixFromMenuPermissions() {
        AuthorityConfig config = configWith(ElConstant.ROLE_PREFIX + "finance", "user:list");

        assertTrue(config.check("user:list"));
        assertFalse(config.check("finance"));
        assertFalse(config.check(ElConstant.ROLE_PREFIX + "finance"));

        assertTrue(config.hasRole("finance"));
        assertTrue(config.hasAnyRole("auditor", "finance"));
        assertFalse(config.hasRole("user:list"));
        assertFalse(config.hasAnyRole("admin", "super_admin"));

        AuthorityConfig empty = configWith();
        assertFalse(empty.check((String[]) null));
        assertFalse(empty.hasAnyRole((String[]) null));
        assertEquals(Collections.emptySet(), new LinkedHashSet<String>());
    }
}

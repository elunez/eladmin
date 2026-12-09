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

import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.utils.SecurityUtils;
import vip.eladmin.common.utils.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Spring Security 权限与角色判定表达式 Bean（{@code @el}）
 *
 * @author Zheng Jie
 */
@Service(value = "el")
public class AuthorityConfig {

    /**
     * 判断当前用户是否拥有指定菜单/按钮权限（超级管理员默认放行；未传参数时仅放行超级管理员）
     *
     * @param permissions 菜单权限标识列表
     * @return 是否允许访问
     */
    public Boolean check(String... permissions) {
        Set<String> authorities = getCurrentAuthorities();
        if (authorities.contains(ElConstant.SUPER_ADMIN_AUTHORITY)) {
            return true;
        }
        if (permissions == null || permissions.length == 0) {
            return false;
        }
        for (String permission : permissions) {
            if (StringUtils.isNotBlank(permission)) {
                String trimmed = permission.trim();
                if (!trimmed.startsWith(ElConstant.ROLE_PREFIX) && authorities.contains(trimmed)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * 判断当前用户是否拥有超级管理员角色（{@code super_admin}）
     *
     * @return 为超级管理员返回 true
     */
    public Boolean isSuperAdmin() {
        return getCurrentAuthorities().contains(ElConstant.SUPER_ADMIN_AUTHORITY);
    }

    /**
     * 判断当前用户是否拥有指定角色编码（超级管理员默认放行）
     *
     * @param role 角色编码（如 {@code finance_auditor} 或 {@code super_admin}）
     * @return 是否拥有该角色
     */
    public Boolean hasRole(String role) {
        return hasAnyRole(role);
    }

    /**
     * 判断当前用户是否拥有任意一个指定角色编码（超级管理员默认放行）
     *
     * @param roles 角色编码列表
     * @return 是否拥有其中任意角色
     */
    public Boolean hasAnyRole(String... roles) {
        Set<String> authorities = getCurrentAuthorities();
        if (authorities.contains(ElConstant.SUPER_ADMIN_AUTHORITY)) {
            return true;
        }
        if (roles == null || roles.length == 0) {
            return false;
        }
        for (String role : roles) {
            if (StringUtils.isNotBlank(role)) {
                String trimmed = role.trim();
                String normalized = trimmed.startsWith(ElConstant.ROLE_PREFIX)
                        ? trimmed
                        : ElConstant.ROLE_PREFIX + trimmed;
                if (authorities.contains(normalized)) {
                    return true;
                }
            }
        }
        return false;
    }

    Set<String> getCurrentAuthorities() {
        Collection<? extends GrantedAuthority> authorities = SecurityUtils.getCurrentUser().getAuthorities();
        if (authorities == null || authorities.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> result = new HashSet<>(authorities.size());
        for (GrantedAuthority authority : authorities) {
            if (authority != null && StringUtils.isNotBlank(authority.getAuthority())) {
                result.add(authority.getAuthority());
            }
        }
        return result;
    }
}

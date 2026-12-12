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
package vip.eladmin.system.model.resp;

import com.alibaba.fastjson2.annotation.JSONField;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.userdetails.UserDetails;
import vip.eladmin.common.constant.ElConstant;
import vip.eladmin.common.utils.StringUtils;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * @author Zheng Jie
 * @date 2018-11-23
 */
@Getter
public class JwtUserDto implements UserDetails {

    @ApiModelProperty(value = "用户")
    private final UserDto user;

    @ApiModelProperty(value = "角色权限")
    private final List<AuthorityDto> authorities;

    /** 生成当前权限快照时的版本，用于判断登录缓存是否过期。 */
    @Setter
    private long authorizationRevision;

    public JwtUserDto(UserDto user, List<AuthorityDto> authorities) {
        this.user = user;
        this.authorities = authorities;
    }

    /**
     * 获取当前用户的角色编码集合（从带 {@code ROLE_} 前缀的 Authority 中提取）
     *
     * @return 角色编码集合（不含 {@code ROLE_} 前缀）
     */
    @JSONField(serialize = false)
    public Set<String> getRoles() {
        if (authorities == null || authorities.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        for (AuthorityDto dto : authorities) {
            if (dto == null || StringUtils.isBlank(dto.getAuthority())) {
                continue;
            }
            String auth = dto.getAuthority();
            if (auth.startsWith(ElConstant.ROLE_PREFIX)) {
                String code = auth.substring(ElConstant.ROLE_PREFIX.length());
                if (StringUtils.isNotBlank(code)) {
                    result.add(code);
                }
            }
        }
        return result;
    }

    /**
     * 获取当前用户的菜单/按钮权限标识集合（不含角色 Authority）
     *
     * @return 菜单权限码集合
     */
    @JSONField(serialize = false)
    public Set<String> getPermissions() {
        if (authorities == null || authorities.isEmpty()) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        for (AuthorityDto dto : authorities) {
            if (dto == null || StringUtils.isBlank(dto.getAuthority())) {
                continue;
            }
            String auth = dto.getAuthority();
            if (!auth.startsWith(ElConstant.ROLE_PREFIX)) {
                result.add(auth);
            }
        }
        return result;
    }

    /**
     * 判断当前用户是否持有内置超级管理员角色（{@code super_admin}）
     *
     * @return 为超级管理员返回 true
     */
    @JSONField(serialize = false)
    public boolean isSuperAdmin() {
        return getRoles().contains(ElConstant.SUPER_ADMIN_ROLE);
    }

    @Override
    @JSONField(serialize = false)
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    @JSONField(serialize = false)
    public String getUsername() {
        return user.getUsername();
    }

    @JSONField(serialize = false)
    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @JSONField(serialize = false)
    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @JSONField(serialize = false)
    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    @JSONField(serialize = false)
    public boolean isEnabled() {
        return user.getEnabled();
    }
}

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
package vip.eladmin.system.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.model.resp.UserDto;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import java.util.List;

/**
 * @author Zheng Jie
 * @date 2018-11-22
 */
@Slf4j
@RequiredArgsConstructor
@Service("userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {
    private final UserService userService;
    private final RoleService roleService;
    private final UserCacheManager userCacheManager;

    @Override
    public JwtUserDto loadUserByUsername(String username) {
        if (UserCacheManager.normalizeUsernameKey(username) == null) {
            throw new BadRequestException("用户不存在");
        }
        JwtUserDto jwtUserDto = userCacheManager.getUserCache(username);
        if (jwtUserDto == null) {
            UserDto user = userService.getLoginData(username);
            if (user == null || !matchesCanonicalUsername(username, user.getUsername())) {
                throw new BadRequestException("用户不存在");
            } else {
                if (!Boolean.TRUE.equals(user.getEnabled())) {
                    throw new BadRequestException("账号未激活！");
                }
                long revision = userCacheManager.authorizationRevision(user.getId());
                // 获取用户的权限
                List<AuthorityDto> authorities = roleService.buildPermissions(user);
                // 初始化JwtUserDto
                jwtUserDto = new JwtUserDto(user, authorities);
                jwtUserDto.setAuthorizationRevision(revision);
                // 添加缓存数据（按规范用户名建键）
                userCacheManager.addUserCache(user.getUsername(), jwtUserDto);
            }
        }
        return jwtUserDto;
    }

    /**
     * 校验请求用户名与数据库规范用户名在统一归一化规则下完全一致，
     * 拒绝仅凭数据库重音/全角不敏感排序规则匹配到的别名（如 ádmín -> admin）。
     */
    private boolean matchesCanonicalUsername(String requestedUsername, String canonicalUsername) {
        String normalizedRequest = UserCacheManager.normalizeUsernameKey(requestedUsername);
        String normalizedCanonical = UserCacheManager.normalizeUsernameKey(canonicalUsername);
        return normalizedRequest != null && normalizedRequest.equals(normalizedCanonical);
    }
}

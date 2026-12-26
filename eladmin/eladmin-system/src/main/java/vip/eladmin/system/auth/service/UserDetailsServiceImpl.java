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
import vip.eladmin.common.exception.BadRequestException;
import vip.eladmin.system.model.resp.AuthorityDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.service.RoleService;
import vip.eladmin.system.service.UserService;
import vip.eladmin.system.model.resp.UserDto;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.function.Supplier;

/**
 * @author Zheng Jie
 * @date 2018-11-22
 */
@RequiredArgsConstructor
@Service("userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {
    private final UserService userService;
    private final RoleService roleService;
    private final UserCacheManager userCacheManager;
    private final LoginSecurityService loginSecurityService;

    @Override
    public JwtUserDto loadUserByUsername(String username) {
        if (UserCacheManager.normalizeUsernameKey(username) == null) {
            throw new BadRequestException("用户不存在");
        }
        String name = username.trim();
        JwtUserDto cached = userCacheManager.getUserCache(name);
        return cached != null ? requireEnabled(cached) : loadFromDatabase(name, loginSecurityService.resolveAccountId(name));
    }

    /** 登录时先检查锁定，解密成功后再复用缓存或按预检的账号 ID 加载详情。 */
    public Supplier<JwtUserDto> prepareLogin(String username) {
        if (!loginSecurityService.isLockEnabled() || UserCacheManager.normalizeUsernameKey(username) == null) {
            return () -> loadUserByUsername(username);
        }
        String name = username.trim();
        JwtUserDto cached = userCacheManager.getUserCache(name);
        Long userId = cached != null ? cached.getUser().getId() : loginSecurityService.resolveAccountId(name);
        if (userId != null) {
            loginSecurityService.checkNotLocked(userId, name);
        }
        return () -> cached != null ? requireEnabled(cached) : loadFromDatabase(name, userId);
    }

    private JwtUserDto requireEnabled(JwtUserDto cached) {
        if (!Boolean.TRUE.equals(cached.getUser().getEnabled())) {
            throw new BadRequestException("账号未激活！");
        }
        return cached;
    }

    private JwtUserDto loadFromDatabase(String name, Long userId) {
        if (userId == null) {
            throw new BadRequestException("用户不存在");
        }
        // 先确定版本，再读取密码。并发改密时旧数据只能携带旧版本。
        long revision = userCacheManager.authorizationRevision(userId);
        UserDto user = userService.getLoginData(name);
        if (user == null || !userId.equals(user.getId()) || !UserCacheManager.matchesUsername(name, user.getUsername())) {
            throw new BadRequestException("用户不存在");
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            throw new BadRequestException("账号未激活！");
        }
        List<AuthorityDto> authorities = roleService.buildPermissions(user);
        JwtUserDto principal = new JwtUserDto(user, authorities);
        principal.setAuthorizationRevision(revision);
        if (!userCacheManager.isCurrent(principal)) {
            throw new BadRequestException("账号信息已变更，请重试");
        }
        userCacheManager.addUserCache(principal);
        return principal;
    }
}

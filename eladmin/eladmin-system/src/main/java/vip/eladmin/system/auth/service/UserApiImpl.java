package vip.eladmin.system.auth.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import vip.eladmin.common.api.UserApi;
import vip.eladmin.common.exception.EntityNotFoundException;
import vip.eladmin.common.model.LoginUser;
import vip.eladmin.system.model.resp.DeptSmallDto;
import vip.eladmin.system.model.resp.JwtUserDto;
import vip.eladmin.system.model.resp.RoleSmallDto;
import vip.eladmin.system.model.resp.UserDto;
import vip.eladmin.system.service.UserService;

import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户信息跨模块 SPI 实现
 */
@Service
@RequiredArgsConstructor
public class UserApiImpl implements UserApi {

    private final UserDetailsServiceImpl userDetailsService;
    private final UserService userService;

    @Override
    public LoginUser getByUsername(String username) {
        JwtUserDto jwtUser = userDetailsService.loadUserByUsername(username);
        return toLoginUser(jwtUser.getUser(), jwtUser.getRoles());
    }

    @Override
    public LoginUser getById(Long userId) {
        if (userId == null) {
            return null;
        }
        try {
            UserDto user = userService.findById(userId);
            return toLoginUser(user, Collections.<String>emptySet());
        } catch (EntityNotFoundException e) {
            return null;
        }
    }

    private LoginUser toLoginUser(UserDto user, Set<String> permissions) {
        if (user == null) {
            return null;
        }
        DeptSmallDto dept = user.getDept();
        Long deptId = user.getDeptId() != null ? user.getDeptId() : (dept == null ? null : dept.getId());
        Set<String> roles = user.getRoles() == null
                ? Collections.<String>emptySet()
                : user.getRoles().stream().map(RoleSmallDto::getName).collect(Collectors.toSet());
        return LoginUser.builder()
                .userId(user.getId())
                .username(user.getUsername())
                .nickName(user.getNickName())
                .deptId(deptId)
                .deptName(dept == null ? null : dept.getName())
                .isAdmin(Boolean.TRUE.equals(user.getIsAdmin()) || permissions.contains("admin"))
                .roles(roles)
                .permissions(permissions)
                .build();
    }
}

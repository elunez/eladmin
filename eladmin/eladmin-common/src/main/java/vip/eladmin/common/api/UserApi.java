package vip.eladmin.common.api;

import vip.eladmin.common.model.LoginUser;

/**
 * 用户信息跨模块 SPI 接口（定义在 eladmin-common，由 eladmin-system 实现）
 */
public interface UserApi {

    /**
     * 按用户名查询登录用户上下文（含角色与权限集合）
     *
     * @param username 用户名
     * @return 登录用户上下文
     */
    LoginUser getByUsername(String username);

    /**
     * 按用户 ID 查询基础用户上下文
     *
     * @param userId 用户 ID
     * @return 用户信息，不存在时返回 null
     */
    LoginUser getById(Long userId);
}

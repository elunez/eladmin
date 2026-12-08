package vip.eladmin.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Collections;
import java.util.Set;

/**
 * 当前登录用户上下文（供各业务模块通过 {@link vip.eladmin.common.utils.SecurityUtils} 统一获取）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 登录用户名
     */
    private String username;

    /**
     * 用户昵称
     */
    private String nickName;

    /**
     * 所属部门 ID
     */
    private Long deptId;

    /**
     * 所属部门名称
     */
    private String deptName;

    /**
     * 是否为超级管理员
     */
    private Boolean isAdmin;

    /**
     * 角色权限码集合
     */
    private Set<String> roles;

    /**
     * 菜单/按钮权限码集合
     */
    private Set<String> permissions;

    public Set<String> getRoles() {
        return roles == null ? Collections.<String>emptySet() : roles;
    }

    public Set<String> getPermissions() {
        return permissions == null ? Collections.<String>emptySet() : permissions;
    }
}

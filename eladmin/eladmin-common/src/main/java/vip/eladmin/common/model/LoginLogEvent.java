package vip.eladmin.common.model;

import lombok.Builder;
import lombok.Getter;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 登录日志领域事件（由登录认证入口发布，由系统模块异步监听持久化到独立登录日志表）
 */
@Getter
@Builder
public class LoginLogEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 登录用户名
     */
    private String username;

    /**
     * 登录状态（true 成功，false 失败）
     */
    private Boolean status;

    /**
     * 提示消息
     */
    private String msg;

    /**
     * 客户端请求 IP
     */
    private String requestIp;

    /**
     * 客户端浏览器
     */
    private String browser;

    /**
     * 客户端操作系统
     */
    private String os;

    /**
     * 登录时间
     */
    private Timestamp createTime;
}

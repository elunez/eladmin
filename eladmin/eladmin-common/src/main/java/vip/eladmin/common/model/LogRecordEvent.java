package vip.eladmin.common.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 操作日志领域事件（由 {@link vip.eladmin.common.aspect.LogAspect} 发布，由系统模块异步监听落库）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogRecordEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 日志类型（INFO / ERROR）
     */
    private String logType;

    /**
     * 方法执行耗时（毫秒）
     */
    private Long time;

    /**
     * 目标方法全限定名
     */
    private String method;

    /**
     * 脱敏后的请求参数 JSON
     */
    private String params;

    /**
     * 操作描述
     */
    private String description;

    /**
     * 操作用户名
     */
    private String username;

    /**
     * 请求来源 IP
     */
    private String requestIp;

    /**
     * 请求浏览器信息
     */
    private String browser;

    /**
     * 异常堆栈详情（仅 ERROR 日志有值）
     */
    private String exceptionDetail;
}

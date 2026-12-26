package vip.eladmin.system.model.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import jakarta.persistence.*;
import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 系统登录日志实体
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sys_login_log")
public class SysLoginLog implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "login_log_id")
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "ID")
    private Long id;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "登录状态（true 成功，false 失败）")
    private Boolean status;

    @Schema(description = "提示消息")
    private String msg;

    @Schema(description = "登录 IP")
    private String requestIp;

    @Schema(description = "登录地点")
    private String address;

    @Schema(description = "浏览器")
    private String browser;

    @Schema(description = "操作系统")
    private String os;

    @Schema(description = "登录时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;

    @Transient
    @Schema(description = "该账号当前是否处于临时锁定状态")
    private Boolean locked;
}

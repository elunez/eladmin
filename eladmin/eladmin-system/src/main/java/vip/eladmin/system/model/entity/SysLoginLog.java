package vip.eladmin.system.model.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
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
    @ApiModelProperty(value = "ID")
    private Long id;

    @ApiModelProperty(value = "用户名")
    private String username;

    @ApiModelProperty(value = "登录状态（true 成功，false 失败）")
    private Boolean status;

    @ApiModelProperty(value = "提示消息")
    private String msg;

    @ApiModelProperty(value = "登录 IP")
    private String requestIp;

    @ApiModelProperty(value = "登录地点")
    private String address;

    @ApiModelProperty(value = "浏览器")
    private String browser;

    @ApiModelProperty(value = "操作系统")
    private String os;

    @ApiModelProperty(value = "登录时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;

    @Transient
    @ApiModelProperty(value = "该账号当前是否处于临时锁定状态")
    private Boolean locked;
}

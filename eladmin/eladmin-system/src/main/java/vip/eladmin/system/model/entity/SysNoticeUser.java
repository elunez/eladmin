package vip.eladmin.system.model.entity;

import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.*;
import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 用户通知阅读记录实体
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sys_notice_user")
public class SysNoticeUser implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "notice_id", nullable = false)
    @ApiModelProperty(value = "通知 ID")
    private Long noticeId;

    @Column(name = "user_id", nullable = false)
    @ApiModelProperty(value = "用户 ID")
    private Long userId;

    @Column(name = "publish_version", nullable = false)
    private int publishVersion;

    @Column(name = "is_read", nullable = false)
    @ApiModelProperty(value = "是否已读")
    private Boolean isRead;

    @Column(name = "read_time")
    @ApiModelProperty(value = "阅读时间")
    private Timestamp readTime;
}

package vip.eladmin.system.model.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vip.eladmin.common.base.BaseEntity;
import vip.eladmin.system.model.resp.NoticeUserOptionVo;

import javax.persistence.*;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.List;

/**
 * 系统通知公告实体
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "sys_notice")
public class SysNotice extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "notice_id")
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @ApiModelProperty(value = "通知 ID")
    private Long id;

    @Column(nullable = false, length = 150)
    @ApiModelProperty(value = "标题")
    private String title;

    @Column(nullable = false, length = 20)
    @ApiModelProperty(value = "类型：NOTICE 通知 / ANNOUNCEMENT 公告")
    private String type;

    @Column(nullable = false, length = 20)
    @ApiModelProperty(value = "级别：NORMAL 普通 / IMPORTANT 重要 / URGENT 紧急")
    private String level;

    @Column(nullable = false, columnDefinition = "text")
    @ApiModelProperty(value = "内容")
    private String content;

    @Column(name = "target_type", nullable = false, length = 20)
    @ApiModelProperty(value = "推送范围：ALL 全部用户 / USER 指定用户")
    private String targetType;

    @Column(name = "target_user_ids", length = 2000)
    @ApiModelProperty(value = "指定接收用户 ID 列表（逗号分隔）")
    private String targetUserIds;

    @Column(nullable = false, length = 20)
    @ApiModelProperty(value = "状态：DRAFT 草稿 / PUBLISHED 已发布 / REVOKED 已撤回")
    private String status;

    @Column(name = "publish_version", nullable = false)
    @ApiModelProperty(value = "发布轮次（0 为初始数据）")
    private int publishVersion;

    @Column(name = "publish_time")
    @ApiModelProperty(value = "发布时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp publishTime;

    @Column(name = "revoke_time")
    @ApiModelProperty(value = "撤回时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp revokeTime;

    @Transient
    @ApiModelProperty(value = "已读人数")
    private Integer readCount;

    @Transient
    @ApiModelProperty(value = "指定接收人数（全员公告为 null）")
    private Integer targetCount;

    @Transient
    @ApiModelProperty(value = "指定接收用户 ID 集合")
    private List<Long> targetUserIdList;

    @Transient
    @ApiModelProperty(value = "指定接收用户摘要列表")
    private List<NoticeUserOptionVo> targetUsers;
}

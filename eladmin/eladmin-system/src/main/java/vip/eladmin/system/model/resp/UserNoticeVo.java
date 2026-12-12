package vip.eladmin.system.model.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 个人站内信视图对象
 */
@Data
public class UserNoticeVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "通知 ID")
    private Long id;

    @JsonIgnore
    private int publishVersion;

    @ApiModelProperty(value = "标题")
    private String title;

    @ApiModelProperty(value = "类型：NOTICE / ANNOUNCEMENT")
    private String type;

    @ApiModelProperty(value = "级别：NORMAL / IMPORTANT / URGENT")
    private String level;

    @ApiModelProperty(value = "正文内容")
    private String content;

    @ApiModelProperty(value = "推送范围：ALL / USER")
    private String targetType;

    @ApiModelProperty(value = "发布时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp publishTime;

    @ApiModelProperty(value = "发布人")
    private String createBy;

    @ApiModelProperty(value = "当前用户是否已读")
    private Boolean read;

    @ApiModelProperty(value = "阅读时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp readTime;
}

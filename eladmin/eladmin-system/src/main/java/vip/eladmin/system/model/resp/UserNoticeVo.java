package vip.eladmin.system.model.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.sql.Timestamp;

/**
 * 个人站内信视图对象
 */
@Data
public class UserNoticeVo implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "通知 ID")
    private Long id;

    @JsonIgnore
    private int publishVersion;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "类型：NOTICE / ANNOUNCEMENT")
    private String type;

    @Schema(description = "级别：NORMAL / IMPORTANT / URGENT")
    private String level;

    @Schema(description = "正文内容")
    private String content;

    @Schema(description = "推送范围：ALL / USER")
    private String targetType;

    @Schema(description = "发布时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp publishTime;

    @Schema(description = "发布人")
    private String createBy;

    @Schema(description = "当前用户是否已读")
    private Boolean read;

    @Schema(description = "阅读时间")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd HH:mm:ss")
    private Timestamp readTime;
}

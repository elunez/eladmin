package vip.eladmin.system.model.req;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.Serializable;
import java.util.List;

/**
 * 新增/编辑通知公告请求载荷
 */
@Data
public class NoticeSaveReq implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "通知 ID（修改时必填）")
    private Long id;

    @NotBlank(message = "通知标题不能为空")
    @Size(max = 150, message = "通知标题不能超过 150 个字符")
    @Schema(description = "通知标题", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @NotBlank(message = "通知类型不能为空")
    @Schema(description = "类型：NOTICE / ANNOUNCEMENT", requiredMode = Schema.RequiredMode.REQUIRED)
    private String type;

    @NotBlank(message = "通知级别不能为空")
    @Schema(description = "级别：NORMAL / IMPORTANT / URGENT", requiredMode = Schema.RequiredMode.REQUIRED)
    private String level;

    @NotBlank(message = "通知内容不能为空")
    @Size(max = 50000, message = "通知内容不能超过 50000 个字符")
    @Schema(description = "通知内容", requiredMode = Schema.RequiredMode.REQUIRED)
    private String content;

    @NotBlank(message = "推送范围不能为空")
    @Schema(description = "推送范围：ALL / USER", requiredMode = Schema.RequiredMode.REQUIRED)
    private String targetType;

    @Schema(description = "指定接收用户 ID 列表")
    private List<Long> targetUserIds;
}

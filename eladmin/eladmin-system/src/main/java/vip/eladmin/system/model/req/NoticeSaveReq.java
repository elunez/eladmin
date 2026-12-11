package vip.eladmin.system.model.req;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.io.Serializable;
import java.util.List;

/**
 * 新增/编辑通知公告请求载荷
 */
@Data
public class NoticeSaveReq implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "通知 ID（修改时必填）")
    private Long id;

    @NotBlank(message = "通知标题不能为空")
    @Size(max = 150, message = "通知标题不能超过 150 个字符")
    @ApiModelProperty(value = "通知标题", required = true)
    private String title;

    @NotBlank(message = "通知类型不能为空")
    @ApiModelProperty(value = "类型：NOTICE / ANNOUNCEMENT", required = true)
    private String type;

    @NotBlank(message = "通知级别不能为空")
    @ApiModelProperty(value = "级别：NORMAL / IMPORTANT / URGENT", required = true)
    private String level;

    @NotBlank(message = "通知内容不能为空")
    @Size(max = 50000, message = "通知内容不能超过 50000 个字符")
    @ApiModelProperty(value = "通知内容", required = true)
    private String content;

    @NotBlank(message = "推送范围不能为空")
    @ApiModelProperty(value = "推送范围：ALL / USER", required = true)
    private String targetType;

    @ApiModelProperty(value = "指定接收用户 ID 列表")
    private List<Long> targetUserIds;
}

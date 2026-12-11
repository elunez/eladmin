package vip.eladmin.system.model.query;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

/**
 * 个人站内信查询条件
 */
@Data
public class UserNoticeQueryCriteria {

    @ApiModelProperty(value = "类型：NOTICE / ANNOUNCEMENT")
    private String type;

    @ApiModelProperty(value = "已读状态：true 已读 / false 未读")
    private Boolean read;
}

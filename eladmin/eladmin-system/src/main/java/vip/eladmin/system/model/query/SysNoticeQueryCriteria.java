package vip.eladmin.system.model.query;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import vip.eladmin.common.annotation.Query;

import java.sql.Timestamp;
import java.util.List;

/**
 * 通知公告管理查询条件
 */
@Data
public class SysNoticeQueryCriteria {

    @ApiModelProperty(value = "模糊查询（标题/内容）")
    @Query(blurry = "title,content")
    private String blurry;

    @Query
    @ApiModelProperty(value = "类型：NOTICE / ANNOUNCEMENT")
    private String type;

    @Query
    @ApiModelProperty(value = "级别：NORMAL / IMPORTANT / URGENT")
    private String level;

    @Query
    @ApiModelProperty(value = "状态：DRAFT / PUBLISHED / REVOKED")
    private String status;

    @ApiModelProperty(value = "创建时间范围")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

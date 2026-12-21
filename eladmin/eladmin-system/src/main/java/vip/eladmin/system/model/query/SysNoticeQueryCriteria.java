package vip.eladmin.system.model.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import vip.eladmin.common.annotation.Query;

import java.sql.Timestamp;
import java.util.List;

/**
 * 通知公告管理查询条件
 */
@Data
public class SysNoticeQueryCriteria {

    @Schema(description = "模糊查询（标题/内容）")
    @Query(blurry = "title,content")
    private String blurry;

    @Query
    @Schema(description = "类型：NOTICE / ANNOUNCEMENT")
    private String type;

    @Query
    @Schema(description = "级别：NORMAL / IMPORTANT / URGENT")
    private String level;

    @Query
    @Schema(description = "状态：DRAFT / PUBLISHED / REVOKED")
    private String status;

    @Schema(description = "创建时间范围")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

package vip.eladmin.system.model.query;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import vip.eladmin.common.annotation.Query;

import java.sql.Timestamp;
import java.util.List;

/**
 * 系统登录日志查询条件
 */
@Data
public class SysLoginLogQueryCriteria {

    @ApiModelProperty(value = "模糊查询（用户名/IP/地点/浏览器/系统/消息）")
    @Query(blurry = "username,requestIp,address,browser,os,msg")
    private String blurry;

    @Query
    @ApiModelProperty(value = "用户名精确过滤")
    private String username;

    @Query
    @ApiModelProperty(value = "登录状态")
    private Boolean status;

    @ApiModelProperty(value = "登录时间范围")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

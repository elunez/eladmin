package vip.eladmin.system.model.resp;

import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;

import java.sql.Timestamp;

/**
 * 系统登录日志导出视图对象
 */
@Data
@ExcelIgnoreUnannotated
public class SysLoginLogExportVo {

    @ExcelProperty("用户名")
    private String username;

    @ExcelProperty("登录状态")
    private String status;

    @ExcelProperty("登录IP")
    private String requestIp;

    @ExcelProperty("登录地点")
    private String address;

    @ExcelProperty("浏览器")
    private String browser;

    @ExcelProperty("操作系统")
    private String os;

    @ExcelProperty("提示消息")
    private String msg;

    @ExcelProperty("登录时间")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;
}

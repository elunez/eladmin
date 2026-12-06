/*
 *  Copyright 2019-2025 Zheng Jie
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *  See the License for the specific language governing permissions and
 *  limitations under the License.
 */
package vip.eladmin.modules.system.domain.vo;

import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;

import java.sql.Timestamp;
import java.util.Date;

/**
 * 用户导出视图对象
 *
 * @author Zheng Jie
 */
@Data
@ExcelIgnoreUnannotated
public class UserExportVo {

    @ExcelProperty("用户名")
    private String username;

    @ExcelProperty("角色")
    private String roles;

    @ExcelProperty("部门")
    private String dept;

    @ExcelProperty("岗位")
    private String jobs;

    @ExcelProperty("邮箱")
    private String email;

    @ExcelProperty("状态")
    private String enabled;

    @ExcelProperty("手机号码")
    private String phone;

    @ExcelProperty("修改密码的时间")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Date pwdResetTime;

    @ExcelProperty("创建日期")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;
}

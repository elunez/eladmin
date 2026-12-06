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
package vip.eladmin.modules.quartz.domain.vo;

import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;

import java.sql.Timestamp;

/**
 * 定时任务日志导出视图对象
 *
 * @author Zheng Jie
 */
@Data
@ExcelIgnoreUnannotated
public class QuartzLogExportVo {

    @ExcelProperty("任务名称")
    private String jobName;

    @ExcelProperty("Bean名称")
    private String beanName;

    @ExcelProperty("执行方法")
    private String methodName;

    @ExcelProperty("参数")
    private String params;

    @ExcelProperty("表达式")
    private String cronExpression;

    @ExcelProperty("异常详情")
    private String exceptionDetail;

    @ExcelProperty("耗时/毫秒")
    private Long time;

    @ExcelProperty("状态")
    private String status;

    @ExcelProperty("创建日期")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;
}

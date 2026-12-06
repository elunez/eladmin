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

/**
 * 数据字典导出视图对象
 *
 * @author Zheng Jie
 */
@Data
@ExcelIgnoreUnannotated
public class DictExportVo {

    @ExcelProperty("字典编码")
    private String name;

    @ExcelProperty("字典名称")
    private String description;

    @ExcelProperty("字典标签")
    private String label;

    @ExcelProperty("字典值")
    private String value;

    @ExcelProperty("状态")
    private String enabled;

    @ExcelProperty("创建日期")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;
}

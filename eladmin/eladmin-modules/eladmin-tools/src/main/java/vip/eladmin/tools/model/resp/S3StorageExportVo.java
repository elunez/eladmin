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
package vip.eladmin.tools.model.resp;

import lombok.Data;
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
import org.apache.fesod.sheet.annotation.ExcelProperty;
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;
import java.sql.Timestamp;

/**
 * S3 对象存储导出视图对象
 *
 * @author Zheng Jie
 */
@Data
@ExcelIgnoreUnannotated
public class S3StorageExportVo {

    @ExcelProperty("文件名称")
    private String fileName;

    @ExcelProperty("真实存储的名称")
    private String fileRealName;

    @ExcelProperty("文件大小")
    private String fileSize;

    @ExcelProperty("文件MIME 类型")
    private String fileMimeType;

    @ExcelProperty("文件类型")
    private String fileType;

    @ExcelProperty("文件路径")
    private String filePath;

    @ExcelProperty("创建者")
    private String createBy;

    @ExcelProperty("更新者")
    private String updateBy;

    @ExcelProperty("创建日期")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp createTime;

    @ExcelProperty("更新时间")
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    private Timestamp updateTime;
}

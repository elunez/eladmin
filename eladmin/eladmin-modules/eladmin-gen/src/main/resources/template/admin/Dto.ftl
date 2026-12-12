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
package ${package}.model.resp;

import lombok.Data;
<#if hasTimestamp>
import java.sql.Timestamp;
</#if>
<#if hasBigDecimal>
import java.math.BigDecimal;
</#if>
import java.io.Serializable;
<#if !auto && pkColumnType = 'Long'>
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.annotation.JSONField;
</#if>
import io.swagger.annotations.ApiModelProperty;
<#assign hasExportColumn = false>
<#assign hasExportTimestamp = false>
<#if columns??>
    <#list columns as column>
        <#if column.columnKey != 'PRI' && column.columnShow>
            <#assign hasExportColumn = true>
            <#if column.columnType = 'Timestamp'>
                <#assign hasExportTimestamp = true>
            </#if>
        </#if>
    </#list>
</#if>
import org.apache.fesod.sheet.annotation.ExcelIgnoreUnannotated;
<#if hasExportColumn>
import org.apache.fesod.sheet.annotation.ExcelProperty;
</#if>
<#if hasExportTimestamp>
import org.apache.fesod.sheet.annotation.format.DateTimeFormat;
</#if>

/**
* @website https://eladmin.vip
* @description /
* @author ${author}
* @date ${date}
**/
@Data
@ExcelIgnoreUnannotated
public class ${className}Dto implements Serializable {
<#if columns??>
    <#list columns as column>

    <#if column.remark != ''>
    @ApiModelProperty(value = "${column.remark?j_string}")
    <#else>
    @ApiModelProperty(value = "${column.changeColumnName}")
    </#if>
    <#if column.columnKey != 'PRI' && column.columnShow>
    <#if column.remark != ''>
    @ExcelProperty("${column.remark?j_string}")
    <#else>
    @ExcelProperty("${column.changeColumnName}")
    </#if>
    <#if column.columnType = 'Timestamp'>
    @DateTimeFormat("yyyy-MM-dd HH:mm:ss")
    </#if>
    </#if>
    <#if column.columnKey = 'PRI'>
    <#if !auto && pkColumnType = 'Long'>
    /** 防止精度丢失 */
    @JSONField(serializeFeatures = JSONWriter.Feature.WriteLongAsString)
    </#if>
    </#if>
    private ${column.columnType} ${column.changeColumnName};
    </#list>
</#if>
}
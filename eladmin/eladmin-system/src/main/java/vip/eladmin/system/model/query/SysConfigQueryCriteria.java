/*
 *  Copyright 2019-2026 Zheng Jie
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
package vip.eladmin.system.model.query;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import vip.eladmin.common.annotation.Query;
import java.sql.Timestamp;
import java.util.List;

/**
 * 系统参数配置查询条件
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Data
public class SysConfigQueryCriteria {

    @ApiModelProperty(value = "模糊搜索（参数名称/键名/备注）")
    @Query(blurry = "name,configKey,remark")
    private String blurry;

    @ApiModelProperty(value = "是否系统内置")
    @Query
    private Boolean builtIn;

    @ApiModelProperty(value = "创建时间区间")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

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
package vip.eladmin.modules.system.service.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import vip.eladmin.annotation.Query;

/**
* @author Zheng Jie
* @date 2019-04-10
*/
@Data
public class DictDetailQueryCriteria {

    @ApiModelProperty(value = "字典标签")
    @Query(type = Query.Type.INNER_LIKE)
    private String label;

    @ApiModelProperty(value = "字典名称")
    @Query(propName = "name",joinName = "dict")
    private String dictName;

    @ApiModelProperty(value = "状态")
    @Query
    private Boolean enabled;
}
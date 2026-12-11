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
package vip.eladmin.system.model.resp;

import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import vip.eladmin.common.base.BaseDTO;
import java.io.Serializable;

/**
 * 系统参数配置 DTO
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Getter
@Setter
@NoArgsConstructor
public class SysConfigDto extends BaseDTO implements Serializable {

    @ApiModelProperty(value = "参数 ID")
    private Long id;

    @ApiModelProperty(value = "参数名称")
    private String name;

    @ApiModelProperty(value = "参数键名")
    private String configKey;

    @ApiModelProperty(value = "参数键值")
    private String configValue;

    @ApiModelProperty(value = "是否系统内置")
    private Boolean builtIn;

    @ApiModelProperty(value = "排序")
    private Integer configSort;

    @ApiModelProperty(value = "备注")
    private String remark;
}

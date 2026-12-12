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
package vip.eladmin.tools.model.req;

import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/**
 * 本地存储文件名称修改请求对象
 *
 * @author Zheng Jie
 */
@Getter
@Setter
public class LocalStorageUpdateReq {

    @NotNull(message = "文件ID不能为空")
    @ApiModelProperty(value = "ID", required = true)
    private Long id;

    @NotBlank(message = "文件名不能为空")
    @Size(max = 255, message = "文件名最多 255 个字符")
    @ApiModelProperty(value = "文件名称", required = true)
    private String name;
}

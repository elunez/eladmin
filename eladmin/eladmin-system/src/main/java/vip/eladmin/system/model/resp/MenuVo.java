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
package vip.eladmin.system.model.resp;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * 构建前端路由时用到
 * @author Zheng Jie
 * @date 2018-12-20
 */
@Data
public class MenuVo implements Serializable {

    @Schema(description = "菜单名称")
    private String name;

    @Schema(description = "路径")
    private String path;

    @Schema(description = "隐藏状态")
    private Boolean hidden;

    @Schema(description = "重定向")
    private String redirect;

    @Schema(description = "组件")
    private String component;

    @Schema(description = "总是显示")
    private Boolean alwaysShow;

    @Schema(description = "元数据")
    private MenuMetaVo meta;

    @Schema(description = "子路由")
    private List<MenuVo> children;
}

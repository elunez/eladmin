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

/**
 * 角色关联用户分页查询条件
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Data
public class RoleUserQueryCriteria {

    @ApiModelProperty(value = "模糊搜索（用户名/昵称/电话/邮箱）")
    private String blurry;

    @ApiModelProperty(value = "账号启用状态")
    private Boolean enabled;
}

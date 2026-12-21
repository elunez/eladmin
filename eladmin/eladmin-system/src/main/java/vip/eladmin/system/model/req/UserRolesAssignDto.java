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
package vip.eladmin.system.model.req;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 独立分配用户角色请求体
 */
@Data
public class UserRolesAssignDto implements Serializable {

    @NotNull(message = "角色ID集合不能为空，清空角色请传空数组 []")
    @Schema(description = "目标角色 ID 集合（传空集合表示清空角色）", requiredMode = Schema.RequiredMode.REQUIRED)
    private Set<Long> roleIds = new LinkedHashSet<>();
}

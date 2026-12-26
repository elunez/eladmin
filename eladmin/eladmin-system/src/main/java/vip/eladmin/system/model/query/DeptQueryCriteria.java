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
package vip.eladmin.system.model.query;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import vip.eladmin.common.annotation.Query;
import java.sql.Timestamp;
import java.util.List;

/**
 * 部门查询条件（按动态权限场景由 DeptServiceImpl 显式计算可见部门集合）
 *
 * @author Zheng Jie
 * @date 2019-03-25
 */
@Data
public class DeptQueryCriteria {

    @Schema(description = "部门ID集合（数据权限裁剪使用）", hidden = true)
    @Query(propName = "id", type = Query.Type.IN)
    private List<Long> ids;

    @Schema(description = "查询权限场景（dept:list / user:list / user:add / user:edit）")
    private String permission;

    @Schema(description = "名称")
    @Query(type = Query.Type.INNER_LIKE)
    private String name;

    @Query
    @Schema(description = "是否启用")
    private Boolean enabled;

    @Query
    @Schema(description = "上级部门")
    private Long pid;

    @Schema(description = "PID空查询", hidden = true)
    @Query(type = Query.Type.IS_NULL, propName = "pid")
    private Boolean pidIsNull;

    @Schema(description = "创建时间")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

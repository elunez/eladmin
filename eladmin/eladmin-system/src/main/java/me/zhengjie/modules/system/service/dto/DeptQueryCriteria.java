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
package me.zhengjie.modules.system.service.dto;

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import me.zhengjie.annotation.Query;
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

    @ApiModelProperty(value = "部门ID集合（数据权限裁剪使用）", hidden = true)
    @Query(propName = "id", type = Query.Type.IN)
    private List<Long> ids;

    @ApiModelProperty(value = "查询权限场景（dept:list / user:list / user:add / user:edit）")
    private String permission;

    @ApiModelProperty(value = "名称")
    @Query(type = Query.Type.INNER_LIKE)
    private String name;

    @Query
    @ApiModelProperty(value = "是否启用")
    private Boolean enabled;

    @Query
    @ApiModelProperty(value = "上级部门")
    private Long pid;

    @ApiModelProperty(value = "PID空查询", hidden = true)
    @Query(type = Query.Type.IS_NULL, propName = "pid")
    private Boolean pidIsNull;

    @ApiModelProperty(value = "创建时间")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

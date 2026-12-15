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

import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import vip.eladmin.common.annotation.DataScope;
import vip.eladmin.common.annotation.Query;
import vip.eladmin.system.service.DataScopePermissions;
import java.io.Serializable;
import java.sql.Timestamp;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户查询条件（通过 {@link DataScope} 自动按 {@code user:list} 数据权限过滤）
 *
 * @author Zheng Jie
 * @date 2018-11-23
 */
@Data
@DataScope(
        permission = DataScopePermissions.USER_LIST,
        deptJoin = "dept",
        deptField = "id",
        userField = "id",
        selfMatch = DataScope.SelfMatchType.USER_ID
)
public class UserQueryCriteria implements Serializable {

    @Query
    @ApiModelProperty(value = "ID")
    private Long id;

    @ApiModelProperty(value = "部门ID集合")
    @Query(propName = "id", type = Query.Type.IN, joinName = "dept")
    private Set<Long> deptIds = new HashSet<>();

    @ApiModelProperty(value = "模糊查询")
    @Query(blurry = "email,username,nickName,phone")
    private String blurry;

    @Query
    @ApiModelProperty(value = "是否启用")
    private Boolean enabled;

    @ApiModelProperty(value = "部门ID")
    private Long deptId;

    @ApiModelProperty(value = "创建时间")
    @Query(type = Query.Type.BETWEEN)
    private List<Timestamp> createTime;
}

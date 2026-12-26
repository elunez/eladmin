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
import lombok.Getter;
import lombok.Setter;
import vip.eladmin.common.base.BaseDTO;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 角色详情 DTO
 *
 * @author Zheng Jie
 * @date 2018-11-23
 */
@Getter
@Setter
public class RoleDto extends BaseDTO implements Serializable {

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "菜单")
    private Set<MenuDto> menus;

    @Schema(description = "菜单ID集合（用于一站式编辑回显）")
    private Set<Long> menuIds;

    @Schema(description = "已分配菜单数量（列表展示用）")
    private Integer menuCount;

    @Schema(description = "已关联用户数量（列表展示用）")
    private Integer userCount;

    @Schema(description = "自定义数据权限部门ID集合（CUSTOM 时生效）")
    private Set<Long> deptIds;

    @Schema(description = "可分配目标角色ID白名单")
    private Set<Long> assignableRoleIds;

    @Schema(description = "可分配目标角色名称摘要（列表展示用）")
    private List<String> assignableRoleNames;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "角色编码")
    private String code;

    @Schema(description = "数据范围：ALL/DEPT_AND_CHILD/DEPT/CUSTOM/SELF")
    private String dataScope;

    @Schema(description = "描述")
    private String description;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        RoleDto roleDto = (RoleDto) o;
        return Objects.equals(id, roleDto.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

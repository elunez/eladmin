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
package vip.eladmin.system.model.entity;

import io.swagger.annotations.ApiModelProperty;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import vip.eladmin.common.base.BaseEntity;
import javax.persistence.*;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import javax.validation.groups.Default;
import java.io.Serializable;
import java.util.Objects;

/**
 * 系统参数配置实体
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
@Entity
@Getter
@Setter
@DynamicUpdate
@Table(name = "sys_config")
public class SysConfig extends BaseEntity implements Serializable {

    @Id
    @Column(name = "config_id")
    @NotNull(groups = Update.class, message = "参数 ID 不能为空")
    @ApiModelProperty(value = "参数 ID", hidden = true)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "参数名称不能为空")
    @Size(max = 120, message = "参数名称长度不能超过 120 个字符")
    @ApiModelProperty(value = "参数名称")
    private String name;

    @Column(name = "config_key", length = 120, nullable = false)
    @NotBlank(message = "参数键名不能为空")
    @Pattern(regexp = "^[A-Za-z][A-Za-z0-9._-]{0,119}$", groups = {Default.class, Update.class},
            message = "参数键名须以字母开头，最多 120 位，可包含字母、数字、点、下划线和连字符")
    @ApiModelProperty(value = "参数键名", example = "sys.user.initPassword")
    private String configKey;

    @Column(name = "config_value", length = 1000, nullable = false)
    @NotNull(message = "参数键值不能为空")
    @Size(max = 1000, message = "参数键值长度不能超过 1000 个字符")
    @ApiModelProperty(value = "参数键值")
    private String configValue = "";

    @Column(name = "built_in", nullable = false)
    @NotNull(message = "是否系统内置不能为空")
    @ApiModelProperty(value = "是否系统内置")
    private Boolean builtIn = Boolean.FALSE;

    @Column(name = "config_sort", nullable = false)
    @Min(value = 0, message = "排序不能小于 0")
    @Max(value = 999, message = "排序不能大于 999")
    @ApiModelProperty(value = "排序")
    private Integer configSort = 99;

    @Size(max = 500, message = "备注长度不能超过 500 个字符")
    @ApiModelProperty(value = "备注")
    private String remark;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        SysConfig sysConfig = (SysConfig) o;
        return Objects.equals(id, sysConfig.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}

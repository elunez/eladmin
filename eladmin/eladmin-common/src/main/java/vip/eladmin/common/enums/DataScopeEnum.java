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
package vip.eladmin.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;
import vip.eladmin.common.exception.BadRequestException;

/**
 * 操作级数据权限范围枚举
 *
 * @author Zheng Jie
 */
@Getter
@AllArgsConstructor
public enum DataScopeEnum {

    /* 全部数据权限 */
    ALL("ALL", "全部", "可访问全部数据"),

    /* 本部门及以下数据权限 */
    DEPT_AND_CHILD("DEPT_AND_CHILD", "本部门及以下", "可访问本部门及所有下属部门数据"),

    /* 仅本部门数据权限 */
    DEPT("DEPT", "仅本部门", "仅可访问本人所属部门数据"),

    /* 自定义部门数据权限 */
    CUSTOM("CUSTOM", "自定义部门", "按明确勾选的部门范围访问"),

    /* 仅本人数据权限 */
    SELF("SELF", "仅本人", "仅可访问与本人直接关联的数据");

    private final String code;
    private final String label;
    private final String description;

    /**
     * 按范围编码查找枚举项
     *
     * @param code 范围编码（ALL/DEPT_AND_CHILD/DEPT/CUSTOM/SELF）
     * @return 匹配的枚举项，不存在时返回 null
     */
    public static DataScopeEnum find(String code) {
        if (code == null) {
            return null;
        }
        for (DataScopeEnum dataScopeEnum : DataScopeEnum.values()) {
            if (dataScopeEnum.getCode().equals(code)) {
                return dataScopeEnum;
            }
        }
        return null;
    }

    /**
     * 按范围编码获取枚举项，非法编码直接抛出业务异常
     *
     * @param code 范围编码
     * @return 匹配的枚举项
     */
    public static DataScopeEnum require(String code) {
        DataScopeEnum dataScopeEnum = find(code);
        if (dataScopeEnum == null) {
            throw new BadRequestException("非法的数据权限范围：" + code);
        }
        return dataScopeEnum;
    }
}

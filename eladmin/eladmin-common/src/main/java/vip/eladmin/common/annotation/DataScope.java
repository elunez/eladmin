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
package vip.eladmin.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明式 JPA 数据权限注解（标注于 QueryCriteria 查询条件类上，由 {@link vip.eladmin.common.utils.QueryHelp} 自动生效）。
 * <p>
 * 示例：
 * <pre>
 * // 1. 关联部门实体（如 User -> dept.id，且 SELF 匹配 user.id）：
 * &#64;DataScope(permission = "user:list", deptJoin = "dept", deptField = "id",
 *            userField = "id", selfMatch = DataScope.SelfMatchType.USER_ID)
 *
 * // 2. 普通业务表（直接存 deptId 与 createBy 用户名）：
 * &#64;DataScope(permission = "order:list", deptField = "deptId",
 *            userField = "createBy", selfMatch = DataScope.SelfMatchType.USERNAME)
 * </pre>
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface DataScope {

    /**
     * 本次查询对应的操作权限码（如 "user:list"、"order:list"），用于筛选具备该权限的角色并计算数据范围
     */
    String permission();

    /**
     * 实体中关联部门的属性路径（支持 "a>b" 嵌套路径）；若实体直接存部门 ID 字段则留空
     */
    String deptJoin() default "";

    /**
     * 部门 ID 属性名（使用 deptJoin 时为关联实体上的字段名如 "id"，否则为主实体上的字段名如 "deptId"）
     */
    String deptField() default "deptId";

    /**
     * SELF 仅本人范围匹配时的关联属性路径（支持 "a>b" 嵌套路径）；主实体字段直接留空
     */
    String userJoin() default "";

    /**
     * SELF 仅本人范围匹配的属性名（如 "id"、"userId"、"createBy"）；为空时不支持仅本人匹配
     */
    String userField() default "";

    /**
     * SELF 范围的匹配值类型：默认匹配当前用户 ID，若业务表按创建人用户名存值可设为 USERNAME
     */
    SelfMatchType selfMatch() default SelfMatchType.USER_ID;

    /**
     * SELF（仅本人）数据范围的匹配值类型
     */
    enum SelfMatchType {
        /**
         * 匹配当前登录用户 ID
         */
        USER_ID,
        /**
         * 匹配当前登录用户名（适配 BaseEntity.createBy）
         */
        USERNAME
    }
}

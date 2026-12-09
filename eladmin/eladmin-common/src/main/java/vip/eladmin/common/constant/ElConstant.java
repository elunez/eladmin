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
package vip.eladmin.common.constant;

/**
 * 常用静态常量
 *
 * @author Zheng Jie
 * @date 2018-12-26
 */
public class ElConstant {
    /**
     * win 系统
     */
    public static final String WIN = "win";

    /**
     * mac 系统
     */
    public static final String MAC = "mac";

    /**
     * 内置超级管理员角色编码
     */
    public static final String SUPER_ADMIN_ROLE = "super_admin";

    /**
     * Spring Security 角色权威前缀（与菜单权限码命名空间隔离）
     */
    public static final String ROLE_PREFIX = "ROLE_";

    /**
     * 内置超级管理员在 GrantedAuthority 中的完整标识
     */
    public static final String SUPER_ADMIN_AUTHORITY = ROLE_PREFIX + SUPER_ADMIN_ROLE;
}

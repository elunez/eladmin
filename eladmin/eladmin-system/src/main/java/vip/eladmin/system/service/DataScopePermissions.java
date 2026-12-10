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
package vip.eladmin.system.service;

import vip.eladmin.common.enums.DataScopeEnum;
import java.util.*;

/**
 * 系统内置受数据权限约束的操作权限码常量（任意业务模块可直接传自定义权限码，无需在此注册）
 */
public final class DataScopePermissions {

    public static final String USER_LIST = "user:list";
    public static final String USER_ADD = "user:add";
    public static final String USER_EDIT = "user:edit";
    public static final String USER_DEL = "user:del";
    public static final String USER_ASSIGN_ROLE = "user:assignRole";
    public static final String USER_RESET_PWD = "user:resetPwd";
    public static final String DEPT_LIST = "dept:list";
    public static final String DEPT_ADD = "dept:add";
    public static final String DEPT_EDIT = "dept:edit";
    public static final String DEPT_DEL = "dept:del";

    private DataScopePermissions() {
    }

    /**
     * 返回 5 种标准数据范围选项（每次构造独立对象，避免 Fastjson2 ReferenceDetection 产生 $ref）
     *
     * @return 标准数据范围选项列表
     */
    public static List<Map<String, String>> getDataScopeOptions() {
        List<Map<String, String>> result = new ArrayList<>();
        for (DataScopeEnum scope : DataScopeEnum.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", scope.getCode());
            item.put("label", scope.getLabel());
            item.put("description", scope.getDescription());
            result.add(item);
        }
        return result;
    }
}

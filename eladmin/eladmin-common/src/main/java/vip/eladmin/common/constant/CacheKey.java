/*
 * Copyright 2019-2020 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package vip.eladmin.common.constant;

/**
 * @author liaojinlong
 * @date 2020/6/11 15:49
 * @description 关于缓存的Key集合
 */
public interface CacheKey {

    /**
     * 用户
     */
    String USER_ID = "user::id:";

    /**
     * 菜单
     */
    String MENU_ID = "menu::id:";
    String MENU_USER = "menu::user:";

    /**
     * 角色授权
     */
    String ROLE_AUTH = "role::auth:";
    String ROLE_AUTH_REVISION = "role::auth-revision:";
    String ROLE_USER = "role::user:";

    /**
     * 角色信息
     */
    String ROLE_ID = "role::id:";

    /**
     * 部门
     */
    String DEPT_ID = "dept::id:";

    /**
     * 岗位
     */
    String JOB_ID = "job::id:";

    /**
     * 数据字典
     */
    String DICT_NAME = "dict::name:";

    /**
     * 系统参数配置
     */
    String CONFIG_KEY = "config::key:";

    /**
     * 登录失败次数与账号锁定
     */
    String LOGIN_FAIL_COUNT = "login::fail:count:";
    String LOGIN_LOCK = "login::lock:";
    String LOGIN_FAIL_COUNT_BY_ID = "login::id:fail:";
    String LOGIN_LOCK_BY_ID = "login::id:lock:";
    String LOGIN_SOURCE_FAIL_COUNT = "login::src:fail:";
    String LOGIN_SOURCE_LOCK = "login::src:lock:";
    String AUTH_CODE_RATE_LIMIT = "login::rate:code:";
    String AUTH_LOGIN_FAIL_RATE_LIMIT = "login::rate:login-fail:";
}

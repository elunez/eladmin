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
package vip.eladmin.common.api;

import vip.eladmin.common.model.ActionDataScope;

/**
 * 数据权限上下文提供者 SPI（定义在 eladmin-common，由 eladmin-system 实现，避免模块循环依赖）
 */
public interface DataScopeProvider {

    /**
     * 按操作权限码解析当前登录用户的数据范围上下文
     *
     * @param permission 操作权限码
     * @return 聚合后的数据范围上下文
     */
    ActionDataScope resolveCurrentScope(String permission);
}

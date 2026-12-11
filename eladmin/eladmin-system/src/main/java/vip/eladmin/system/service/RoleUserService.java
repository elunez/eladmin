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
package vip.eladmin.system.service;

import org.springframework.data.domain.Pageable;
import vip.eladmin.common.model.PageResult;
import vip.eladmin.system.model.query.RoleUserQueryCriteria;
import vip.eladmin.system.model.resp.RoleUserVo;
import java.util.Set;

/**
 * 角色用户反查与批量授权服务接口
 *
 * @author Zheng Jie
 * @date 2026-12-11
 */
public interface RoleUserService {

    /**
     * 分页查询已关联指定角色的用户列表（受数据范围约束）
     *
     * @param roleId   角色 ID
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 已关联用户分页结果
     */
    PageResult<RoleUserVo> queryAllocatedUsers(Long roleId, RoleUserQueryCriteria criteria, Pageable pageable);

    /**
     * 分页查询未关联指定角色、可供添加的用户列表（受分配角色数据范围与白名单约束）
     *
     * @param roleId   角色 ID
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 待分配用户分页结果
     */
    PageResult<RoleUserVo> queryUnallocatedUsers(Long roleId, RoleUserQueryCriteria criteria, Pageable pageable);

    /**
     * 批量将用户关联到指定角色
     *
     * @param roleId  角色 ID
     * @param userIds 目标用户 ID 集合
     */
    void assignUsers(Long roleId, Set<Long> userIds);

    /**
     * 批量取消指定角色下的用户授权
     *
     * @param roleId  角色 ID
     * @param userIds 目标用户 ID 集合
     */
    void cancelUsers(Long roleId, Set<Long> userIds);
}

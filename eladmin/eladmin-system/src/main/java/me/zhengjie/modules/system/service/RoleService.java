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
package me.zhengjie.modules.system.service;

import me.zhengjie.modules.security.service.dto.AuthorityDto;
import me.zhengjie.modules.system.domain.Role;
import me.zhengjie.modules.system.service.dto.RoleDto;
import me.zhengjie.modules.system.service.dto.RoleQueryCriteria;
import me.zhengjie.modules.system.service.dto.RoleSmallDto;
import me.zhengjie.modules.system.service.dto.UserDto;
import me.zhengjie.utils.PageResult;
import org.springframework.data.domain.Pageable;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;

/**
 * 角色业务服务接口
 *
 * @author Zheng Jie
 * @date 2018-12-03
 */
public interface RoleService {

    /**
     * 查询全部角色
     *
     * @return 全部角色列表
     */
    List<RoleDto> queryAll();

    /**
     * 根据 ID 查询角色详情
     *
     * @param id 角色 ID
     * @return 角色详情 DTO
     */
    RoleDto findById(long id);

    /**
     * 一站式创建角色（基础信息、数据权限、自定义部门、可分配角色、菜单权限）
     *
     * @param resources 待创建的角色信息
     */
    void create(Role resources);

    /**
     * 一站式更新角色（基础信息、数据权限、自定义部门、可分配角色、菜单权限）
     *
     * @param resources 待更新的角色信息
     */
    void update(Role resources);

    /**
     * 批量删除角色
     *
     * @param ids 待删除的角色 ID 集合
     */
    void delete(Set<Long> ids);

    /**
     * 根据用户 ID 查询其持有的角色摘要列表
     *
     * @param userId 用户 ID
     * @return 角色摘要列表
     */
    List<RoleSmallDto> findByUsersId(Long userId);

    /**
     * 解绑菜单与所有角色的关联关系
     *
     * @param id 菜单 ID
     */
    void untiedMenu(Long id);

    /**
     * 按条件分页查询角色
     *
     * @param criteria 查询条件
     * @param pageable 分页与排序参数
     * @return 分页结果
     */
    PageResult<RoleDto> queryAll(RoleQueryCriteria criteria, Pageable pageable);

    /**
     * 按条件查询全部角色
     *
     * @param criteria 查询条件
     * @return 角色列表
     */
    List<RoleDto> queryAll(RoleQueryCriteria criteria);

    /**
     * 导出角色数据为 Excel
     *
     * @param queryAll 待导出的角色列表
     * @param response HTTP 响应对象
     * @throws IOException 写入响应流失败时抛出
     */
    void download(List<RoleDto> queryAll, HttpServletResponse response) throws IOException;

    /**
     * 获取用户全部菜单权限标识列表
     *
     * @param user 用户信息
     * @return 权限标识列表
     */
    List<AuthorityDto> buildPermissions(UserDto user);

    /**
     * 删除前验证角色是否被用户关联
     *
     * @param ids 待删除的角色 ID 集合
     */
    void verification(Set<Long> ids);

    /**
     * 根据菜单 ID 列表查询关联角色
     *
     * @param menuIds 菜单 ID 列表
     * @return 关联角色列表
     */
    List<Role> findInMenuId(List<Long> menuIds);
}

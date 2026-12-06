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
package me.zhengjie.modules.system.repository;

import me.zhengjie.modules.system.domain.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Set;

/**
 * 角色数据访问 Repository
 *
 * @author Zheng Jie
 * @date 2018-12-03
 */
public interface RoleRepository extends JpaRepository<Role, Long>, JpaSpecificationExecutor<Role> {

    /**
     * 按名称精确查询角色
     *
     * @param name 角色名称
     * @return 角色实体
     */
    Role findByName(String name);

    /**
     * 按 ID 集合批量删除角色
     *
     * @param ids 角色 ID 集合
     */
    void deleteAllByIdIn(Set<Long> ids);

    /**
     * 查询指定用户持有的角色集合
     *
     * @param id 用户 ID
     * @return 角色集合
     */
    @Query(value = "SELECT r.* FROM sys_role r, sys_users_roles u WHERE " +
            "r.role_id = u.role_id AND u.user_id = ?1", nativeQuery = true)
    Set<Role> findByUserId(Long id);

    /**
     * 解绑指定菜单与所有角色的关联记录
     *
     * @param id 菜单 ID
     */
    @Modifying
    @Query(value = "delete from sys_roles_menus where menu_id = ?1", nativeQuery = true)
    void untiedMenu(Long id);

    /**
     * 统计指定部门集合被角色自定义数据权限引用的次数（删除部门前校验用）
     *
     * @param deptIds 部门 ID 集合
     * @return 关联记录数
     */
    @Query(value = "select count(1) from sys_role r, sys_roles_depts d where " +
            "r.role_id = d.role_id and d.dept_id in ?1", nativeQuery = true)
    int countByDepts(Set<Long> deptIds);

    /**
     * 批量查询多个角色绑定的自定义部门 ID 并集（仅 CUSTOM 范围使用，JPQL 保证返回精确 Long 类型）
     *
     * @param roleIds 角色 ID 集合
     * @return 自定义部门 ID 并集
     */
    @Query("SELECT DISTINCT d.id FROM Role r JOIN r.depts d WHERE r.id IN ?1")
    Set<Long> findDeptIdsByRoleIds(Set<Long> roleIds);

    /**
     * 批量查询角色与自定义部门的关联对（[roleId, deptId]，用于角色列表一次性回显）
     *
     * @param roleIds 角色 ID 集合
     * @return 角色 ID 与部门 ID 二元组列表
     */
    @Query("SELECT r.id, d.id FROM Role r JOIN r.depts d WHERE r.id IN ?1")
    List<Object[]> findRoleDeptPairsByRoleIds(Set<Long> roleIds);

    /**
     * 按菜单 ID 列表查询关联角色
     *
     * @param menuIds 菜单 ID 列表
     * @return 关联角色列表
     */
    @Query(value = "SELECT r.* FROM sys_role r, sys_roles_menus m WHERE " +
            "r.role_id = m.role_id AND m.menu_id in ?1", nativeQuery = true)
    List<Role> findInMenuId(List<Long> menuIds);
}

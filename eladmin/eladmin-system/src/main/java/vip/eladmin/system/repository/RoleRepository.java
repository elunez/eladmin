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
package vip.eladmin.system.repository;

import vip.eladmin.system.model.entity.Role;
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
     * 按角色编码精确查询角色
     *
     * @param code 角色编码
     * @return 角色实体
     */
    Role findByCode(String code);

    /**
     * 查询指定用户持有的角色集合（预抓取菜单权限，供鉴权使用）
     *
     * @param id 用户 ID
     * @return 角色集合
     */
    @Query("SELECT DISTINCT r FROM Role r LEFT JOIN FETCH r.menus JOIN r.users u WHERE u.id = ?1")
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
     * 批量统计多个角色绑定的菜单数量（[roleId, menuCount]，用于角色列表页轻量展示）
     *
     * @param roleIds 角色 ID 集合
     * @return 角色 ID 与菜单数量二元组列表
     */
    @Query("SELECT r.id, COUNT(m.id) FROM Role r JOIN r.menus m WHERE r.id IN ?1 GROUP BY r.id")
    List<Object[]> countMenusByRoleIds(Set<Long> roleIds);

    /**
     * 按单个角色 ID 查询绑定的菜单 ID 列表（编辑回显用）
     *
     * @param roleId 角色 ID
     * @return 菜单 ID 列表
     */
    @Query("SELECT m.id FROM Role r JOIN r.menus m WHERE r.id = ?1 ORDER BY m.id ASC")
    List<Long> findMenuIdsByRoleId(Long roleId);

    /**
     * 查询系统内全部角色的 ID 与名称映射（用于可分配角色名称摘要回填）
     *
     * @return 角色 ID 与名称二元组列表
     */
    @Query("SELECT r.id, r.name FROM Role r ORDER BY r.id ASC")
    List<Object[]> findAllIdAndName();

    /**
     * 按菜单 ID 列表查询关联角色
     *
     * @param menuIds 菜单 ID 列表
     * @return 关联角色列表
     */
    @Query(value = "SELECT r.* FROM sys_role r, sys_roles_menus m WHERE " +
            "r.role_id = m.role_id AND m.menu_id in ?1", nativeQuery = true)
    List<Role> findInMenuId(List<Long> menuIds);

    /**
     * 批量统计多个角色关联的用户数量（[roleId, userCount]，用于角色列表页展示）
     *
     * @param roleIds 角色 ID 集合
     * @return 角色 ID 与用户数量二元组列表
     */
    @Query("SELECT r.id, COUNT(DISTINCT u.id) FROM Role r JOIN r.users u WHERE r.id IN ?1 GROUP BY r.id")
    List<Object[]> countUsersByRoleIds(Set<Long> roleIds);
}

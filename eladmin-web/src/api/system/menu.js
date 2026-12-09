/**
 * 菜单权限树、动态路由构建及增删改接口模块
 */
import request from '@/utils/request'

/** 返回全部菜单树 */
export function getMenusFullTree() {
  return request({
    url: 'api/menus/tree',
    method: 'get'
  })
}

/** 按父节点懒加载菜单树 */
export function getMenusTree(pid) {
  return request({
    url: 'api/menus/lazy?pid=' + pid,
    method: 'get'
  })
}

/** 按条件查询菜单列表 */
export function getMenus(params) {
  return request({
    url: 'api/menus',
    method: 'get',
    params
  })
}

/** 根据菜单 ID 集合向上回显完整祖先树 */
export function getMenuSuperior(ids) {
  const data = Array.isArray(ids) ? ids : [ids]
  return request({
    url: 'api/menus/superior',
    method: 'post',
    data
  })
}

/** 查询指定菜单及全部子菜单 ID */
export function getChild(id) {
  return request({
    url: 'api/menus/child?id=' + id,
    method: 'get'
  })
}

/** 拉取当前用户可见的动态路由菜单树 */
export function buildMenus() {
  return request({
    url: 'api/menus/build',
    method: 'get'
  })
}

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/menus',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/menus',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/menus',
    method: 'put',
    data
  })
}

export default { add, edit, del, getMenusFullTree, getMenusTree, getMenuSuperior, getMenus, getChild }

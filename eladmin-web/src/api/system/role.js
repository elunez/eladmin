import request from '@/utils/request'

// 获取全部角色
export function getAll() {
  return request({
    url: 'api/roles/all',
    method: 'get'
  })
}

// 获取当前用户允许分配的目标角色列表
export function getAssignable() {
  return request({
    url: 'api/roles/assignable',
    method: 'get'
  })
}

// 获取可选数据范围枚举
export function getDataScopeOptions() {
  return request({
    url: 'api/roles/data-scopes',
    method: 'get'
  })
}

export function add(data) {
  return request({
    url: 'api/roles',
    method: 'post',
    data
  })
}

export function get(id) {
  return request({
    url: 'api/roles/' + id,
    method: 'get'
  })
}

export function del(ids) {
  return request({
    url: 'api/roles',
    method: 'delete',
    data: ids
  })
}

export function edit(data) {
  return request({
    url: 'api/roles',
    method: 'put',
    data
  })
}

// 分页查询已关联指定角色的用户
export function getRoleUsers(roleId, params) {
  return request({
    url: `api/roles/${roleId}/users`,
    method: 'get',
    params
  })
}

// 分页查询未关联指定角色的可选用户
export function getUnallocatedUsers(roleId, params) {
  return request({
    url: `api/roles/${roleId}/unallocated-users`,
    method: 'get',
    params
  })
}

// 批量为角色关联用户
export function assignRoleUsers(roleId, userIds) {
  return request({
    url: `api/roles/${roleId}/users`,
    method: 'post',
    data: userIds
  })
}

// 批量取消角色下用户的授权
export function cancelRoleUsers(roleId, userIds) {
  return request({
    url: `api/roles/${roleId}/users`,
    method: 'delete',
    data: userIds
  })
}

export default {
  add,
  edit,
  del,
  get,
  getAll,
  getAssignable,
  getDataScopeOptions,
  getRoleUsers,
  getUnallocatedUsers,
  assignRoleUsers,
  cancelRoleUsers
}

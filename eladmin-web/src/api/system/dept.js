/**
 * 组织部门树查询、上级回显及增删改接口模块
 */
import request from '@/utils/request'

/** 按条件查询部门列表 */
export function getDepts(params) {
  return request({
    url: 'api/dept',
    method: 'get',
    params
  })
}

/** 根据部门 ID 集合向上回显完整祖先树 */
export function getDeptSuperior(ids, exclude, permission) {
  exclude = exclude !== undefined ? exclude : false
  const data = Array.isArray(ids) ? ids : [ids]
  const params = { exclude }
  if (permission) {
    params.permission = permission
  }
  return request({
    url: 'api/dept/superior',
    method: 'post',
    params,
    data
  })
}

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/dept',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/dept',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/dept',
    method: 'put',
    data
  })
}

export default { add, edit, del, getDepts, getDeptSuperior }

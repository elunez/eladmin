/**
 * 数据字典主表查询与增删改接口模块
 */
import request from '@/utils/request'

/** 查询全部数据字典 */
export function getDicts() {
  return request({
    url: 'api/dict/all',
    method: 'get'
  })
}

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/dict',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/dict/',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/dict',
    method: 'put',
    data
  })
}

export default { add, edit, del }

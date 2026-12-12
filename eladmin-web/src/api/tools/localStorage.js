/**
 * 本地文件存储记录编辑与删除接口模块
 */
import request from '@/utils/request'

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/localStorage',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/localStorage/',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/localStorage',
    method: 'put',
    data
  })
}

/** 下载单个本地文件（blob） */
export function download(id) {
  return request({
    url: 'api/localStorage/download/' + id,
    method: 'get',
    responseType: 'blob'
  })
}

export default { add, edit, del, download }

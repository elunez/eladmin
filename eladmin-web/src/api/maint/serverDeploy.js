/**
 * 运维服务器配置管理接口模块
 */
import request from '@/utils/request'

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/serverDeploy',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/serverDeploy',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/serverDeploy',
    method: 'put',
    data
  })
}

export default { add, edit, del }

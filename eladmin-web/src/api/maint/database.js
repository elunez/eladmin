/**
 * 运维数据库配置管理接口模块
 */
import request from '@/utils/request'

/**
 * 新增数据库连接配置
 *
 * @param {Object} data 数据库配置对象
 */
export function add(data) {
  return request({
    url: 'api/database',
    method: 'post',
    data
  })
}

/**
 * 批量删除数据库连接配置
 *
 * @param {Array<number>} ids 数据库配置 ID 列表
 */
export function del(ids) {
  return request({
    url: 'api/database',
    method: 'delete',
    data: ids
  })
}

/**
 * 修改数据库连接配置
 *
 * @param {Object} data 数据库配置对象
 */
export function edit(data) {
  return request({
    url: 'api/database',
    method: 'put',
    data
  })
}

export default { add, edit, del }

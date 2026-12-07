/**
 * 代码生成器表级配置查询与更新接口模块
 */
import request from '@/utils/request'

/** 获取当前配置详情 */
export function get(tableName) {
  return request({
    url: 'api/genConfig',
    method: 'get',
    params: { tableName }
  })
}

/** 更新配置 */
export function update(data) {
  return request({
    url: 'api/genConfig',
    data,
    method: 'put'
  })
}

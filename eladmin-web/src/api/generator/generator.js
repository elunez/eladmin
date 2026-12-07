/**
 * 代码生成器接口模块（表结构同步、代码生成/预览/下载）
 */
import request from '@/utils/request'

/**
 * 触发代码生成、预览或打包下载
 *
 * @param {string} tableName 数据表名
 * @param {number} type 操作类型：0 生成到本地、1 预览代码、2 打包下载
 */
export function generator(tableName, type) {
  return request({
    url: 'api/generator/' + tableName + '/' + type,
    method: 'post',
    responseType: type === 2 ? 'blob' : ''
  })
}

/**
 * 保存表的字段生成配置
 *
 * @param {Array<Object>} data 字段配置列表
 */
export function save(data) {
  return request({
    url: 'api/generator',
    data,
    method: 'put'
  })
}

/**
 * 重新从数据库同步指定表的字段结构
 *
 * @param {Array<string>} tables 表名列表
 */
export function sync(tables) {
  return request({
    url: 'api/generator/sync',
    method: 'post',
    data: tables
  })
}

/**
 * 批量打包下载多张表的生成代码
 *
 * @param {Array<string>} tables 表名列表
 */
export function downloadBatch(tables) {
  return request({
    url: 'api/generator/downloadBatch',
    method: 'post',
    data: tables,
    responseType: 'blob'
  })
}

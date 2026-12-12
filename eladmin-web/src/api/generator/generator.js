/**
 * 代码生成器接口模块（元信息、字段结构同步、预览/下载/生成）
 */
import request from '@/utils/request'

/**
 * 获取代码生成器环境与模块元信息
 */
export function getMeta() {
  return request({
    url: 'api/generator/meta',
    method: 'get'
  })
}

/**
 * 获取指定表的字段配置列表
 *
 * @param {string} tableName 数据表名
 */
export function getColumns(tableName) {
  return request({
    url: 'api/generator/columns',
    method: 'get',
    params: { tableName }
  })
}

/**
 * 预览前后端代码与菜单 SQL
 *
 * @param {string} tableName 数据表名
 */
export function preview(tableName) {
  return request({
    url: 'api/generator/preview',
    method: 'get',
    params: { tableName }
  })
}

/**
 * 单表代码打包下载
 *
 * @param {string} tableName 数据表名
 */
export function download(tableName) {
  return request({
    url: 'api/generator/download',
    method: 'get',
    params: { tableName },
    responseType: 'blob'
  })
}

/**
 * 生成代码到本地源码目录
 *
 * @param {string} tableName 数据表名
 */
export function generate(tableName) {
  return request({
    url: 'api/generator/generate',
    method: 'post',
    params: { tableName }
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
    url: 'api/generator/download/batch',
    method: 'post',
    data: tables,
    responseType: 'blob'
  })
}

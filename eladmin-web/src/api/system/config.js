/**
 * 系统参数配置接口模块
 */
import request from '@/utils/request'

/** 新增系统参数 */
export function add(data) {
  return request({
    url: 'api/config',
    method: 'post',
    data
  })
}

/** 修改系统参数 */
export function edit(data) {
  return request({
    url: 'api/config',
    method: 'put',
    data
  })
}

/** 批量删除系统参数 */
export function del(ids) {
  return request({
    url: 'api/config',
    method: 'delete',
    data: ids
  })
}

/** 清空并刷新参数配置缓存 */
export function refreshCache() {
  return request({
    url: 'api/config/refreshCache',
    method: 'delete'
  })
}

/** 按参数键名查询参数值 */
export function getByKey(configKey) {
  return request({
    url: 'api/config/key/' + encodeURIComponent(configKey),
    method: 'get'
  })
}

/** 获取站点公开配置（无需登录） */
export function getSiteConfig() {
  return request({
    url: 'api/config/site',
    method: 'get'
  })
}

export default { add, edit, del, refreshCache, getByKey, getSiteConfig }

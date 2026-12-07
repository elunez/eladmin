/**
 * 数据字典明细项查询与增删改接口模块
 */
import request from '@/utils/request'

/** 获取当前配置详情 */
export function get(dictName) {
  const params = {
    dictName,
    page: 0,
    size: 9999
  }
  return request({
    url: 'api/dictDetail',
    method: 'get',
    params
  })
}

/** 按字典名称批量获取字典明细映射 */
export function getDictMap(dictName) {
  const params = {
    dictName
  }
  return request({
    url: 'api/dictDetail/map',
    method: 'get',
    params
  })
}

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/dictDetail',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(id) {
  return request({
    url: 'api/dictDetail/' + id,
    method: 'delete'
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/dictDetail',
    method: 'put',
    data
  })
}

export default { add, edit, del }

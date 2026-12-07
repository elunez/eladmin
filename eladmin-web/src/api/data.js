/**
 * 通用表格数据分页查询与文件流下载接口模块
 */
import request from '@/utils/request'
import qs from 'qs'

/** 通用列表分页查询 */
export function initData(url, params) {
  return request({
    url: url + '?' + qs.stringify(params, { indices: false }),
    method: 'get'
  })
}

/** 按条件导出文件流（blob） */
export function download(url, params) {
  return request({
    url: url + '?' + qs.stringify(params, { indices: false }),
    method: 'get',
    responseType: 'blob'
  })
}

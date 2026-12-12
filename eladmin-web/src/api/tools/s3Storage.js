/**
 * S3 协议对象存储下载链接获取与批量删除接口模块
 */
import request from '@/utils/request'

/** 按条件导出文件流（blob） */
export function download(id) {
  return request({
    url: 'api/s3Storage/download/' + id,
    method: 'get'
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/s3Storage',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/s3Storage',
    method: 'put',
    data
  })
}

export default { edit, del, download }

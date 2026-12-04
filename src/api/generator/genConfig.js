import request from '@/utils/request'

export function get(tableName) {
  return request({
    url: 'api/genConfig',
    method: 'get',
    params: { tableName }
  })
}

export function update(data) {
  return request({
    url: 'api/genConfig',
    data,
    method: 'put'
  })
}

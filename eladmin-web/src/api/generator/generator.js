import request from '@/utils/request'

export function getAllTable() {
  return request({
    url: 'api/generator/tables/all',
    method: 'get'
  })
}

export function generator(tableName, type) {
  return request({
    url: 'api/generator',
    method: 'post',
    data: { tableName, type },
    responseType: type === 2 ? 'blob' : ''
  })
}

export function downloadBatch(tableNames) {
  return request({
    url: 'api/generator/download/batch',
    method: 'post',
    data: tableNames,
    responseType: 'blob'
  })
}

export function save(data) {
  return request({
    url: 'api/generator',
    data,
    method: 'put'
  })
}

export function sync(tables) {
  return request({
    url: 'api/generator/sync',
    method: 'post',
    data: tables
  })
}

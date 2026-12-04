import request from '@/utils/request'

export function del(sessionIds) {
  return request({
    url: 'auth/online',
    method: 'delete',
    data: sessionIds
  })
}

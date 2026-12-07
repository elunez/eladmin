/**
 * 在线用户强退与会话管理接口模块
 */
import request from '@/utils/request'

/** 批量删除记录 */
export function del(sessionIds) {
  return request({
    url: 'auth/online',
    method: 'delete',
    data: sessionIds
  })
}

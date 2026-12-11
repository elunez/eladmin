/**
 * 系统登录日志与账号解锁接口模块
 */
import request from '@/utils/request'

/** 批量删除登录日志 */
export function del(ids) {
  return request({
    url: 'api/login-logs',
    method: 'delete',
    data: ids
  })
}

/** 清空全部登录日志 */
export function clearAll() {
  return request({
    url: 'api/login-logs/clear',
    method: 'delete'
  })
}

/** 管理员手动解锁指定账号 */
export function unlockAccount(username) {
  return request({
    url: 'api/login-logs/unlock',
    method: 'delete',
    params: { username }
  })
}

/** 查询当前登录用户自己的登录日志 */
export function getUserLoginLogs(params) {
  return request({
    url: 'api/login-logs/user',
    method: 'get',
    params
  })
}

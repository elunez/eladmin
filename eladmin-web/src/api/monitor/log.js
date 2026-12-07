/**
 * 系统操作日志与错误日志清理、详情查询接口模块
 */
import request from '@/utils/request'

/** 查询单条异常日志的堆栈详情 */
export function getErrDetail(id) {
  return request({
    url: 'api/logs/error/' + id,
    method: 'get'
  })
}

/** 清空全部错误日志 */
export function delAllError() {
  return request({
    url: 'api/logs/del/error',
    method: 'delete'
  })
}

/** 清空全部操作日志 */
export function delAllInfo() {
  return request({
    url: 'api/logs/del/info',
    method: 'delete'
  })
}

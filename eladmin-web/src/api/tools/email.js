/**
 * 邮件 SMTP 配置查询、更新与发信接口模块
 */
import request from '@/utils/request'

/** 获取当前配置详情 */
export function get() {
  return request({
    url: 'api/email',
    method: 'get'
  })
}

/** 更新配置 */
export function update(data) {
  return request({
    url: 'api/email',
    data,
    method: 'put'
  })
}

/** 发送 HTML 邮件 */
export function send(data) {
  return request({
    url: 'api/email',
    data,
    method: 'post'
  })
}

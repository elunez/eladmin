/**
 * 邮箱验证码发送接口模块
 */
import request from '@/utils/request'

/**
 * 向目标邮箱发送修改邮箱验证码
 *
 * @param {string} data 目标邮箱地址
 */
export function resetEmail(data) {
  return request({
    url: 'api/code/resetEmail?email=' + encodeURIComponent(data),
    method: 'post'
  })
}

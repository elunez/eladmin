/**
 * 系统登录认证、用户信息获取、图形验证码与登出接口模块
 */
import request from '@/utils/request'

/** 用户名密码与验证码登录 */
export function login(username, password, code, uuid) {
  return request({
    url: 'auth/login',
    method: 'post',
    data: {
      username,
      password,
      code,
      uuid
    }
  })
}

/** 获取当前登录用户信息与权限列表 */
export function getInfo() {
  return request({
    url: 'auth/info',
    method: 'get'
  })
}

/** 获取登录图形验证码 */
export function getCodeImg() {
  return request({
    url: 'auth/code',
    method: 'get'
  })
}

/** 退出登录并注销服务端会话 */
export function logout() {
  return request({
    url: 'auth/logout',
    method: 'delete'
  })
}

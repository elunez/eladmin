/**
 * 登录 Token 的 Cookie 存取与清除工具模块
 */
import Cookies from 'js-cookie'
import Config from '@/settings'

const TokenKey = Config.TokenKey

/** 从 Cookie 读取当前登录 Token */
export function getToken() {
  return Cookies.get(TokenKey)
}

/** 将登录 Token 写入 Cookie（支持记住我持久化天数） */
export function setToken(token, rememberMe) {
  if (rememberMe) {
    return Cookies.set(TokenKey, token, { expires: Config.tokenCookieExpires })
  } else return Cookies.set(TokenKey, token)
}

/** 从 Cookie 中清除登录 Token */
export function removeToken() {
  return Cookies.remove(TokenKey)
}

import { defineStore } from 'pinia'
import { login, getInfo, logout } from '@/api/login'
import { getToken, setToken, removeToken } from '@/utils/auth'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: getToken(),
    user: {},
    roles: [],
    permissions: [],
    // 第一次加载菜单时用到
    loadMenus: false
  }),
  actions: {
    setUserInfo(res) {
      const roles = Array.isArray(res.roles) ? res.roles : []
      const permissions = Array.isArray(res.permissions) ? res.permissions : []
      // 如果没有任何角色编码，则赋予默认占位值，避免路由守卫循环拉取用户信息
      this.roles = roles.length === 0 ? ['ROLE_SYSTEM_DEFAULT'] : roles
      this.permissions = permissions
      this.user = res.user || {}
    },
    clearSession() {
      this.token = ''
      this.roles = []
      this.permissions = []
      removeToken()
    },
    // 登录
    Login(userInfo) {
      const rememberMe = userInfo.rememberMe
      return new Promise((resolve, reject) => {
        login(userInfo.username, userInfo.password, userInfo.code, userInfo.uuid).then(res => {
          setToken(res.token, rememberMe)
          this.token = res.token
          this.setUserInfo(res.user)
          this.loadMenus = true
          resolve()
        }).catch(error => {
          reject(error)
        })
      })
    },
    // 获取用户信息
    GetInfo() {
      return new Promise((resolve, reject) => {
        getInfo().then(res => {
          this.setUserInfo(res)
          resolve(res)
        }).catch(error => {
          reject(error)
        })
      })
    },
    // 登出
    LogOut() {
      return new Promise((resolve, reject) => {
        logout().then(() => {
          this.clearSession()
          resolve()
        }).catch(error => {
          this.clearSession()
          reject(error)
        })
      })
    },
    updateLoadMenus() {
      this.loadMenus = false
    }
  }
})

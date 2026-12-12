import axios from 'axios'
import router from '@/router/routers'
import { Notification } from 'element-ui'
import store from '../store'
import { getToken } from '@/utils/auth'
import Config from '@/settings'
import Cookies from 'js-cookie'

// 401 登出并发锁，避免多接口同时 401 时重复触发登出与刷新
let isLoggingOut = false

// 统一以无标题正文展示接口错误，保持单行紧凑与多行清晰折行
function notifyError(rawMessage, fallbackMessage = '操作失败') {
  const text = rawMessage === undefined || rawMessage === null ? '' : String(rawMessage).trim()
  Notification.error({
    title: '',
    message: text || fallbackMessage,
    duration: 5000
  })
}

// 创建 axios 实例
const service = axios.create({
  baseURL: process.env.NODE_ENV === 'production' ? process.env.VUE_APP_BASE_API : '/', // api 的 base_url
  timeout: Config.timeout // 请求超时时间
})

// request 拦截器
service.interceptors.request.use(
  config => {
    if (getToken()) {
      config.headers['Authorization'] = getToken() // 让每个请求携带自定义 token
    }
    if (config.data instanceof FormData) {
      delete config.headers['Content-Type']
    } else if (!config.headers['Content-Type']) {
      config.headers['Content-Type'] = 'application/json'
    }
    return config
  },
  error => {
    return Promise.reject(error)
  }
)

// response 拦截器
service.interceptors.response.use(
  response => {
    return response.data
  },
  error => {
    // 兼容 blob 下载出错时的 JSON 提示
    if (error.response && error.response.data instanceof Blob && error.response.data.type.toLowerCase().indexOf('json') !== -1) {
      const reader = new FileReader()
      reader.readAsText(error.response.data, 'utf-8')
      reader.onload = function() {
        try {
          const errorMsg = JSON.parse(reader.result).message
          notifyError(errorMsg, '文件下载失败')
        } catch (e) {
          notifyError('', '文件下载失败')
        }
      }
      return Promise.reject(error)
    }

    const code = error.response && error.response.data ? error.response.data.status : 0
    if (!code) {
      if (error.code === 'ECONNABORTED' || String(error).indexOf('timeout') !== -1) {
        notifyError('网络请求超时')
      } else {
        notifyError('接口请求失败')
      }
      return Promise.reject(error)
    }

    if (code === 401) {
      if (!isLoggingOut) {
        isLoggingOut = true
        store.dispatch('LogOut').catch(() => {}).finally(() => {
          // 登录界面提示会话失效
          Cookies.set('point', 401)
          location.reload()
        })
      }
    } else if (code === 403) {
      router.push({ path: '/401' })
    } else {
      const errorMsg = error.response.data.message
      if (errorMsg !== undefined) {
        notifyError(errorMsg)
      }
    }
    return Promise.reject(error)
  }
)

export default service

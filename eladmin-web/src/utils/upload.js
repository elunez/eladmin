/**
 * 通用表单文件上传工具（multipart/form-data，携带当前登录 Token）
 */
import axios from 'axios'
import { getToken } from '@/utils/auth'

/** 上传单个文件到指定接口地址 */
export function upload(api, file) {
  var data = new FormData()
  data.append('file', file)
  const config = {
    headers: { 'Authorization': getToken() }
  }
  return axios.post(api, data, config)
}

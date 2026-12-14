import { defineStore } from 'pinia'

const rawBaseApi = import.meta.env.VUE_APP_BASE_API || import.meta.env.VITE_APP_BASE_API || '/'
// 适配 Nginx 反向代理
const baseUrl = rawBaseApi === '/' ? '' : rawBaseApi

export const useApiStore = defineStore('api', {
  state: () => ({
    // 图片上传
    imagesUploadApi: baseUrl + '/api/localStorage/pictures',
    // 修改头像
    updateAvatarApi: baseUrl + '/api/users/updateAvatar',
    // S3 云存储文件上传
    s3UploadApi: baseUrl + '/api/s3Storage',
    // Druid SQL 监控页
    sqlApi: baseUrl + '/druid/index.html',
    // Knife4j 接口文档
    swaggerApi: baseUrl + '/doc.html',
    // 本地文件上传
    fileUploadApi: baseUrl + '/api/localStorage',
    // 基础接口前缀
    baseApi: baseUrl
  })
})

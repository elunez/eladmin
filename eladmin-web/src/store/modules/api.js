// 适配 Nginx 反向代理
const baseUrl = process.env.VUE_APP_BASE_API === '/' ? '' : process.env.VUE_APP_BASE_API
const api = {
  state: {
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
  }
}

export default api

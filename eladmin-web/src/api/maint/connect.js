/**
 * 运维数据库与服务器连通性测试接口模块
 */
import request from '@/utils/request'

/** 测试运维数据库连接连通性 */
export function testDbConnect(data) {
  return request({
    url: 'api/database/testConnect',
    method: 'post',
    data
  })
}

/** 测试运维服务器 SSH 连通性 */
export function testServerConnect(data) {
  return request({
    url: 'api/serverDeploy/testConnect',
    method: 'post',
    data
  })
}

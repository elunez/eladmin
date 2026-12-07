/**
 * Quartz 定时任务启停、立即执行与增删改接口模块
 */
import request from '@/utils/request'

export function getAll() {
  return request({
    url: 'api/jobs',
    method: 'get',
    params: {
      page: 0,
      size: 1000
    }
  })
}

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/jobs',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/jobs',
    method: 'delete',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/jobs',
    method: 'put',
    data
  })
}

/** 切换定时任务暂停/恢复状态 */
export function updateIsPause(id) {
  return request({
    url: 'api/jobs/' + id,
    method: 'put'
  })
}

/** 立即触发执行一次指定定时任务 */
export function execution(id) {
  return request({
    url: 'api/jobs/exec/' + id,
    method: 'put'
  })
}

export default { getAll, del, updateIsPause, execution, add, edit }

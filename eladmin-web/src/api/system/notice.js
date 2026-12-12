/**
 * 系统通知公告与个人站内信接口模块
 */
import request from '@/utils/request'

/** 新增通知公告 */
export function add(data) {
  return request({
    url: 'api/notices',
    method: 'post',
    data
  })
}

/** 修改通知公告 */
export function edit(data) {
  return request({
    url: 'api/notices',
    method: 'put',
    data
  })
}

/** 新增并立即发布通知公告 */
export function createAndPublish(data) {
  return request({
    url: 'api/notices/publish',
    method: 'post',
    data
  })
}

/** 修改并立即发布通知公告 */
export function updateAndPublish(data) {
  return request({
    url: 'api/notices/publish',
    method: 'put',
    data
  })
}

/** 批量删除通知公告 */
export function del(ids) {
  return request({
    url: 'api/notices',
    method: 'delete',
    data: ids
  })
}

/** 获取单条通知公告详情 */
export function getDetail(id) {
  return request({
    url: 'api/notices/' + id,
    method: 'get'
  })
}

/** 分页查询通知已读用户明细 */
export function getNoticeReaders(id, params) {
  return request({
    url: 'api/notices/' + id + '/readers',
    method: 'get',
    params
  })
}

/** 发布通知公告 */
export function publishNotice(id) {
  return request({
    url: 'api/notices/' + id + '/publish',
    method: 'put'
  })
}

/** 撤回通知公告 */
export function revokeNotice(id) {
  return request({
    url: 'api/notices/' + id + '/revoke',
    method: 'put'
  })
}

/** 搜索可选接收用户（通知新增/编辑弹窗使用） */
export function searchNoticeUsers(blurry) {
  return request({
    url: 'api/notices/users',
    method: 'get',
    params: blurry ? { blurry } : {}
  })
}

/** 分页查询当前登录用户的站内信列表 */
export function getMyNotices(params) {
  return request({
    url: 'api/notices/mine',
    method: 'get',
    params
  })
}

/** 查询当前登录用户未读消息数 */
export function getUnreadCount() {
  return request({
    url: 'api/notices/mine/unread-count',
    method: 'get'
  })
}

/** 查看当前用户单条消息详情并自动标记已读 */
export function getMyNoticeDetail(id) {
  return request({
    url: 'api/notices/mine/' + id,
    method: 'get'
  })
}

/** 标记单条消息为已读 */
export function markNoticeRead(id) {
  return request({
    url: 'api/notices/mine/' + id + '/read',
    method: 'put'
  })
}

/** 标记全部消息为已读 */
export function markAllNoticeRead() {
  return request({
    url: 'api/notices/mine/read-all',
    method: 'put'
  })
}

export default { add, edit, del }

/** 获取当前登录会话的一次性 WebSocket 凭据 */
export function getNoticeSocketTicket() {
  return request({
    url: 'auth/websocket-ticket',
    method: 'post',
    params: { channel: 'notice' }
  })
}

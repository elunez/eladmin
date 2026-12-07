/**
 * 用户管理、角色分配、密码重置、个人资料及批量导入接口模块
 */
import request from '@/utils/request'
import { encrypt } from '@/utils/rsaEncrypt'

/** 新增记录 */
export function add(data) {
  return request({
    url: 'api/users',
    method: 'post',
    data
  })
}

/** 批量删除记录 */
export function del(ids) {
  return request({
    url: 'api/users',
    method: 'delete',
    data: ids
  })
}

/** 管理员批量重置用户密码 */
export function resetPwd(ids) {
  return request({
    url: 'api/users/resetPwd',
    method: 'put',
    data: ids
  })
}

/** 修改记录 */
export function edit(data) {
  return request({
    url: 'api/users',
    method: 'put',
    data
  })
}

/** 为指定用户分配角色集合 */
export function assignRoles(id, roleIds) {
  return request({
    url: 'api/users/' + id + '/roles',
    method: 'put',
    data: { roleIds }
  })
}

/** 个人中心修改当前用户资料 */
export function editUser(data) {
  return request({
    url: 'api/users/center',
    method: 'put',
    data
  })
}

/** 修改当前用户密码（RSA 加密传输） */
export function updatePass(user) {
  const data = {
    oldPass: encrypt(user.oldPass),
    newPass: encrypt(user.newPass)
  }
  return request({
    url: 'api/users/updatePass',
    method: 'post',
    data
  })
}

/** 通过邮箱验证码修改当前用户邮箱 */
export function updateEmail(form) {
  const data = {
    password: encrypt(form.pass),
    email: form.email
  }
  return request({
    url: 'api/users/updateEmail/' + form.code,
    method: 'post',
    data
  })
}

/** 下载用户批量导入 Excel 模板 */
export function downloadImportTemplate() {
  return request({
    url: 'api/users/import/template',
    method: 'get',
    responseType: 'blob'
  })
}

/** 上传 Excel 批量导入用户数据 */
export function importUsers(file, updateSupport = false) {
  const formData = new FormData()
  formData.append('file', file)
  formData.append('updateSupport', updateSupport)
  return request({
    url: 'api/users/import',
    method: 'post',
    data: formData
  })
}

export default { add, edit, del, resetPwd, assignRoles, downloadImportTemplate, importUsers }

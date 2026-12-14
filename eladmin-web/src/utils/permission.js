import { useUserStore } from '@/store'

function isSuperAdmin() {
  const userStore = useUserStore()
  const roles = userStore.roles || []
  return roles.includes('super_admin')
}

/**
 * 权限码与角色编码校验工具（超级管理员默认放行）
 */
export default {
  install(app) {
    app.config.globalProperties.checkPer = (value) => {
      if (value && value instanceof Array && value.length > 0) {
        if (isSuperAdmin()) {
          return true
        }
        const userStore = useUserStore()
        const permissions = userStore.permissions || []
        return permissions.some(perm => value.includes(perm))
      } else {
        console.error(`need permissions! Like v-permission="['user:add','user:edit']"`)
        return false
      }
    }
    app.config.globalProperties.checkRole = (value) => {
      if (value && value instanceof Array && value.length > 0) {
        if (isSuperAdmin()) {
          return true
        }
        const userStore = useUserStore()
        const roles = userStore.roles || []
        return roles.some(role => value.includes(role))
      } else {
        console.error(`need roles! Like v-role="['super_admin','finance']"`)
        return false
      }
    }
  }
}

/**
 * 自定义按钮权限指令 v-permission，按当前用户菜单权限决定是否移除 DOM 节点（超级管理员默认放行）
 */
import { useUserStore } from '@/store'

export default {
  mounted(el, binding) {
    const { value } = binding
    const userStore = useUserStore()
    const roles = userStore.roles || []
    if (roles.includes('super_admin')) {
      return
    }
    const permissions = userStore.permissions || []
    if (value && value instanceof Array) {
      if (value.length > 0) {
        const hasPermission = permissions.some(perm => value.includes(perm))
        if (!hasPermission) {
          el.parentNode && el.parentNode.removeChild(el)
        }
      }
    } else {
      throw new Error(`使用方式： v-permission="['user:add','user:edit']"`)
    }
  }
}

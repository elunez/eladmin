import router from './routers'
import { useUserStore, usePermissionStore, useSettingsStore } from '@/store'
import Config from '@/settings'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'
import { getToken } from '@/utils/auth'
import { buildMenus } from '@/api/system/menu'
import { filterAsyncRouter } from '@/store/modules/permission'

NProgress.configure({ showSpinner: false })

const whiteList = ['/login']
const notFoundRoute = Symbol('NotFound')

// 首次访问动态地址时先保留原地址，等全局守卫加载菜单并重新匹配后再处理 404。
router.addRoute({
  path: '/:pathMatch(.*)*',
  name: notFoundRoute,
  beforeEnter: to => ({ path: '/404', query: to.query, hash: to.hash })
})

router.beforeEach(async(to, from) => {
  const settingsStore = useSettingsStore()
  const userStore = useUserStore()

  if (to.meta && to.meta.title) {
    document.title = to.meta.title + ' - ' + (settingsStore.title || Config.title)
  }
  NProgress.start()

  if (getToken()) {
    if (to.path === '/login') {
      NProgress.done()
      return { path: '/' }
    }
    if (userStore.roles.length === 0) {
      try {
        await userStore.GetInfo()
        return await loadMenus(to)
      } catch (e) {
        try {
          await userStore.LogOut()
        } catch (err) {
          // 忽略登出异常
        }
        location.reload()
        return false
      }
    } else if (userStore.loadMenus) {
      try {
        return await loadMenus(to, true)
      } catch (e) {
        NProgress.done()
        return false
      }
    }
    return true
  } else {
    if (whiteList.includes(to.path)) {
      return true
    }
    NProgress.done()
    return {
      path: '/login',
      query: { redirect: to.fullPath }
    }
  }
})

/**
 * 拉取当前用户菜单并分别注册侧边栏展示路由与扁平化实际路由
 *
 * @param {Object} to 目标路由对象
 * @param {boolean} afterLogin 是否为刚登录后的首次路由加载
 */
export async function loadMenus(to, afterLogin = false) {
  const permissionStore = usePermissionStore()
  const userStore = useUserStore()

  const menus = await buildMenus()
  const sidebarRoutes = filterAsyncRouter(JSON.parse(JSON.stringify(menus)))
  const rewriteRoutes = filterAsyncRouter(JSON.parse(JSON.stringify(menus)), false, true)

  permissionStore.GenerateRoutes(rewriteRoutes)
  permissionStore.SetSidebarRouters(sidebarRoutes)
  rewriteRoutes.forEach(route => {
    router.addRoute(route)
  })
  userStore.updateLoadMenus()

  // 切换账号后若无权访问原地址，直接回到首页。
  if (afterLogin && router.resolve(to.fullPath).name === notFoundRoute) {
    return { path: '/dashboard', replace: true }
  }
  return { path: to.path, query: to.query, hash: to.hash, replace: true }
}

router.afterEach(() => {
  NProgress.done()
})

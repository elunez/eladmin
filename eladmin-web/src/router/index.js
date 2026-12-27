import router from './routers'
import store from '@/store'
import Config from '@/settings'
import NProgress from 'nprogress' // progress bar
import 'nprogress/nprogress.css'// progress bar style
import { getToken } from '@/utils/auth' // getToken from cookie
import { buildMenus } from '@/api/system/menu'
import { filterAsyncRouter } from '@/store/modules/permission'

NProgress.configure({ showSpinner: false })// NProgress Configuration

const whiteList = ['/login']// no redirect whitelist

router.beforeEach((to, from, next) => {
  if (to.meta.title) {
    document.title = to.meta.title + ' - ' + (store.state.settings.title || Config.title)
  }
  NProgress.start()
  if (getToken()) {
    // 已登录且要跳转的页面是登录页
    if (to.path === '/login') {
      next({ path: '/' })
      NProgress.done()
    } else {
      if (store.getters.roles.length === 0) { // 判断当前用户是否已拉取完user_info信息
        store.dispatch('GetInfo').then(() => { // 拉取user_info
          // 动态路由，拉取菜单
          return loadMenus(next, to)
        }).catch(() => {
          store.dispatch('LogOut').catch(() => {}).finally(() => {
            location.reload() // 为了重新实例化vue-router对象 避免bug
          })
        })
      // 登录时未拉取 菜单，在此处拉取
      } else if (store.getters.loadMenus) {
        loadMenus(next, to, true).catch(() => {
          next(false)
          NProgress.done()
        })
      } else {
        next()
      }
    }
  } else {
    /* has no token*/
    if (whiteList.indexOf(to.path) !== -1) { // 在免登录白名单，直接进入
      next()
    } else {
      next({
        path: '/login',
        query: { redirect: to.fullPath }
      })
      NProgress.done()
    }
  }
})

/**
 * 拉取当前用户菜单并分别注册侧边栏展示路由与扁平化实际路由
 *
 * @param {Function} next Vue Router 导航回调
 * @param {Object} to 目标路由对象
 * @param {boolean} afterLogin 是否为刚登录后的首次路由加载
 */
export async function loadMenus(next, to, afterLogin = false) {
  const menus = await buildMenus()
  const sidebarRoutes = filterAsyncRouter(JSON.parse(JSON.stringify(menus)))
  const rewriteRoutes = filterAsyncRouter(JSON.parse(JSON.stringify(menus)), false, true)
  rewriteRoutes.push({ path: '*', redirect: '/404', hidden: true })

  await store.dispatch('GenerateRoutes', rewriteRoutes)
  await store.dispatch('SetSidebarRouters', sidebarRoutes)
  router.addRoutes(rewriteRoutes)
  await store.dispatch('updateLoadMenus')

  // 首次登录可能沿用上一个账号的地址，用当前账号的路由重新匹配。
  if (afterLogin) {
    const matched = router.match(to.fullPath)
    if (matched.path === '/404' && matched.redirectedFrom) {
      return next({ path: '/dashboard', replace: true })
    }
  }
  next({ path: to.path, query: to.query, hash: to.hash, replace: true })
}

router.afterEach(() => {
  NProgress.done() // finish progress bar
})

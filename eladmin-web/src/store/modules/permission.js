/**
 * 动态路由权限 Store（负责后端菜单树递归转换与多级路由扁平化）
 */
import { defineStore } from 'pinia'
import { constantRouterMap } from '@/router/routers'
import Layout from '@/layout/index.vue'
import ParentView from '@/components/ParentView/index.vue'

// 预收集 views 目录下全部 Vue 页面模块（Vite 动态路由按需加载）
const viewModules = import.meta.glob('../../views/**/*.vue')

export const usePermissionStore = defineStore('permission', {
  state: () => ({
    routers: constantRouterMap,
    addRouters: [],
    sidebarRouters: []
  }),
  actions: {
    GenerateRoutes(asyncRouter) {
      this.addRouters = asyncRouter
      this.routers = constantRouterMap.concat(asyncRouter)
    },
    SetSidebarRouters(sidebarRouter) {
      this.sidebarRouters = constantRouterMap.concat(sidebarRouter)
    }
  }
})

export const filterAsyncRouter = (routers, lastRouter = false, type = false) => {
  return routers.filter(router => {
    if (type && router.children) {
      router.children = filterChildren(router.children)
    }
    if (router.component) {
      if (router.component === 'Layout') {
        router.component = Layout
      } else if (router.component === 'ParentView') {
        router.component = ParentView
      } else {
        const component = router.component
        router.component = loadView(component)
      }
    }
    if (router.children != null && router.children && router.children.length) {
      router.children = filterAsyncRouter(router.children, router, type)
    } else {
      delete router['children']
      delete router['redirect']
    }
    return true
  })
}

function filterChildren(childrenMap, lastRouter = false) {
  let children = []
  childrenMap.forEach(el => {
    if (el.children && el.children.length) {
      if (el.component === 'ParentView') {
        el.children.forEach(c => {
          c.path = el.path + '/' + c.path
          if (c.children && c.children.length) {
            children = children.concat(filterChildren(c.children, c))
            return
          }
          children.push(c)
        })
        return
      }
    }
    if (lastRouter) {
      el.path = lastRouter.path + '/' + el.path
    }
    children = children.concat(el)
  })
  return children
}

export const loadView = (view) => {
  const normalized = String(view || '').replace(/^\/+/, '').replace(/\.vue$/, '')
  const directKey = `../../views/${normalized}.vue`
  const indexKey = `../../views/${normalized}/index.vue`
  return viewModules[directKey] || viewModules[indexKey] || (() => import('@/views/features/404.vue'))
}

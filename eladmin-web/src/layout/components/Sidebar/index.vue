<template>
  <div :class="[{'has-logo': showLogo}, sideTheme]">
    <logo v-if="showLogo" :collapse="isCollapse" :side-theme="sideTheme" />
    <el-scrollbar wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
        :default-openeds="defaultOpeneds"
        :collapse="isCollapse"
        :background-color="menuBgColor"
        :text-color="menuTextColor"
        :active-text-color="activeTextColor"
        :collapse-transition="false"
        unique-opened
        mode="vertical"
      >
        <sidebar-item v-for="route in sidebarRouters" :key="route.path" :item="route" :base-path="route.path" />
      </el-menu>
    </el-scrollbar>
  </div>
</template>

<script>
import path from 'path'
import { mapGetters } from 'vuex'
import { isExternal } from '@/utils/validate'
import Logo from './Logo'
import SidebarItem from './SidebarItem'
import variables from '@/assets/styles/variables.scss'

function resolveSidebarPath(basePath, routePath) {
  if (isExternal(routePath)) {
    return routePath
  }
  if (isExternal(basePath)) {
    return basePath
  }
  return path.resolve(basePath, routePath)
}

/**
 * 按与 SidebarItem 一致的路径规则，查找当前激活路由对应的全部祖先子菜单 index，
 * 供 el-menu 初始化直接展开，避免 F5 刷新后额外触发展开动画并与右侧表格渲染争抢主线程
 *
 * @param {Array} routes 侧边栏路由树
 * @param {string} targetPath 当前激活菜单路径
 * @param {string} basePath 当前层级基础路径
 * @param {Array<string>} parents 已收集的祖先子菜单 index
 * @returns {Array<string>|null} 命中的祖先子菜单 index 列表
 */
function findOpenedSubMenus(routes, targetPath, basePath = '', parents = []) {
  if (!Array.isArray(routes) || !targetPath) return null
  for (const item of routes) {
    if (!item || item.hidden) continue
    const nodeBasePath = basePath ? resolveSidebarPath(basePath, item.path) : item.path
    const children = Array.isArray(item.children) ? item.children : []
    const showingChildren = children.filter(child => child && !child.hidden)
    const singleChild = showingChildren.length === 1 ? showingChildren[0] : null
    const isSingleLeaf = (
      (showingChildren.length === 1 && (!singleChild.children || !singleChild.children.length)) ||
      showingChildren.length === 0
    ) && !item.alwaysShow

    if (isSingleLeaf) {
      const leafPath = singleChild
        ? resolveSidebarPath(nodeBasePath, singleChild.path)
        : resolveSidebarPath(nodeBasePath, '')
      if (leafPath === targetPath) {
        return parents
      }
      continue
    }

    const subMenuIndex = resolveSidebarPath(nodeBasePath, item.path)
    const matched = findOpenedSubMenus(children, targetPath, nodeBasePath, parents.concat(subMenuIndex))
    if (matched) {
      return matched
    }
  }
  return null
}

export default {
  components: { SidebarItem, Logo },
  data() {
    const sidebar = this.$store.getters.sidebar
    const route = this.$route || {}
    const activePath = (route.meta && route.meta.activeMenu) || route.path
    return {
      // 仅用于初始化默认展开，避免响应式变更触发 Element UI 2 覆盖用户手动展开状态
      defaultOpeneds: sidebar && sidebar.opened
        ? (findOpenedSubMenus(this.$store.getters.sidebarRouters, activePath) || [])
        : []
    }
  },
  computed: {
    ...mapGetters([
      'sidebarRouters',
      'sidebar'
    ]),
    activeMenu() {
      const route = this.$route
      const { meta, path } = route
      // if set path, the sidebar will highlight the path you set
      if (meta.activeMenu) {
        return meta.activeMenu
      }
      return path
    },
    showLogo() {
      return this.$store.state.settings.sidebarLogo
    },
    sideTheme() {
      return this.$store.state.settings.sideTheme
    },
    themeColor() {
      return this.$store.state.settings.theme
    },
    menuBgColor() {
      return this.sideTheme === 'theme-light' ? variables.lightMenuBg : variables.menuBg
    },
    menuTextColor() {
      return this.sideTheme === 'theme-light' ? variables.lightMenuText : variables.menuText
    },
    activeTextColor() {
      return this.sideTheme === 'theme-light' ? this.themeColor : '#ffffff'
    },
    variables() {
      return variables
    },
    isCollapse() {
      return !this.sidebar.opened
    }
  }
}
</script>

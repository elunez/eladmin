<template>
  <div :class="[{ 'has-logo': showLogo }, sideTheme]">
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
import { useAppStore, usePermissionStore, useSettingsStore } from '@/store'
import { resolveRoutePath } from '@/utils/path'
import Logo from './Logo.vue'
import SidebarItem from './SidebarItem.vue'

/**
 * 按与 SidebarItem 一致的路径规则，查找当前激活路由对应的全部祖先子菜单 index，
 * 供 el-menu 初始化直接展开，避免 F5 刷新后触发折叠动画并被右侧重表格阻塞卡顿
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
    const nodeBasePath = basePath ? resolveRoutePath(basePath, item.path) : item.path
    const children = Array.isArray(item.children) ? item.children : []
    const showingChildren = children.filter(child => child && !child.hidden)
    const singleChild = showingChildren.length === 1 ? showingChildren[0] : null
    const isSingleLeaf = (
      (showingChildren.length === 1 && (!singleChild.children || !singleChild.children.length)) ||
      showingChildren.length === 0
    ) && !item.alwaysShow

    if (isSingleLeaf) {
      const leafPath = singleChild
        ? resolveRoutePath(nodeBasePath, singleChild.path)
        : resolveRoutePath(nodeBasePath, '')
      if (leafPath === targetPath) {
        return parents
      }
      continue
    }

    const subMenuIndex = resolveRoutePath(nodeBasePath, item.path)
    const matched = findOpenedSubMenus(children, targetPath, nodeBasePath, parents.concat(subMenuIndex))
    if (matched) {
      return matched
    }
  }
  return null
}

const SIDEBAR_COLORS = {
  menuBg: '#243042',
  menuText: '#cbd5e1',
  lightMenuBg: '#ffffff',
  lightMenuText: '#334155'
}

export default {
  components: { SidebarItem, Logo },
  computed: {
    sidebarRouters() {
      return usePermissionStore().sidebarRouters
    },
    sidebar() {
      return useAppStore().sidebar
    },
    settingsStore() {
      return useSettingsStore()
    },
    activeMenu() {
      const route = this.$route
      const { meta, path } = route
      if (meta && meta.activeMenu) {
        return meta.activeMenu
      }
      return path
    },
    defaultOpeneds() {
      if (this.isCollapse) return []
      return findOpenedSubMenus(this.sidebarRouters, this.activeMenu) || []
    },
    showLogo() {
      return this.settingsStore.sidebarLogo
    },
    sideTheme() {
      return this.settingsStore.sideTheme
    },
    themeColor() {
      return this.settingsStore.theme
    },
    menuBgColor() {
      return this.sideTheme === 'theme-light' ? SIDEBAR_COLORS.lightMenuBg : SIDEBAR_COLORS.menuBg
    },
    menuTextColor() {
      return this.sideTheme === 'theme-light' ? SIDEBAR_COLORS.lightMenuText : SIDEBAR_COLORS.menuText
    },
    activeTextColor() {
      return this.sideTheme === 'theme-light' ? this.themeColor : '#ffffff'
    },
    isCollapse() {
      return !this.sidebar.opened
    }
  }
}
</script>

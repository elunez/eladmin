<template>
  <div :class="[{ 'has-logo': showLogo }, sideTheme]">
    <logo v-if="showLogo" :collapse="isCollapse" :side-theme="sideTheme" />
    <el-scrollbar wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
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
import Logo from './Logo.vue'
import SidebarItem from './SidebarItem.vue'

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

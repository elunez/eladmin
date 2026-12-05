<template>
  <div :class="[{'has-logo': showLogo}, sideTheme]">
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
import { mapGetters } from 'vuex'
import Logo from './Logo'
import SidebarItem from './SidebarItem'
import variables from '@/assets/styles/variables.scss'

export default {
  components: { SidebarItem, Logo },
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

<template>
  <div v-if="!item.hidden" class="menu-wrapper">
    <template v-if="hasOneShowingChild(item.children, item) && (!onlyOneChild.children || onlyOneChild.noShowingChildren) && !item.alwaysShow">
      <app-link v-if="onlyOneChild.meta" :to="resolvePath(onlyOneChild.path)">
        <el-menu-item
          :index="resolvePath(onlyOneChild.path)"
          :class="{ 'submenu-title-noDropdown': !isNest }"
          @mouseenter="schedulePrefetch(resolvePath(onlyOneChild.path))"
          @mouseleave="cancelPrefetch"
          @mousedown="prefetchRoute(resolvePath(onlyOneChild.path))"
        >
          <svg-icon v-if="onlyOneChild.meta.icon || (item.meta && item.meta.icon)" :icon-class="onlyOneChild.meta.icon || (item.meta && item.meta.icon)" />
          <template #title>
            <span>{{ onlyOneChild.meta.title }}</span>
          </template>
        </el-menu-item>
      </app-link>
    </template>

    <el-sub-menu v-else ref="subMenu" :index="resolvePath(item.path)" :popper-class="'sidebar-popper-' + sideTheme" teleported>
      <template #title>
        <svg-icon v-if="item.meta && item.meta.icon" :icon-class="item.meta.icon" />
        <span v-if="item.meta">{{ item.meta.title }}</span>
      </template>
      <sidebar-item
        v-for="child in item.children"
        :key="child.path"
        :is-nest="true"
        :item="child"
        :base-path="resolvePath(child.path)"
        class="nest-menu"
      />
    </el-sub-menu>
  </div>
</template>

<script>
import { useSettingsStore } from '@/store'
import { resolveRoutePath } from '@/utils/path'
import { isExternal } from '@/utils/validate'
import AppLink from './Link.vue'
import FixiOSBug from './FixiOSBug'

// 模块级记录已预拉取的路由路径与异步组件加载器，避免重复触发 import()
const prefetchedPaths = new Set()
const prefetchedLoaders = new WeakSet()

export default {
  name: 'SidebarItem',
  components: { AppLink },
  mixins: [FixiOSBug],
  props: {
    item: {
      type: Object,
      required: true
    },
    isNest: {
      type: Boolean,
      default: false
    },
    basePath: {
      type: String,
      default: ''
    }
  },
  data() {
    this.onlyOneChild = null
    this.prefetchTimer = null
    return {}
  },
  computed: {
    sideTheme() {
      return useSettingsStore().sideTheme || 'theme-dark'
    }
  },
  beforeUnmount() {
    this.cancelPrefetch()
  },
  methods: {
    hasOneShowingChild(children = [], parent) {
      const showingChildren = children.filter(item => {
        if (item.hidden) {
          return false
        } else {
          this.onlyOneChild = item
          return true
        }
      })

      if (showingChildren.length === 1) {
        return true
      }

      if (showingChildren.length === 0) {
        this.onlyOneChild = { ...parent, path: '', noShowingChildren: true }
        return true
      }

      return false
    },
    resolvePath(routePath) {
      return resolveRoutePath(this.basePath, routePath)
    },
    schedulePrefetch(targetPath) {
      if (!targetPath || isExternal(targetPath) || prefetchedPaths.has(targetPath)) {
        return
      }
      if (this.$route && this.$route.path === targetPath) {
        return
      }
      this.cancelPrefetch()
      // 50ms 悬停防抖：快速扫过菜单时不发多余请求，瞄准点击前可提前预拉 chunk
      this.prefetchTimer = setTimeout(() => {
        this.prefetchTimer = null
        this.prefetchRoute(targetPath)
      }, 50)
    },
    cancelPrefetch() {
      if (this.prefetchTimer) {
        clearTimeout(this.prefetchTimer)
        this.prefetchTimer = null
      }
    },
    prefetchRoute(targetPath) {
      this.cancelPrefetch()
      if (!targetPath || isExternal(targetPath) || prefetchedPaths.has(targetPath)) {
        return
      }
      if (!this.$router || (this.$route && this.$route.path === targetPath)) {
        return
      }
      const resolved = this.$router.resolve(targetPath)
      if (!resolved || !Array.isArray(resolved.matched) || !resolved.matched.length) {
        return
      }
      prefetchedPaths.add(targetPath)
      resolved.matched.forEach(record => {
        const components = record && record.components
        if (!components) return
        Object.values(components).forEach(comp => {
          if (typeof comp === 'function' && !comp.render && !comp.setup && !prefetchedLoaders.has(comp)) {
            prefetchedLoaders.add(comp)
            Promise.resolve(comp()).catch(() => {
              // 网络抖动失败时移除标记，允许后续再次尝试预加载
              prefetchedLoaders.delete(comp)
              prefetchedPaths.delete(targetPath)
            })
          }
        })
      })
    }
  }
}
</script>

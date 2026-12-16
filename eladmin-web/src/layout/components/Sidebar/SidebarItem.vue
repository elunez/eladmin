<template>
  <div v-if="!item.hidden" class="menu-wrapper">
    <template v-if="hasOneShowingChild(item.children,item) && (!onlyOneChild.children||onlyOneChild.noShowingChildren)&&!item.alwaysShow">
      <app-link v-if="onlyOneChild.meta" :to="resolvePath(onlyOneChild.path)">
        <el-menu-item
          :index="resolvePath(onlyOneChild.path)"
          :class="{ 'submenu-title-noDropdown': !isNest }"
          @mouseenter.native="schedulePrefetch(resolvePath(onlyOneChild.path))"
          @mouseleave.native="cancelPrefetch"
          @mousedown.native="prefetchRoute(resolvePath(onlyOneChild.path))"
        >
          <item :icon="onlyOneChild.meta.icon||(item.meta&&item.meta.icon)" :title="onlyOneChild.meta.title" />
        </el-menu-item>
      </app-link>
    </template>

    <el-submenu v-else ref="subMenu" :index="resolvePath(item.path)" :popper-class="'sidebar-popper-' + sideTheme" popper-append-to-body>
      <template slot="title">
        <item v-if="item.meta" :icon="item.meta && item.meta.icon" :title="item.meta.title" />
      </template>
      <sidebar-item
        v-for="child in item.children"
        :key="child.path"
        :is-nest="true"
        :item="child"
        :base-path="resolvePath(child.path)"
        class="nest-menu"
      />
    </el-submenu>
  </div>
</template>

<script>
import path from 'path'
import { isExternal } from '@/utils/validate'
import Item from './Item'
import AppLink from './Link'
import FixiOSBug from './FixiOSBug'

// 模块级记录已预拉取的路由路径与异步组件加载器，避免重复触发分包加载
const prefetchedPaths = new Set()
const prefetchedLoaders = new WeakSet()

export default {
  name: 'SidebarItem',
  components: { Item, AppLink },
  mixins: [FixiOSBug],
  props: {
    // route object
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
    // To fix https://github.com/PanJiaChen/vue-admin-template/issues/237
    // TODO: refactor with render function
    this.onlyOneChild = null
    this.prefetchTimer = null
    return {}
  },
  computed: {
    sideTheme() {
      return this.$store.state.settings.sideTheme || 'theme-dark'
    }
  },
  beforeDestroy() {
    this.cancelPrefetch()
  },
  methods: {
    hasOneShowingChild(children = [], parent) {
      const showingChildren = children.filter(item => {
        if (item.hidden) {
          return false
        } else {
          // Temp set(will be used if only has one showing child)
          this.onlyOneChild = item
          return true
        }
      })

      // When there is only one child router, the child router is displayed by default
      if (showingChildren.length === 1) {
        return true
      }

      // Show parent if there are no child router to display
      if (showingChildren.length === 0) {
        this.onlyOneChild = { ... parent, path: '', noShowingChildren: true }
        return true
      }

      return false
    },
    resolvePath(routePath) {
      if (isExternal(routePath)) {
        return routePath
      }
      if (isExternal(this.basePath)) {
        return this.basePath
      }
      return path.resolve(this.basePath, routePath)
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
      const matched = resolved && ((resolved.resolved && resolved.resolved.matched) || (resolved.route && resolved.route.matched))
      if (!Array.isArray(matched) || !matched.length) {
        return
      }
      prefetchedPaths.add(targetPath)
      const noop = () => {}
      matched.forEach(record => {
        const components = record && record.components
        if (!components) return
        Object.keys(components).forEach(key => {
          const comp = components[key]
          if (typeof comp === 'function' && !comp.cid && !comp.options && !comp.render && !prefetchedLoaders.has(comp)) {
            prefetchedLoaders.add(comp)
            const resetPrefetch = () => {
              // 网络抖动失败时移除标记，允许后续再次尝试预加载
              prefetchedLoaders.delete(comp)
              prefetchedPaths.delete(targetPath)
            }
            try {
              const result = comp(noop, resetPrefetch)
              if (result && typeof result.catch === 'function') {
                result.catch(resetPrefetch)
              }
            } catch (e) {
              resetPrefetch()
            }
          }
        })
      })
    }
  }
}
</script>

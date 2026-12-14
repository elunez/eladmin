<template>
  <div id="tags-view-container" class="tags-view-container">
    <div class="tags-scroll-btn tags-scroll-left" title="向左滚动" @click="scrollTags(-220)">
      <el-icon><ArrowLeft /></el-icon>
    </div>
    <scroll-pane ref="scrollPane" class="tags-view-wrapper">
      <router-link
        v-for="tag in visitedViews"
        ref="tag"
        :key="tag.path"
        :class="isActive(tag) ? 'active' : ''"
        :to="{ path: tag.path, query: tag.query, fullPath: tag.fullPath }"
        class="tags-view-item"
        @click.middle="closeSelectedTag(tag)"
        @contextmenu.prevent="openMenu(tag, $event)"
      >
        <svg-icon v-if="showTagsIcon && tag.meta && tag.meta.icon" :icon-class="tag.meta.icon" class="tag-icon" />
        <span class="tag-title">{{ tag.title }}</span>
        <span v-if="!(tag.meta && tag.meta.affix)" class="tag-close-btn" @click.prevent.stop="closeSelectedTag(tag)">
          <el-icon><Close /></el-icon>
        </span>
      </router-link>
    </scroll-pane>
    <div class="tags-actions">
      <div class="tags-action-btn" title="向右滚动" @click="scrollTags(220)">
        <el-icon><ArrowRight /></el-icon>
      </div>
      <el-dropdown trigger="click" @command="handleActionCommand">
        <div class="tags-action-btn" title="页签操作">
          <el-icon><ArrowDown /></el-icon>
        </div>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="refresh" icon="RefreshRight">刷新当前</el-dropdown-item>
            <el-dropdown-item command="closeCurrent" :disabled="isCurrentAffix" icon="Close">关闭当前</el-dropdown-item>
            <el-dropdown-item command="closeOthers" icon="CircleClose">关闭其他</el-dropdown-item>
            <el-dropdown-item command="closeAll" icon="FolderDelete">关闭全部</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <div class="tags-action-btn tags-refresh-btn" title="刷新当前页" @click="refreshCurrentTag">
        <el-icon><RefreshRight /></el-icon>
        <span>刷新</span>
      </div>
    </div>
    <ul v-show="visible" :style="{ left: left + 'px', top: top + 'px' }" class="contextmenu">
      <li @click="refreshSelectedTag(selectedTag)">
        <el-icon><RefreshRight /></el-icon>
        <span>刷新页面</span>
      </li>
      <li v-if="!(selectedTag.meta && selectedTag.meta.affix)" @click="closeSelectedTag(selectedTag)">
        <el-icon><Close /></el-icon>
        <span>关闭当前</span>
      </li>
      <li @click="closeOthersTags">
        <el-icon><CircleClose /></el-icon>
        <span>关闭其他</span>
      </li>
      <li @click="closeAllTags(selectedTag)">
        <el-icon><FolderDelete /></el-icon>
        <span>关闭全部</span>
      </li>
    </ul>
  </div>
</template>

<script>
import ScrollPane from './ScrollPane.vue'
import { resolveRoutePath } from '@/utils/path'
import { useTagsViewStore, usePermissionStore, useSettingsStore } from '@/store'

export default {
  components: { ScrollPane },
  data() {
    return {
      visible: false,
      top: 0,
      left: 0,
      selectedTag: {},
      affixTags: []
    }
  },
  computed: {
    visitedViews() {
      return useTagsViewStore().visitedViews
    },
    routes() {
      return usePermissionStore().routers
    },
    showTagsIcon() {
      return useSettingsStore().tagsIcon
    },
    currentTag() {
      return this.visitedViews.find(v => v.path === this.$route.path) || this.$route
    },
    isCurrentAffix() {
      return Boolean(this.currentTag && this.currentTag.meta && this.currentTag.meta.affix)
    }
  },
  watch: {
    $route() {
      this.addTags()
      this.moveToCurrentTag()
    },
    visible(value) {
      if (value) {
        document.body.addEventListener('click', this.closeMenu)
      } else {
        document.body.removeEventListener('click', this.closeMenu)
      }
    }
  },
  mounted() {
    this.initTags()
    this.addTags()
  },
  beforeUnmount() {
    document.body.removeEventListener('click', this.closeMenu)
  },
  methods: {
    isActive(route) {
      return route.path === this.$route.path
    },
    filterAffixTags(routes, basePath = '/') {
      let tags = []
      routes.forEach(route => {
        if (route.meta && route.meta.affix) {
          const tagPath = resolveRoutePath(basePath, route.path)
          tags.push({
            fullPath: tagPath,
            path: tagPath,
            name: route.name,
            meta: { ...route.meta }
          })
        }
        if (route.children) {
          const tempTags = this.filterAffixTags(route.children, route.path)
          if (tempTags.length >= 1) {
            tags = [...tags, ...tempTags]
          }
        }
      })
      return tags
    },
    initTags() {
      const affixTags = this.affixTags = this.filterAffixTags(this.routes)
      const tagsViewStore = useTagsViewStore()
      for (const tag of affixTags) {
        if (tag.name) {
          tagsViewStore.addVisitedView(tag)
        }
      }
    },
    addTags() {
      const { name } = this.$route
      if (name) {
        useTagsViewStore().addView(this.$route)
      }
      return false
    },
    moveToCurrentTag() {
      const tags = this.$refs.tag || []
      this.$nextTick(() => {
        for (const tag of tags) {
          if (tag && tag.to && tag.to.path === this.$route.path) {
            this.$refs.scrollPane && this.$refs.scrollPane.moveToTarget(tag)
            if (tag.to.fullPath !== this.$route.fullPath) {
              useTagsViewStore().updateVisitedView(this.$route)
            }
            break
          }
        }
      })
    },
    refreshSelectedTag(view) {
      useTagsViewStore().delCachedView(view).then(() => {
        const { fullPath } = view
        this.$nextTick(() => {
          this.$router.replace({
            path: '/redirect' + fullPath
          })
        })
      })
    },
    closeSelectedTag(view) {
      useTagsViewStore().delView(view).then(({ visitedViews }) => {
        if (this.isActive(view)) {
          this.toLastView(visitedViews, view)
        }
      })
    },
    closeOthersTags() {
      this.$router.push(this.selectedTag)
      useTagsViewStore().delOthersViews(this.selectedTag).then(() => {
        this.moveToCurrentTag()
      })
    },
    closeAllTags(view) {
      useTagsViewStore().delAllViews().then(({ visitedViews }) => {
        if (this.affixTags.some(tag => tag.path === view.path)) {
          return
        }
        this.toLastView(visitedViews, view)
      })
    },
    toLastView(visitedViews, view) {
      const latestView = visitedViews.slice(-1)[0]
      if (latestView) {
        this.$router.push(latestView)
      } else {
        if (view.name === 'Dashboard') {
          this.$router.replace({ path: '/redirect' + view.fullPath })
        } else {
          this.$router.push('/')
        }
      }
    },
    openMenu(tag, e) {
      const menuMinWidth = 128
      const rect = this.$el.getBoundingClientRect()
      const maxLeft = rect.width - menuMinWidth - 8
      const left = e.clientX - rect.left + 4

      this.left = Math.max(8, Math.min(left, maxLeft))
      this.top = e.clientY - rect.top + 4
      this.visible = true
      this.selectedTag = tag
    },
    closeMenu() {
      this.visible = false
    },
    scrollTags(delta) {
      if (this.$refs.scrollPane) {
        this.$refs.scrollPane.scrollBy(delta)
      }
    },
    refreshCurrentTag() {
      this.refreshSelectedTag(this.currentTag)
    },
    handleActionCommand(command) {
      const target = this.currentTag
      if (!target) return
      if (command === 'refresh') {
        this.refreshSelectedTag(target)
      } else if (command === 'closeCurrent') {
        if (!this.isCurrentAffix) {
          this.closeSelectedTag(target)
        }
      } else if (command === 'closeOthers') {
        this.selectedTag = target
        this.closeOthersTags()
      } else if (command === 'closeAll') {
        this.closeAllTags(target)
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.tags-view-container {
  height: 38px;
  width: 100%;
  background: #f8fafc;
  border-bottom: 1px solid #ebeef5;
  display: flex;
  align-items: center;
  position: relative;
  user-select: none;

  .tags-scroll-btn,
  .tags-action-btn {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    height: 38px;
    min-width: 32px;
    padding: 0 8px;
    color: #64748b;
    font-size: 13px;
    cursor: pointer;
    flex-shrink: 0;
    transition: background-color 0.2s ease, color 0.2s ease;

    &:hover {
      background-color: #eef2f6;
      color: #1f2937;
    }
  }

  .tags-scroll-left {
    width: 32px;
    padding: 0;
    border-right: 1px solid #ebeef5;
  }

  .tags-actions {
    display: inline-flex;
    align-items: center;
    flex-shrink: 0;
    height: 100%;

    .tags-action-btn {
      border-left: 1px solid #ebeef5;
    }

    .tags-refresh-btn {
      gap: 4px;
      padding: 0 12px;
      font-size: 12.5px;
      color: #475569;
    }
  }

  .tags-view-wrapper {
    flex: 1;
    min-width: 0;

    .tags-view-item {
      display: inline-flex;
      align-items: center;
      position: relative;
      cursor: pointer;
      height: 28px;
      line-height: 28px;
      color: #64748b;
      background: transparent;
      border: 1px solid transparent;
      padding: 0 11px;
      font-size: 12.5px;
      margin: 0 3px;
      border-radius: 7px;
      transition: background-color 0.2s ease, color 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;

      &:first-of-type {
        margin-left: 8px;
      }

      &:last-of-type {
        margin-right: 8px;
      }

      .tag-icon {
        display: block;
        width: 14px;
        height: 14px;
        margin-right: 6px;
        font-size: 14px;
        vertical-align: 0;
        flex-shrink: 0;
      }

      .tag-title {
        line-height: 1;
      }

      .tag-close-btn {
        display: inline-flex;
        align-items: center;
        justify-content: center;
        width: 15px;
        height: 15px;
        margin-left: 6px;
        border-radius: 50%;
        color: #9ca3af;
        font-size: 11px;
        transition: all 0.2s ease;

        &:hover {
          background-color: #d1d5db;
          color: #ffffff;
        }
      }

      &:hover:not(.active) {
        background-color: #eef2f6;
        color: #1f2937;
      }

      &.active {
        background-color: #ffffff;
        color: #111827;
        font-weight: 500;
        border-color: #e2e8f0;
        box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);

        .tag-icon {
          color: var(--theme-color, #1677ff);
        }

        .tag-close-btn {
          color: #94a3b8;

          &:hover {
            background-color: #e2e8f0;
            color: #1f2937;
          }
        }
      }
    }
  }

  .contextmenu {
    margin: 0;
    background: #ffffff;
    z-index: 3000;
    position: absolute;
    list-style-type: none;
    min-width: 120px;
    padding: 5px 0;
    border-radius: 8px;
    border: 1px solid #ebeef5;
    font-size: 13px;
    font-weight: 400;
    color: #374151;
    box-shadow: 0 6px 20px rgba(15, 23, 42, 0.12);

    li {
      display: flex;
      align-items: center;
      gap: 8px;
      margin: 0;
      padding: 7px 14px;
      line-height: 1.4;
      white-space: nowrap;
      cursor: pointer;
      transition: background-color 0.15s ease, color 0.15s ease;

      .el-icon {
        font-size: 14px;
        color: #64748b;
        transition: color 0.15s ease;
      }

      &:hover {
        background: #f3f6fa;
        color: var(--theme-color, #1677ff);

        .el-icon {
          color: var(--theme-color, #1677ff);
        }
      }
    }
  }
}
</style>

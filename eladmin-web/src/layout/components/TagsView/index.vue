<template>
  <div id="tags-view-container" class="tags-view-container">
    <div class="tags-scroll-btn tags-scroll-left" title="向左滚动" @click="scrollTags(-220)">
      <i class="el-icon-arrow-left" />
    </div>
    <scroll-pane ref="scrollPane" class="tags-view-wrapper">
      <router-link
        v-for="tag in visitedViews"
        ref="tag"
        :key="tag.path"
        :class="isActive(tag) ? 'active' : ''"
        :to="{ path: tag.path, query: tag.query, fullPath: tag.fullPath }"
        tag="span"
        class="tags-view-item"
        @click.middle.native="closeSelectedTag(tag)"
        @contextmenu.prevent.native="openMenu(tag, $event)"
      >
        <svg-icon v-if="showTagsIcon && tag.meta && tag.meta.icon" :icon-class="tag.meta.icon" class="tag-icon" />
        <span class="tag-title">{{ tag.title }}</span>
        <span v-if="!tag.meta.affix" class="el-icon-close" @click.prevent.stop="closeSelectedTag(tag)" />
      </router-link>
    </scroll-pane>
    <div class="tags-actions">
      <div class="tags-action-btn" title="向右滚动" @click="scrollTags(220)">
        <i class="el-icon-arrow-right" />
      </div>
      <el-dropdown trigger="click" @command="handleActionCommand">
        <div class="tags-action-btn" title="页签操作">
          <i class="el-icon-arrow-down" />
        </div>
        <el-dropdown-menu slot="dropdown">
          <el-dropdown-item command="refresh" icon="el-icon-refresh-right">刷新当前</el-dropdown-item>
          <el-dropdown-item command="closeCurrent" :disabled="isCurrentAffix" icon="el-icon-close">关闭当前</el-dropdown-item>
          <el-dropdown-item command="closeOthers" icon="el-icon-circle-close">关闭其他</el-dropdown-item>
          <el-dropdown-item command="closeAll" icon="el-icon-folder-delete">关闭全部</el-dropdown-item>
        </el-dropdown-menu>
      </el-dropdown>
      <div class="tags-action-btn tags-refresh-btn" title="刷新当前页" @click="refreshCurrentTag">
        <i class="el-icon-refresh-right" />
        <span>刷新</span>
      </div>
    </div>
    <ul v-show="visible" :style="{ left: left + 'px', top: top + 'px' }" class="contextmenu">
      <li @click="refreshSelectedTag(selectedTag)">
        <i class="el-icon-refresh-right" />
        <span>刷新页面</span>
      </li>
      <li v-if="!(selectedTag.meta && selectedTag.meta.affix)" @click="closeSelectedTag(selectedTag)">
        <i class="el-icon-close" />
        <span>关闭当前</span>
      </li>
      <li @click="closeOthersTags">
        <i class="el-icon-circle-close" />
        <span>关闭其他</span>
      </li>
      <li @click="closeAllTags(selectedTag)">
        <i class="el-icon-folder-delete" />
        <span>关闭全部</span>
      </li>
    </ul>
  </div>
</template>

<script>
import ScrollPane from './ScrollPane'
import path from 'path'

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
      return this.$store.state.tagsView.visitedViews
    },
    routes() {
      return this.$store.state.permission.routers
    },
    showTagsIcon() {
      return this.$store.state.settings.tagsIcon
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
  beforeDestroy() {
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
          const tagPath = path.resolve(basePath, route.path)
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
      for (const tag of affixTags) {
        // Must have tag name
        if (tag.name) {
          this.$store.dispatch('tagsView/addVisitedView', tag)
        }
      }
    },
    addTags() {
      const { name } = this.$route
      if (name) {
        this.$store.dispatch('tagsView/addView', this.$route)
      }
      return false
    },
    moveToCurrentTag() {
      const tags = this.$refs.tag
      this.$nextTick(() => {
        for (const tag of tags) {
          if (tag.to.path === this.$route.path) {
            this.$refs.scrollPane.moveToTarget(tag)
            // when query is different then update
            if (tag.to.fullPath !== this.$route.fullPath) {
              this.$store.dispatch('tagsView/updateVisitedView', this.$route)
            }
            break
          }
        }
      })
    },
    refreshSelectedTag(view) {
      this.$store.dispatch('tagsView/delCachedView', view).then(() => {
        const { fullPath } = view
        this.$nextTick(() => {
          this.$router.replace({
            path: '/redirect' + fullPath
          })
        })
      })
    },
    closeSelectedTag(view) {
      this.$store.dispatch('tagsView/delView', view).then(({ visitedViews }) => {
        if (this.isActive(view)) {
          this.toLastView(visitedViews, view)
        }
      })
    },
    closeOthersTags() {
      this.$router.push(this.selectedTag)
      this.$store.dispatch('tagsView/delOthersViews', this.selectedTag).then(() => {
        this.moveToCurrentTag()
      })
    },
    closeAllTags(view) {
      this.$store.dispatch('tagsView/delAllViews').then(({ visitedViews }) => {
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
        // now the default is to redirect to the home page if there is no tags-view,
        // you can adjust it according to your needs.
        if (view.name === 'Dashboard') {
          // to reload home page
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

      &:hover:not(.active) {
        background-color: #eef2f6;
        color: #1f2937;
      }

      // ELADMIN 专属：纯白轻悬浮卡片页签 + 主题色图标
      &.active {
        background-color: #ffffff;
        color: #111827;
        font-weight: 500;
        border-color: #e2e8f0;
        box-shadow: 0 1px 3px rgba(15, 23, 42, 0.06);

        .tag-icon {
          color: var(--theme-color, #1677ff);
        }

        .el-icon-close {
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

      i {
        font-size: 14px;
        color: #64748b;
        transition: color 0.15s ease;
      }

      &:hover {
        background: #f3f6fa;
        color: var(--theme-color, #1677ff);

        i {
          color: var(--theme-color, #1677ff);
        }
      }
    }
  }
}
</style>

<style lang="scss">
.tags-view-wrapper {
  .tags-view-item {
    .el-icon-close {
      width: 15px;
      height: 15px;
      line-height: 15px;
      margin-left: 6px;
      border-radius: 50%;
      text-align: center;
      color: #9ca3af;
      transition: all 0.2s ease;

      &:before {
        transform: scale(0.75);
        display: inline-block;
      }

      &:hover {
        background-color: #d1d5db;
        color: #ffffff;
      }
    }
  }
}
</style>

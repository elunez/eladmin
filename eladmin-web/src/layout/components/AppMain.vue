<template>
  <section class="app-main" :class="{ 'has-footer': settingsStore.showFooter }">
    <div class="app-main-content">
      <router-view v-slot="{ Component, route }">
        <transition name="fade-transform" mode="out-in">
          <keep-alive :include="cachedViews">
            <component :is="Component" :key="route.path" />
          </keep-alive>
        </transition>
      </router-view>
    </div>
    <el-backtop target=".app-main-content" :bottom="48" :right="32">
      <el-icon><CaretTop /></el-icon>
    </el-backtop>
    <div v-if="settingsStore.showFooter" id="el-main-footer">
      <span v-html="settingsStore.footerTxt" />
      <span v-if="settingsStore.caseNumber"> · </span>
      <a href="https://beian.miit.gov.cn/#/Integrated/index" target="_blank">{{ settingsStore.caseNumber }}</a>
    </div>
  </section>
</template>

<script>
import { useSettingsStore, useTagsViewStore } from '@/store'

export default {
  name: 'AppMain',
  computed: {
    settingsStore() {
      return useSettingsStore()
    },
    cachedViews() {
      return useTagsViewStore().cachedViews
    }
  }
}
</script>

<style lang="scss" scoped>
.app-main {
  /* 50= navbar  50  */
  min-height: calc(100vh - 50px);
  width: 100%;
  position: relative;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.app-main-content {
  flex: 1;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
}

.fixed-header + .app-main {
  padding-top: 50px;
  height: 100vh;
  overflow: hidden;

  .app-main-content {
    overflow-y: auto;
    overflow-x: hidden;
    // 预留纵向滚动条槽位，避免入场动画中途数据撑开页面时触发 -6px 宽度跳变与表格重排
    scrollbar-gutter: stable;
  }
}

.hasTagsView {
  .app-main {
    /* 88 = navbar + tags-view = 50 + 38 */
    min-height: calc(100vh - 88px);
  }

  .fixed-header + .app-main {
    padding-top: 88px;
    height: 100vh;
  }
}
</style>

<style lang="scss">
.el-popup-parent--hidden {
  .fixed-header {
    padding-right: 15px;
  }
}
</style>

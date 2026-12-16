<template>
  <section class="app-main" :class="{ 'has-footer': $store.state.settings.showFooter }">
    <div class="app-main-content">
      <transition name="fade-transform" mode="out-in">
        <keep-alive :include="cachedViews">
          <router-view :key="key" />
        </keep-alive>
      </transition>
    </div>
    <el-backtop target=".app-main-content" :bottom="48" :right="32"><i class="el-icon-caret-top" /></el-backtop>
    <div v-if="$store.state.settings.showFooter" id="el-main-footer">
      <span v-html="$store.state.settings.footerTxt" />
      <span v-if="$store.state.settings.caseNumber"> · </span>
      <a href="https://beian.miit.gov.cn/#/Integrated/index" target="_blank">{{ $store.state.settings.caseNumber }}</a>
    </div>
  </section>
</template>

<script>
export default {
  name: 'AppMain',
  computed: {
    cachedViews() {
      return this.$store.state.tagsView.cachedViews
    },
    key() {
      return this.$route.path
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
    // 预留纵向滚动条槽位，避免切页入场期间内容撑出滚动条导致横向 6px 抖动与表格重排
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
// fix css style bug in open el-dialog
.el-popup-parent--hidden {
  .fixed-header {
    padding-right: 15px;
  }
}
</style>

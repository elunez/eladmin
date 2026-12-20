<template>
  <el-config-provider :locale="zhCn" :size="elementSize">
    <router-view />
  </el-config-provider>
</template>

<script>
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { useAppStore, useSettingsStore } from '@/store'

export default {
  name: 'App',
  data() {
    return {
      zhCn
    }
  },
  computed: {
    appStore() {
      return useAppStore()
    },
    settingsStore() {
      return useSettingsStore()
    },
    siteTitle() {
      return this.settingsStore.title
    },
    elementSize() {
      const s = this.appStore.size
      if (s === 'large' || s === 'default' || s === 'small') return s
      return 'default'
    }
  },
  watch: {
    elementSize: {
      handler(size) {
        if (typeof document !== 'undefined') {
          document.documentElement.dataset.size = size
        }
      },
      immediate: true
    },
    siteTitle(title) {
      const pageTitle = this.$route && this.$route.meta && this.$route.meta.title
      const suffix = title || 'ELADMIN'
      document.title = pageTitle ? `${pageTitle} - ${suffix}` : suffix
    }
  },
  created() {
    this.settingsStore.loadSiteConfig()
  }
}
</script>

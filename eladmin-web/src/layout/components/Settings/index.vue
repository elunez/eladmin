<template>
  <div class="drawer-container">
    <div class="drawer-header">
      <h3 class="drawer-title">界面风格设置</h3>
      <i class="el-icon-close drawer-close-btn" title="关闭" @click="closeDrawer" />
    </div>

    <div class="drawer-body">
      <div class="setting-block">
        <div class="setting-subtitle">侧边栏主题</div>
        <div class="side-theme-group">
          <div
            class="side-theme-card"
            :class="{ active: sideTheme === 'theme-dark' }"
            @click="sideTheme = 'theme-dark'"
          >
            <div class="theme-thumb thumb-dark">
              <span class="thumb-side" />
              <span class="thumb-body">
                <span class="thumb-header" />
              </span>
            </div>
            <span class="theme-label">深色侧栏</span>
            <i v-if="sideTheme === 'theme-dark'" class="el-icon-check theme-check" />
          </div>
          <div
            class="side-theme-card"
            :class="{ active: sideTheme === 'theme-light' }"
            @click="sideTheme = 'theme-light'"
          >
            <div class="theme-thumb thumb-light">
              <span class="thumb-side" />
              <span class="thumb-body">
                <span class="thumb-header" />
              </span>
            </div>
            <span class="theme-label">浅色侧栏</span>
            <i v-if="sideTheme === 'theme-light'" class="el-icon-check theme-check" />
          </div>
        </div>
      </div>

      <div class="setting-block">
        <div class="setting-subtitle">主题颜色</div>
        <div class="color-preset-row">
          <span
            v-for="color in presetColors"
            :key="color"
            class="color-dot"
            :style="{ backgroundColor: color }"
            @click="themeChange(color)"
          >
            <i v-if="currentTheme.toLowerCase() === color.toLowerCase()" class="el-icon-check" />
          </span>
          <theme-picker class="custom-picker" @change="themeChange" />
        </div>
      </div>

      <el-divider />

      <div class="setting-subtitle">界面显示</div>

      <div class="drawer-item">
        <span>多页签栏</span>
        <el-switch v-model="tagsView" class="drawer-switch" />
      </div>

      <div class="drawer-item" :class="{ 'is-disabled': !tagsView }">
        <span>页签图标</span>
        <el-switch v-model="tagsIcon" :disabled="!tagsView" class="drawer-switch" />
      </div>

      <div class="drawer-item">
        <span>固定头部</span>
        <el-switch v-model="fixedHeader" class="drawer-switch" />
      </div>

      <div class="drawer-item">
        <span>侧栏 Logo</span>
        <el-switch v-model="sidebarLogo" class="drawer-switch" />
      </div>

      <div class="drawer-item">
        <span>底部版权</span>
        <el-switch v-model="showFooter" class="drawer-switch" />
      </div>
    </div>

    <div class="drawer-footer">
      <el-button size="small" icon="el-icon-refresh-left" class="reset-btn" @click="resetAll">
        恢复默认设置
      </el-button>
    </div>
  </div>
</template>

<script>
import ThemePicker from '@/components/ThemePicker'

/**
 * 右侧系统主题与界面布局偏好设置面板
 */
export default {
  components: { ThemePicker },
  data() {
    return {
      presetColors: ['#2563eb', '#0d9488', '#1677ff', '#4f46e5', '#18a058', '#7c3aed', '#ea580c']
    }
  },
  computed: {
    currentTheme() {
      return this.$store.state.settings.theme || '#1677ff'
    },
    sideTheme: {
      get() {
        return this.$store.state.settings.sideTheme
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'sideTheme',
          value: val
        })
      }
    },
    fixedHeader: {
      get() {
        return this.$store.state.settings.fixedHeader
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'fixedHeader',
          value: val
        })
      }
    },
    tagsView: {
      get() {
        return this.$store.state.settings.tagsView
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'tagsView',
          value: val
        })
      }
    },
    tagsIcon: {
      get() {
        return this.$store.state.settings.tagsIcon
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'tagsIcon',
          value: val
        })
      }
    },
    sidebarLogo: {
      get() {
        return this.$store.state.settings.sidebarLogo
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'sidebarLogo',
          value: val
        })
      }
    },
    showFooter: {
      get() {
        return this.$store.state.settings.showFooter
      },
      set(val) {
        this.$store.dispatch('settings/changeSetting', {
          key: 'showFooter',
          value: val
        })
      }
    }
  },
  methods: {
    themeChange(val) {
      this.$store.dispatch('settings/changeSetting', {
        key: 'theme',
        value: val
      })
    },
    closeDrawer() {
      this.$store.dispatch('settings/changeSetting', {
        key: 'showSettings',
        value: false
      })
    },
    resetAll() {
      this.$store.dispatch('settings/resetSettings')
      this.$message.success('已恢复默认界面设置')
    }
  }
}
</script>

<style lang="scss" scoped>
.drawer-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
  font-size: 13.5px;
  line-height: 1.5;
  word-wrap: break-word;

  .drawer-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 16px 20px;
    border-bottom: 1px solid #f0f2f5;
    flex-shrink: 0;
  }

  .drawer-title {
    margin: 0;
    color: #1f2937;
    font-size: 15px;
    font-weight: 600;
  }

  .drawer-close-btn {
    width: 28px;
    height: 28px;
    border-radius: 6px;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    color: #6b7280;
    font-size: 15px;
    cursor: pointer;
    transition: background-color 0.2s ease, color 0.2s ease;

    &:hover {
      background-color: #f3f6fa;
      color: #1f2937;
    }
  }

  .drawer-body {
    flex: 1;
    overflow-y: auto;
    padding: 18px 20px;
  }

  .drawer-footer {
    padding: 14px 20px;
    border-top: 1px solid #f0f2f5;
    flex-shrink: 0;

    .reset-btn {
      width: 100%;
    }
  }

  .setting-block {
    margin-bottom: 18px;
  }

  .setting-subtitle {
    font-size: 12.5px;
    font-weight: 500;
    color: #6b7280;
    margin-bottom: 10px;
  }

  .side-theme-group {
    display: flex;
    gap: 12px;
  }

  .side-theme-card {
    position: relative;
    flex: 1;
    cursor: pointer;
    text-align: center;
    padding: 8px;
    border-radius: 8px;
    border: 1.5px solid #e5e7eb;
    transition: border-color 0.2s ease, background-color 0.2s ease;

    &:hover {
      border-color: #cbd5e1;
    }

    &.active {
      border-color: var(--theme-color, #1677ff);
      background-color: var(--theme-color-light, #f0f7ff);
    }

    .theme-thumb {
      display: flex;
      height: 40px;
      border-radius: 4px;
      overflow: hidden;
      border: 1px solid #e5e7eb;
      margin-bottom: 6px;

      .thumb-side {
        width: 28%;
        height: 100%;
      }

      .thumb-body {
        flex: 1;
        background: #f5f7fa;
        display: flex;
        flex-direction: column;
      }

      .thumb-header {
        height: 10px;
        background: #ffffff;
        border-bottom: 1px solid #ebeef5;
      }

      &.thumb-dark .thumb-side {
        background: #243042;
      }

      &.thumb-light .thumb-side {
        background: #ffffff;
        border-right: 1px solid #ebeef5;
      }
    }

    .theme-label {
      font-size: 12px;
      color: #374151;
    }

    .theme-check {
      position: absolute;
      top: 4px;
      right: 4px;
      width: 16px;
      height: 16px;
      line-height: 16px;
      border-radius: 50%;
      background: var(--theme-color, #1677ff);
      color: #ffffff;
      font-size: 10px;
    }
  }

  .color-preset-row {
    display: flex;
    align-items: center;
    flex-wrap: wrap;
    gap: 8px;

    .color-dot {
      width: 22px;
      height: 22px;
      border-radius: 50%;
      cursor: pointer;
      display: inline-flex;
      align-items: center;
      justify-content: center;
      color: #ffffff;
      font-size: 12px;
      transition: transform 0.15s ease;

      &:hover {
        transform: scale(1.1);
      }
    }

    .custom-picker {
      height: 24px;
    }
  }

  .drawer-item {
    display: flex;
    align-items: center;
    justify-content: space-between;
    color: #374151;
    font-size: 13.5px;
    padding: 10px 0;

    &.is-disabled {
      color: #9ca3af;
    }
  }
}
</style>

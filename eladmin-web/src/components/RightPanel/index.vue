<template>
  <teleport to="body">
    <div ref="rightPanel" :class="{ show }" class="rightPanel-container">
      <div class="rightPanel-background" @click="handleMaskClick" />
      <div class="rightPanel">
        <div class="rightPanel-items">
          <slot />
        </div>
      </div>
    </div>
  </teleport>
</template>

<script>
import { addClass, removeClass } from '@/utils'
import { useSettingsStore } from '@/store'

/**
 * 右侧全局抽屉面板（用于系统主题与布局设置）
 */
export default {
  name: 'RightPanel',
  props: {
    /** 点击面板外部时是否禁止自动关闭 */
    clickNotClose: {
      default: false,
      type: Boolean
    }
  },
  computed: {
    show: {
      get() {
        return useSettingsStore().showSettings
      },
      set(val) {
        useSettingsStore().changeSetting({
          key: 'showSettings',
          value: val
        })
      }
    }
  },
  watch: {
    show: {
      immediate: true,
      handler(value) {
        if (value) {
          addClass(document.body, 'showRightPanel')
        } else {
          removeClass(document.body, 'showRightPanel')
        }
      }
    }
  },
  beforeUnmount() {
    removeClass(document.body, 'showRightPanel')
  },
  methods: {
    handleMaskClick() {
      if (!this.clickNotClose) {
        this.show = false
      }
    }
  }
}
</script>

<style>
  .showRightPanel {
    overflow: hidden;
    position: relative;
    width: calc(100% - 15px);
  }
</style>

<style lang="scss" scoped>
  .rightPanel-background {
    position: fixed;
    top: 0;
    left: 0;
    opacity: 0;
    transition: opacity .3s cubic-bezier(.7, .3, .1, 1);
    background: rgba(0, 0, 0, .2);
    z-index: -1;
  }

  .rightPanel {
    width: 100%;
    max-width: 288px;
    height: 100vh;
    position: fixed;
    top: 0;
    right: 0;
    box-shadow: -4px 0 24px rgba(15, 23, 42, 0.12);
    transition: all .25s cubic-bezier(.7, .3, .1, 1);
    transform: translate(100%);
    background: #fff;
    z-index: 40000;
  }

  .show {
    transition: all .3s cubic-bezier(.7, .3, .1, 1);

    .rightPanel-background {
      z-index: 20000;
      opacity: 1;
      width: 100%;
      height: 100%;
    }

    .rightPanel {
      transform: translate(0);
    }
  }
</style>

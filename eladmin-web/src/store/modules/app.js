/**
 * 应用布局状态 Store（侧边栏折叠、设备类型、全局组件尺寸）
 */
import { defineStore } from 'pinia'
import Cookies from 'js-cookie'

function normalizeSize(rawSize) {
  if (rawSize === 'large' || rawSize === 'default' || rawSize === 'small') {
    return rawSize
  }
  if (rawSize === 'medium') {
    return 'default'
  }
  return 'default'
}

export function applyDocumentSize(size) {
  const normalized = normalizeSize(size)
  if (typeof document !== 'undefined') {
    document.documentElement.dataset.size = normalized
  }
  return normalized
}

export const useAppStore = defineStore('app', {
  state: () => ({
    sidebar: {
      opened: Cookies.get('sidebarStatus') ? !!+Cookies.get('sidebarStatus') : true,
      withoutAnimation: false
    },
    device: 'desktop',
    size: normalizeSize(Cookies.get('size') || 'default')
  }),
  actions: {
    toggleSideBar() {
      this.sidebar.opened = !this.sidebar.opened
      this.sidebar.withoutAnimation = false
      Cookies.set('sidebarStatus', this.sidebar.opened ? 1 : 0)
    },
    closeSideBar({ withoutAnimation }) {
      Cookies.set('sidebarStatus', 0)
      this.sidebar.opened = false
      this.sidebar.withoutAnimation = withoutAnimation
    },
    toggleDevice(device) {
      this.device = device
    },
    setSize(size) {
      const normalized = applyDocumentSize(size)
      this.size = normalized
      Cookies.set('size', normalized)
    }
  }
})

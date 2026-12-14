/**
 * 系统主题色、CSS 变量动态注入与偏好持久化 Store
 */
import { defineStore } from 'pinia'
import Cookies from 'js-cookie'
import { sanitizeFooterHtml } from '@/utils/sanitizeHtml'
import defaultSettings from '@/settings'
import { getSiteConfig } from '@/api/system/config'

const { title, tagsView, fixedHeader, sidebarLogo, sideTheme, tagsIcon, showFooter, footerTxt, caseNumber } = defaultSettings

const STORAGE_KEY = 'eladmin-layout-settings'
const DEFAULT_THEME = '#1677ff'

function mixColor(hex, targetRgb, weight) {
  if (!hex || typeof hex !== 'string') return ''
  const clean = hex.replace('#', '')
  if (clean.length !== 6) return ''
  const r = Math.round(parseInt(clean.slice(0, 2), 16) * (1 - weight) + targetRgb[0] * weight)
  const g = Math.round(parseInt(clean.slice(2, 4), 16) * (1 - weight) + targetRgb[1] * weight)
  const b = Math.round(parseInt(clean.slice(4, 6), 16) * (1 - weight) + targetRgb[2] * weight)
  const toHex = n => n.toString(16).padStart(2, '0')
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`
}

export function applyThemeCssVars(theme) {
  if (typeof document === 'undefined' || !theme) return
  const root = document.documentElement
  root.style.setProperty('--theme-color', theme)
  // 同步驱动 Element Plus 主色与色阶 CSS 变量
  root.style.setProperty('--el-color-primary', theme)
  const lightLevels = [3, 5, 7, 8, 9]
  lightLevels.forEach(level => {
    const mixed = mixColor(theme, [255, 255, 255], level / 10)
    if (mixed) root.style.setProperty(`--el-color-primary-light-${level}`, mixed)
  })
  const dark2 = mixColor(theme, [0, 0, 0], 0.2)
  if (dark2) root.style.setProperty('--el-color-primary-dark-2', dark2)

  const hover = mixColor(theme, [255, 255, 255], 0.16)
  const active = mixColor(theme, [0, 0, 0], 0.12)
  const light = mixColor(theme, [255, 255, 255], 0.88)
  const border = mixColor(theme, [255, 255, 255], 0.65)
  const darkText = mixColor(theme, [255, 255, 255], 0.28)
  const clean = theme.replace('#', '')
  if (clean.length === 6) {
    const r = parseInt(clean.slice(0, 2), 16)
    const g = parseInt(clean.slice(2, 4), 16)
    const b = parseInt(clean.slice(4, 6), 16)
    root.style.setProperty('--theme-color-dark-bg', `rgba(${r}, ${g}, ${b}, 0.22)`)
    root.style.setProperty('--theme-color-dark-border', `rgba(${r}, ${g}, ${b}, 0.34)`)
    root.style.setProperty('--theme-color-focus', `rgba(${r}, ${g}, ${b}, 0.14)`)
  }
  if (hover) root.style.setProperty('--theme-color-hover', hover)
  if (active) root.style.setProperty('--theme-color-active', active)
  if (light) root.style.setProperty('--theme-color-light', light)
  if (border) root.style.setProperty('--theme-color-border', border)
  if (darkText) root.style.setProperty('--theme-color-dark-text', darkText)
}

function loadSavedSettings() {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw) : {}
  } catch (e) {
    return {}
  }
}

function saveSettings(state) {
  try {
    const payload = {
      theme: state.theme,
      sideTheme: state.sideTheme,
      tagsView: state.tagsView,
      tagsIcon: state.tagsIcon,
      fixedHeader: state.fixedHeader,
      sidebarLogo: state.sidebarLogo,
      showFooter: state.showFooter
    }
    window.localStorage.setItem(STORAGE_KEY, JSON.stringify(payload))
  } catch (e) {
    // 忽略隐私模式等存储受限异常
  }
}

const saved = loadSavedSettings()
const initialTheme = saved.theme || Cookies.get('theme') || DEFAULT_THEME
applyThemeCssVars(initialTheme)

const persistKeys = ['theme', 'sideTheme', 'tagsView', 'tagsIcon', 'fixedHeader', 'sidebarLogo', 'showFooter']

export const useSettingsStore = defineStore('settings', {
  state: () => ({
    title: title || 'ELADMIN',
    theme: initialTheme,
    sideTheme: saved.sideTheme || Cookies.get('sideTheme') || sideTheme || 'theme-dark',
    showSettings: false,
    tagsView: saved.tagsView !== undefined ? saved.tagsView : tagsView,
    tagsIcon: saved.tagsIcon !== undefined ? saved.tagsIcon : (Cookies.get('tagsIcon') === undefined ? tagsIcon : Cookies.get('tagsIcon') === 'true'),
    fixedHeader: saved.fixedHeader !== undefined ? saved.fixedHeader : fixedHeader,
    sidebarLogo: saved.sidebarLogo !== undefined ? saved.sidebarLogo : sidebarLogo,
    showFooter: saved.showFooter !== undefined ? saved.showFooter : showFooter,
    footerTxt: sanitizeFooterHtml(footerTxt),
    caseNumber: caseNumber
  }),
  actions: {
    changeSetting({ key, value }) {
      if (Object.prototype.hasOwnProperty.call(this.$state, key)) {
        this[key] = value
        if (key === 'theme') {
          applyThemeCssVars(value)
          Cookies.set('theme', value, { expires: 365 })
        }
        if (persistKeys.includes(key)) {
          saveSettings(this)
        }
      }
    },
    applySiteConfig(siteConfig) {
      if (!siteConfig || typeof siteConfig !== 'object') {
        return
      }
      if (typeof siteConfig.title === 'string' && siteConfig.title.trim()) {
        this.title = siteConfig.title.trim()
      }
      if (typeof siteConfig.footerTxt === 'string') {
        this.footerTxt = sanitizeFooterHtml(siteConfig.footerTxt)
      }
      if (typeof siteConfig.caseNumber === 'string') {
        this.caseNumber = siteConfig.caseNumber
      }
    },
    resetSettings() {
      this.theme = DEFAULT_THEME
      this.sideTheme = sideTheme || 'theme-dark'
      this.tagsView = tagsView
      this.tagsIcon = tagsIcon
      this.fixedHeader = fixedHeader
      this.sidebarLogo = sidebarLogo
      this.showFooter = showFooter
      applyThemeCssVars(this.theme)
      Cookies.remove('theme')
      Cookies.remove('sideTheme')
      Cookies.remove('tagsIcon')
      try {
        window.localStorage.removeItem(STORAGE_KEY)
      } catch (e) {
        // 忽略存储受限异常
      }
    },
    loadSiteConfig() {
      return getSiteConfig().then(res => {
        this.applySiteConfig(res)
      }).catch(() => {
        // 保留前端默认配置，避免离线或服务启动期影响页面渲染
      })
    }
  }
})

import Cookies from 'js-cookie'
import { useAppStore } from '@/store'

const { body } = document
const WIDTH = 992

export default {
  watch: {
    $route() {
      const appStore = useAppStore()
      if (this.device === 'mobile' && this.sidebar.opened) {
        appStore.closeSideBar({ withoutAnimation: false })
      }
    }
  },
  beforeMount() {
    window.addEventListener('resize', this.$_resizeHandler)
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.$_resizeHandler)
  },
  mounted() {
    const isMobile = this.$_isMobile()
    if (isMobile) {
      const appStore = useAppStore()
      appStore.toggleDevice('mobile')
      appStore.closeSideBar({ withoutAnimation: true })
    }
  },
  methods: {
    $_isMobile() {
      const rect = body.getBoundingClientRect()
      return rect.width - 1 < WIDTH
    },
    $_resizeHandler() {
      if (!document.hidden) {
        const appStore = useAppStore()
        const prevDevice = appStore.device
        const isMobile = this.$_isMobile()
        appStore.toggleDevice(isMobile ? 'mobile' : 'desktop')
        if (isMobile) {
          appStore.closeSideBar({ withoutAnimation: true })
        } else if (prevDevice === 'mobile' && Cookies.get('sidebarStatus') !== '0') {
          appStore.sidebar.opened = true
          appStore.sidebar.withoutAnimation = true
        }
      }
    }
  }
}

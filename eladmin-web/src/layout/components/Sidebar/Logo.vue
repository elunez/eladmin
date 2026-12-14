<template>
  <div class="sidebar-logo-container" :class="[{ collapse }, sideTheme]">
    <transition name="sidebarLogoFade">
      <router-link v-if="collapse" key="collapse" class="sidebar-logo-link" to="/">
        <img v-if="logo" :src="logo" class="sidebar-logo">
        <h1 v-else class="sidebar-title">{{ title }}</h1>
      </router-link>
      <router-link v-else key="expand" class="sidebar-logo-link" to="/">
        <img v-if="logo" :src="logo" class="sidebar-logo">
        <h1 class="sidebar-title">{{ title }}</h1>
      </router-link>
    </transition>
  </div>
</template>

<script>
import Logo from '@/assets/images/logo.png'
import { useSettingsStore } from '@/store'

export default {
  name: 'SidebarLogo',
  props: {
    collapse: {
      type: Boolean,
      required: true
    },
    sideTheme: {
      type: String,
      default: 'theme-dark'
    }
  },
  data() {
    return {
      logo: Logo
    }
  },
  computed: {
    title() {
      return useSettingsStore().title || 'ELADMIN'
    }
  }
}
</script>

<style lang="scss" scoped>
.sidebarLogoFade-enter-active {
  transition: opacity 0.8s;
}

.sidebarLogoFade-enter-from,
.sidebarLogoFade-leave-to {
  opacity: 0;
}

.sidebar-logo-container {
  position: relative;
  width: 100%;
  height: 50px;
  line-height: 50px;
  text-align: center;
  overflow: hidden;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);

  & .sidebar-logo-link {
    display: flex !important;
    align-items: center;
    justify-content: center;
    gap: 10px;
    height: 100%;
    width: 100%;

    & .sidebar-logo {
      display: block;
      width: 28px;
      height: 28px;
      border-radius: 6px;
      object-fit: contain;
      flex-shrink: 0;
    }

    & .sidebar-title {
      display: inline-block;
      margin: 0;
      color: #f8fafc;
      font-weight: 600;
      line-height: 1;
      font-size: 15px;
      letter-spacing: 0.3px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }
  }

  &.theme-light {
    border-bottom-color: #ebeef5;

    .sidebar-title {
      color: #1f2937;
    }
  }

  &.collapse {
    .sidebar-logo-link {
      gap: 0;
    }
  }
}
</style>

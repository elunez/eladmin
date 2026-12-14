<template>
  <el-color-picker
    v-model="theme"
    :predefine="['#2563eb', '#0d9488', '#1677ff', '#4f46e5', '#18a058', '#7c3aed', '#ea580c']"
    class="theme-picker"
    popper-class="theme-picker-dropdown"
    @change="handleChange"
  />
</template>

<script>
import { useSettingsStore } from '@/store'

export default {
  name: 'ThemePicker',
  emits: ['change'],
  data() {
    return {
      theme: ''
    }
  },
  computed: {
    defaultTheme() {
      return useSettingsStore().theme
    }
  },
  watch: {
    defaultTheme: {
      handler(val) {
        this.theme = val
      },
      immediate: true
    }
  },
  methods: {
    handleChange(val) {
      if (typeof val === 'string' && val) {
        this.$emit('change', val)
      }
    }
  }
}
</script>

<style>
.theme-message,
.theme-picker-dropdown {
  z-index: 99999 !important;
}

.theme-picker .el-color-picker__trigger {
  height: 24px !important;
  width: 24px !important;
  padding: 2px;
  border-radius: 50%;
}

.theme-picker .el-color-picker__color,
.theme-picker .el-color-picker__color-inner {
  border-radius: 50%;
}

.theme-picker-dropdown .el-color-dropdown__link-btn {
  display: none;
}
</style>

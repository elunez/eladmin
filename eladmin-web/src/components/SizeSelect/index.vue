<template>
  <div class="size-select-wrapper">
    <el-tooltip
      content="组件尺寸"
      effect="dark"
      placement="bottom"
      :disabled="dropdownVisible"
    >
      <div class="size-select-tooltip-anchor">
        <el-dropdown
          trigger="click"
          class="size-select-dropdown"
          @command="handleSetSize"
          @visible-change="handleVisibleChange"
        >
          <div class="size-select-trigger">
            <svg-icon class-name="size-icon" icon-class="size" />
          </div>
          <template #dropdown>
            <el-dropdown-menu>
              <el-dropdown-item
                v-for="item of sizeOptions"
                :key="item.value"
                :disabled="size === item.value"
                :command="item.value"
              >
                {{ item.label }}
              </el-dropdown-item>
            </el-dropdown-menu>
          </template>
        </el-dropdown>
      </div>
    </el-tooltip>
  </div>
</template>

<script>
import { useAppStore, useTagsViewStore } from '@/store'

export default {
  data() {
    return {
      dropdownVisible: false,
      sizeOptions: [
        { label: '宽松', value: 'large' },
        { label: '标准', value: 'default' },
        { label: '紧凑', value: 'small' }
      ]
    }
  },
  computed: {
    size() {
      return useAppStore().size
    }
  },
  methods: {
    handleVisibleChange(visible) {
      this.dropdownVisible = visible
    },
    handleSetSize(size) {
      useAppStore().setSize(size)
      this.refreshView()
      this.$message({
        message: '布局设置成功',
        type: 'success'
      })
    },
    refreshView() {
      useTagsViewStore().delAllCachedViews()
      const { fullPath } = this.$route
      // 连续快速切换时避免重复拼接 /redirect 前缀
      const targetPath = fullPath.startsWith('/redirect/')
        ? fullPath.slice('/redirect'.length)
        : fullPath
      this.$nextTick(() => {
        this.$router.replace({
          path: '/redirect' + targetPath
        })
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.size-select-wrapper {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0 !important;
}

.size-select-tooltip-anchor,
.size-select-dropdown,
.size-select-trigger {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  line-height: 1;
  color: inherit;
  cursor: pointer;
}

.size-select-trigger:focus {
  outline: none;
}
</style>

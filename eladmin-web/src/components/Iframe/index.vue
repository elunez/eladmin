<template>
  <div v-loading="loading" :style="'height:' + height">
    <iframe :src="src" frameborder="no" style="width: 100%;height: 100%" scrolling="auto" @load="loading = false" />
  </div>
</template>
<script>
/**
 * 通用自适应高度内嵌 Iframe 容器组件
 */
export default {
  props: {
    src: {
      type: String,
      required: true
    }
  },
  data() {
    return {
      height: document.documentElement.clientHeight - (84 + 22) + 'px;',
      loading: true
    }
  },
  mounted() {
    window.addEventListener('resize', this.handleResize)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.handleResize)
  },
  methods: {
    handleResize() {
      this.height = document.documentElement.clientHeight - (84 + 22) + 'px;'
    }
  }
}
</script>

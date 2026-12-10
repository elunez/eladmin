<template>
  <div ref="chartEl" class="base-chart" :style="{ width: width, height: height }" />
</template>

<script>
import echarts from 'echarts'
import { debounce } from '@/utils'

export default {
  name: 'BaseChart',
  props: {
    option: {
      type: Object,
      required: true
    },
    width: {
      type: String,
      default: '100%'
    },
    height: {
      type: String,
      default: '320px'
    },
    loading: {
      type: Boolean,
      default: false
    }
  },
  data() {
    return {
      chart: null,
      resizeObserver: null,
      resizeHandler: null
    }
  },
  watch: {
    option: {
      deep: true,
      handler(val) {
        if (this.chart && val) {
          this.chart.setOption(val, true)
        }
      }
    },
    loading(val) {
      if (!this.chart) return
      if (val) {
        this.chart.showLoading({
          text: '加载中...',
          color: '#2563eb',
          textColor: '#64748b',
          maskColor: 'rgba(255, 255, 255, 0.72)'
        })
      } else {
        this.chart.hideLoading()
      }
    }
  },
  mounted() {
    this.$nextTick(() => {
      this.initChart()
    })
  },
  activated() {
    this.$nextTick(() => {
      this.handleResize()
    })
  },
  beforeDestroy() {
    if (this.resizeObserver) {
      this.resizeObserver.disconnect()
      this.resizeObserver = null
    }
    if (this.resizeHandler) {
      window.removeEventListener('resize', this.resizeHandler)
      this.resizeHandler = null
    }
    if (this.chart) {
      this.chart.dispose()
      this.chart = null
    }
  },
  methods: {
    initChart() {
      const el = this.$refs.chartEl
      if (!el) return
      this.chart = echarts.init(el)
      if (this.option) {
        this.chart.setOption(this.option, true)
      }
      this.resizeHandler = debounce(() => {
        this.handleResize()
      }, 80)
      window.addEventListener('resize', this.resizeHandler)
      if (typeof ResizeObserver !== 'undefined') {
        this.resizeObserver = new ResizeObserver(this.resizeHandler)
        this.resizeObserver.observe(el)
      }
    },
    handleResize() {
      const el = this.$refs.chartEl
      if (this.chart && el && el.offsetWidth > 0 && el.offsetHeight > 0) {
        this.chart.resize()
      }
    }
  }
}
</script>

<style scoped>
.base-chart {
  min-width: 0;
}
</style>

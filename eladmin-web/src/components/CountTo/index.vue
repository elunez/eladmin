<template>
  <span>{{ displayValue }}</span>
</template>

<script>
/**
 * 轻量数字滚动递增组件（替代无 Vue 3 版本的 vue-count-to）
 */
export default {
  name: 'CountTo',
  props: {
    startVal: {
      type: Number,
      default: 0
    },
    endVal: {
      type: Number,
      default: 0
    },
    duration: {
      type: Number,
      default: 1000
    },
    decimals: {
      type: Number,
      default: 0
    },
    separator: {
      type: String,
      default: ','
    },
    prefix: {
      type: String,
      default: ''
    },
    suffix: {
      type: String,
      default: ''
    }
  },
  data() {
    return {
      currentVal: this.startVal,
      rafId: null
    }
  },
  computed: {
    displayValue() {
      const fixed = Number(this.currentVal).toFixed(this.decimals)
      const parts = fixed.split('.')
      let intPart = parts[0]
      if (this.separator) {
        intPart = intPart.replace(/\B(?=(\d{3})+(?!\d))/g, this.separator)
      }
      const decPart = parts.length > 1 ? '.' + parts[1] : ''
      return `${this.prefix}${intPart}${decPart}${this.suffix}`
    }
  },
  watch: {
    endVal() {
      this.start()
    },
    startVal() {
      this.start()
    }
  },
  mounted() {
    this.start()
  },
  beforeUnmount() {
    this.cancel()
  },
  methods: {
    cancel() {
      if (this.rafId !== null) {
        cancelAnimationFrame(this.rafId)
        this.rafId = null
      }
    },
    start() {
      this.cancel()
      const from = Number(this.startVal) || 0
      const to = Number(this.endVal) || 0
      const dur = Math.max(0, Number(this.duration) || 0)
      if (dur === 0 || from === to) {
        this.currentVal = to
        return
      }
      const startTime = performance.now()
      const step = now => {
        const progress = Math.min((now - startTime) / dur, 1)
        // easeOutCubic
        const eased = 1 - Math.pow(1 - progress, 3)
        this.currentVal = from + (to - from) * eased
        if (progress < 1) {
          this.rafId = requestAnimationFrame(step)
        } else {
          this.currentVal = to
          this.rafId = null
        }
      }
      this.rafId = requestAnimationFrame(step)
    }
  }
}
</script>

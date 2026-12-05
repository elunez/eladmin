<template>
  <div ref="scrollContainer" class="scroll-container" @wheel="handleScroll">
    <div class="scroll-content">
      <slot />
    </div>
  </div>
</template>

<script>
const tagAndTagSpacing = 12

export default {
  name: 'ScrollPane',
  computed: {
    scrollWrapper() {
      return this.$refs.scrollContainer
    }
  },
  methods: {
    handleScroll(e) {
      const $scrollWrapper = this.scrollWrapper
      if (!$scrollWrapper) return
      // 触控板横向滑动走浏览器原生惯性滚动；纵向滚轮转换为横向滚动
      if (Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
        e.preventDefault()
        $scrollWrapper.scrollLeft += e.deltaY
      }
    },
    scrollBy(delta) {
      const $scrollWrapper = this.scrollWrapper
      if (!$scrollWrapper) return
      if (typeof $scrollWrapper.scrollBy === 'function') {
        $scrollWrapper.scrollBy({ left: delta, behavior: 'smooth' })
      } else {
        $scrollWrapper.scrollLeft += delta
      }
    },
    scrollToPosition(left) {
      const $scrollWrapper = this.scrollWrapper
      if (!$scrollWrapper) return
      const target = Math.max(0, left)
      if (typeof $scrollWrapper.scrollTo === 'function') {
        $scrollWrapper.scrollTo({ left: target, behavior: 'smooth' })
      } else {
        $scrollWrapper.scrollLeft = target
      }
    },
    moveToTarget(currentTag) {
      const $scrollWrapper = this.scrollWrapper
      if (!$scrollWrapper || !currentTag || !currentTag.$el) return
      const $containerWidth = $scrollWrapper.offsetWidth
      const tagList = this.$parent.$refs.tag || []
      if (!tagList.length) return

      const firstTag = tagList[0]
      const lastTag = tagList[tagList.length - 1]

      if (firstTag === currentTag) {
        this.scrollToPosition(0)
      } else if (lastTag === currentTag) {
        this.scrollToPosition($scrollWrapper.scrollWidth - $containerWidth)
      } else {
        const currentIndex = tagList.findIndex(item => item === currentTag)
        const prevTag = tagList[currentIndex - 1]
        const nextTag = tagList[currentIndex + 1]

        const afterNextTagOffsetLeft = nextTag && nextTag.$el
          ? nextTag.$el.offsetLeft + nextTag.$el.offsetWidth + tagAndTagSpacing
          : currentTag.$el.offsetLeft + currentTag.$el.offsetWidth + tagAndTagSpacing

        const beforePrevTagOffsetLeft = prevTag && prevTag.$el
          ? prevTag.$el.offsetLeft - tagAndTagSpacing
          : currentTag.$el.offsetLeft - tagAndTagSpacing

        if (afterNextTagOffsetLeft > $scrollWrapper.scrollLeft + $containerWidth) {
          this.scrollToPosition(afterNextTagOffsetLeft - $containerWidth)
        } else if (beforePrevTagOffsetLeft < $scrollWrapper.scrollLeft) {
          this.scrollToPosition(beforePrevTagOffsetLeft)
        }
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.scroll-container {
  position: relative;
  width: 100%;
  height: 38px;
  white-space: nowrap;
  overflow-x: auto;
  overflow-y: hidden;
  scrollbar-width: none;
  -ms-overflow-style: none;

  &::-webkit-scrollbar {
    display: none;
  }
}

.scroll-content {
  display: inline-flex;
  align-items: center;
  height: 38px;
  min-width: max-content;
  padding: 0 4px;
}
</style>

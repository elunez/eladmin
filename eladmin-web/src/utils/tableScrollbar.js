// 全局 el-table 横向滚动条吸底与 Windows 鼠标滚轮交互增强
// 自动覆盖全站所有列表（含页面列表、Tab 页、卡片、抽屉、弹窗及代码生成器生成的列表页）

const KNOWN_SCROLL_PORT_CLASSES = [
  'app-main-content',
  'el-drawer__body',
  'el-overlay-dialog',
  'el-dialog__body'
]

const LAYOUT_TRANSITION_PROPS = new Set([
  'width',
  'height',
  'max-height',
  'transform',
  'flex-basis',
  'padding-top',
  'margin-left'
])

const SUPPORTS_OVERFLOW_CLIP =
  typeof CSS !== 'undefined' &&
  typeof CSS.supports === 'function' &&
  CSS.supports('overflow', 'clip')

let initialized = false

function isKnownScrollPort(el) {
  for (let i = 0; i < KNOWN_SCROLL_PORT_CLASSES.length; i++) {
    if (el.classList.contains(KNOWN_SCROLL_PORT_CLASSES[i])) {
      return true
    }
  }
  return false
}

function findTableParts(tableEl) {
  const innerWrapper = tableEl.querySelector(':scope > .el-table__inner-wrapper')
  if (!innerWrapper) return null
  const bodyWrapper = innerWrapper.querySelector(':scope > .el-table__body-wrapper')
  if (!bodyWrapper) return null
  const scrollbarEl = bodyWrapper.querySelector(':scope > .el-scrollbar')
  if (!scrollbarEl) return null
  const wrapEl = scrollbarEl.querySelector(':scope > .el-scrollbar__wrap')
  const viewEl = wrapEl ? wrapEl.querySelector(':scope > .el-scrollbar__view') : null
  const barEl = scrollbarEl.querySelector(':scope > .el-scrollbar__bar.is-horizontal')
  const thumbEl = barEl ? barEl.querySelector(':scope > .el-scrollbar__thumb') : null
  if (!wrapEl || !viewEl || !barEl || !thumbEl) return null
  return {
    tableEl,
    bodyWrapper,
    scrollbarEl,
    wrapEl,
    viewEl,
    barEl,
    thumbEl
  }
}

function detectStickyMode(tableEl) {
  // 浏览器不支持 overflow: clip，或表格带固定高度/最大高度/内部纵向滚动时，走偏移量吸底兜底
  if (
    !SUPPORTS_OVERFLOW_CLIP ||
    tableEl.classList.contains('el-table--scrollable-y') ||
    tableEl.classList.contains('el-table--fluid-height') ||
    Boolean(tableEl.style.height) ||
    Boolean(tableEl.style.maxHeight)
  ) {
    return 'lift'
  }

  let cur = tableEl.parentElement
  while (cur && cur !== document.body && cur !== document.documentElement) {
    const style = window.getComputedStyle(cur)
    const ox = style.overflowX
    const oy = style.overflowY

    if (oy === 'auto' || oy === 'scroll' || oy === 'overlay') {
      if (isKnownScrollPort(cur)) {
        return 'sticky'
      }
      const rect = cur.getBoundingClientRect()
      if (cur.scrollHeight > cur.clientHeight + 1 && rect.bottom <= window.innerHeight + 1) {
        return 'sticky'
      }
      return 'lift'
    }

    // overflow: hidden 会阻断原生 position: sticky（overflow: clip 不会）
    if (oy === 'hidden' || ox === 'hidden' || ox === 'auto' || ox === 'scroll' || ox === 'overlay') {
      return 'lift'
    }

    cur = cur.parentElement
  }

  return 'sticky'
}

function getVisibleVerticalBounds(tableEl) {
  let top = 0
  let bottom = window.innerHeight
  let cur = tableEl.parentElement

  while (cur && cur !== document.body && cur !== document.documentElement) {
    const style = window.getComputedStyle(cur)
    const oy = style.overflowY
    if (oy === 'auto' || oy === 'scroll' || oy === 'overlay' || oy === 'hidden' || oy === 'clip') {
      const rect = cur.getBoundingClientRect()
      if (oy === 'auto' || oy === 'scroll' || oy === 'overlay') {
        const innerTop = rect.top + cur.clientTop
        const innerBottom = innerTop + cur.clientHeight
        if (innerTop > top) top = innerTop
        if (innerBottom < bottom) bottom = innerBottom
      } else {
        if (rect.top > top) top = rect.top
        if (rect.bottom < bottom) bottom = rect.bottom
      }
    }
    cur = cur.parentElement
  }

  return { top, bottom }
}

function hasInnerHorizontalScrollable(target, stopAt) {
  let cur = target
  while (cur && cur !== stopAt) {
    if (cur.tagName === 'TEXTAREA' || cur.tagName === 'INPUT') {
      return true
    }
    const style = window.getComputedStyle(cur)
    if (
      (style.overflowX === 'auto' || style.overflowX === 'scroll') &&
      cur.scrollWidth > cur.clientWidth + 1
    ) {
      return true
    }
    cur = cur.parentElement
  }
  return false
}

function normalizeWheelDelta(delta, deltaMode, pageSize) {
  if (deltaMode === 1) return delta * 32
  if (deltaMode === 2) return delta * (pageSize || 400)
  return delta
}

export function setupTableScrollbar() {
  if (initialized || typeof window === 'undefined' || !document.body) {
    return
  }
  initialized = true

  const tracked = new Map()
  const pendingUpdates = new Set()
  let rafId = 0

  function clearTableState(entry) {
    const { tableEl, barEl } = entry
    if (tableEl.hasAttribute('data-hscroll')) {
      tableEl.removeAttribute('data-hscroll')
    }
    if (tableEl.hasAttribute('data-hscroll-mode')) {
      tableEl.removeAttribute('data-hscroll-mode')
    }
    if (entry.lastLift !== 0) {
      barEl.style.removeProperty('--el-table-hscroll-lift')
      entry.lastLift = 0
    }
    entry.hasOverflow = false
    entry.mode = ''
  }

  function detachTable(tableEl) {
    const entry = tracked.get(tableEl)
    if (!entry) return
    tracked.delete(tableEl)
    pendingUpdates.delete(entry)
    entry.resizeObserver.disconnect()
    entry.mutationObserver.disconnect()
    tableEl.removeEventListener('wheel', entry.onWheel)
    clearTableState(entry)
  }

  function updateTable(entry) {
    const { tableEl, scrollbarEl, wrapEl, barEl, thumbEl } = entry
    if (!tableEl.isConnected) {
      detachTable(tableEl)
      return
    }

    if (wrapEl.clientWidth <= 0 || scrollbarEl.offsetHeight <= 0) {
      clearTableState(entry)
      return
    }

    const thumbWidth = thumbEl.style.width
    const hasThumb = Boolean(thumbWidth && thumbWidth !== '0px' && thumbWidth !== '0%')
    const hasOverflow = wrapEl.scrollWidth > wrapEl.clientWidth && hasThumb
    if (!hasOverflow) {
      clearTableState(entry)
      return
    }

    entry.hasOverflow = true
    const mode = detectStickyMode(tableEl)
    entry.mode = mode

    if (tableEl.getAttribute('data-hscroll') !== 'true') {
      tableEl.setAttribute('data-hscroll', 'true')
    }
    if (tableEl.getAttribute('data-hscroll-mode') !== mode) {
      tableEl.setAttribute('data-hscroll-mode', mode)
    }

    if (mode === 'lift') {
      const bounds = getVisibleVerticalBounds(tableEl)
      const scrollbarRect = scrollbarEl.getBoundingClientRect()
      const barHeight = barEl.offsetHeight || 6
      const overflowBottom = scrollbarRect.bottom - bounds.bottom
      const isBodyVisible =
        scrollbarRect.bottom > bounds.top + barHeight + 4 &&
        scrollbarRect.top < bounds.bottom - barHeight - 4
      const lift = isBodyVisible && overflowBottom > 1
        ? Math.round(Math.min(overflowBottom, Math.max(0, scrollbarRect.height - barHeight - 4)))
        : 0
      if (entry.lastLift !== lift) {
        if (lift > 0) {
          barEl.style.setProperty('--el-table-hscroll-lift', `${lift}px`)
        } else {
          barEl.style.removeProperty('--el-table-hscroll-lift')
        }
        entry.lastLift = lift
      }
    } else if (entry.lastLift !== 0) {
      barEl.style.removeProperty('--el-table-hscroll-lift')
      entry.lastLift = 0
    }
  }

  function flushUpdates() {
    rafId = 0
    const batch = Array.from(pendingUpdates)
    pendingUpdates.clear()
    for (let i = 0; i < batch.length; i++) {
      updateTable(batch[i])
    }
  }

  function scheduleUpdate(entry) {
    pendingUpdates.add(entry)
    if (!rafId) {
      rafId = window.requestAnimationFrame(flushUpdates)
    }
  }

  function scheduleAll() {
    tracked.forEach(entry => {
      pendingUpdates.add(entry)
    })
    if (pendingUpdates.size > 0 && !rafId) {
      rafId = window.requestAnimationFrame(flushUpdates)
    }
  }

  function handleTableWheel(entry, e) {
    if (!entry.hasOverflow) return
    const { tableEl, wrapEl } = entry
    const target = e.target instanceof Element ? e.target : null
    if (target && target.closest('.el-table') !== tableEl) return

    const maxScrollLeft = wrapEl.scrollWidth - wrapEl.clientWidth
    if (maxScrollLeft <= 1) return

    // 1) Shift + 纵向滚轮在未原生转为 deltaX 的环境下转为表格横向滚动
    if (e.shiftKey && e.deltaY !== 0 && e.deltaX === 0) {
      if (target && hasInnerHorizontalScrollable(target, wrapEl)) return
      const delta = normalizeWheelDelta(e.deltaY, e.deltaMode, wrapEl.clientWidth)
      const nextLeft = Math.max(0, Math.min(maxScrollLeft, wrapEl.scrollLeft + delta))
      if (nextLeft !== wrapEl.scrollLeft) {
        wrapEl.scrollLeft = nextLeft
        e.preventDefault()
      }
      return
    }

    // 2) 表头 / 表尾区域支持横向滚轮与 Shift + 滚轮
    const inHeaderOrFooter = target && Boolean(target.closest('.el-table__header-wrapper, .el-table__footer-wrapper'))
    if (inHeaderOrFooter) {
      const rawDelta = Math.abs(e.deltaX) > Math.abs(e.deltaY)
        ? e.deltaX
        : (e.shiftKey ? e.deltaY : 0)
      if (rawDelta !== 0) {
        const delta = normalizeWheelDelta(rawDelta, e.deltaMode, wrapEl.clientWidth)
        const nextLeft = Math.max(0, Math.min(maxScrollLeft, wrapEl.scrollLeft + delta))
        if (nextLeft !== wrapEl.scrollLeft) {
          wrapEl.scrollLeft = nextLeft
          e.preventDefault()
        }
      }
    }
  }

  function attachTable(tableEl, isRetry = false) {
    if (!tableEl || !tableEl.isConnected || tracked.has(tableEl)) {
      return
    }
    const parts = findTableParts(tableEl)
    if (!parts) {
      if (!isRetry) {
        window.requestAnimationFrame(() => attachTable(tableEl, true))
      }
      return
    }

    const entry = {
      ...parts,
      hasOverflow: false,
      mode: '',
      lastLift: 0,
      onWheel: null,
      resizeObserver: null,
      mutationObserver: null
    }

    entry.onWheel = e => handleTableWheel(entry, e)
    tableEl.addEventListener('wheel', entry.onWheel, { passive: false })

    const resizeObserver = new ResizeObserver(() => {
      scheduleUpdate(entry)
    })
    resizeObserver.observe(tableEl)
    resizeObserver.observe(parts.scrollbarEl)
    resizeObserver.observe(parts.wrapEl)
    resizeObserver.observe(parts.viewEl)
    entry.resizeObserver = resizeObserver

    const mutationObserver = new MutationObserver(() => {
      scheduleUpdate(entry)
    })
    mutationObserver.observe(parts.thumbEl, {
      attributes: true,
      attributeFilter: ['style']
    })
    mutationObserver.observe(tableEl, {
      attributes: true,
      attributeFilter: ['class', 'style']
    })
    entry.mutationObserver = mutationObserver

    tracked.set(tableEl, entry)
    scheduleUpdate(entry)
  }

  function scanTables(root) {
    if (!(root instanceof Element)) return
    if (root.classList.contains('el-table')) {
      attachTable(root)
    }
    const tables = root.querySelectorAll('.el-table')
    for (let i = 0; i < tables.length; i++) {
      attachTable(tables[i])
    }
  }

  function cleanupDetached(root) {
    if (!(root instanceof Element)) return
    if (root.classList.contains('el-table') && !root.isConnected) {
      detachTable(root)
    }
    const tables = root.querySelectorAll('.el-table')
    for (let i = 0; i < tables.length; i++) {
      if (!tables[i].isConnected) {
        detachTable(tables[i])
      }
    }
  }

  const domObserver = new MutationObserver(mutations => {
    for (let i = 0; i < mutations.length; i++) {
      const m = mutations[i]
      for (let j = 0; j < m.addedNodes.length; j++) {
        scanTables(m.addedNodes[j])
      }
      for (let j = 0; j < m.removedNodes.length; j++) {
        cleanupDetached(m.removedNodes[j])
      }
    }
  })

  domObserver.observe(document.body, {
    childList: true,
    subtree: true
  })

  window.addEventListener('scroll', e => {
    if (tracked.size === 0) return
    const target = e.target
    const isDocScroll = target === document || target === window || target === document.documentElement || target === document.body
    tracked.forEach(entry => {
      if (entry.mode !== 'lift') return
      if (!isDocScroll && !(target instanceof Element && target.contains(entry.tableEl))) {
        return
      }
      updateTable(entry)
    })
  }, { capture: true, passive: true })

  window.addEventListener('resize', scheduleAll, { passive: true })

  document.addEventListener('transitionend', e => {
    if (tracked.size === 0) return
    if (LAYOUT_TRANSITION_PROPS.has(e.propertyName)) {
      scheduleAll()
    }
  }, { capture: true, passive: true })

  scanTables(document.body)
}

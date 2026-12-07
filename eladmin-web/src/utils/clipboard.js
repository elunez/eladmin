import Vue from 'vue'
import Clipboard from 'clipboard'

/**
 * 剪贴板复制成功提示
 */
function clipboardSuccess() {
  Vue.prototype.$message({
    message: '复制成功',
    type: 'success',
    duration: 1500
  })
}

/**
 * 剪贴板复制失败提示
 */
function clipboardError() {
  Vue.prototype.$message({
    message: '复制失败',
    type: 'error'
  })
}

/**
 * 触发将文本写入系统剪贴板
 *
 * @param {string} text 待复制文本
 * @param {Event} event 触发点击事件对象
 */
export default function handleClipboard(text, event) {
  const clipboard = new Clipboard(event.target, {
    text: () => text
  })
  clipboard.on('success', () => {
    clipboardSuccess()
    clipboard.destroy()
  })
  clipboard.on('error', () => {
    clipboardError()
    clipboard.destroy()
  })
  clipboard.onClick(event)
}

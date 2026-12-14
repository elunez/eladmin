import { ElMessage } from 'element-plus'
import Clipboard from 'clipboard'

function clipboardSuccess() {
  ElMessage({
    message: '复制成功',
    type: 'success',
    duration: 1500
  })
}

function clipboardError() {
  ElMessage({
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

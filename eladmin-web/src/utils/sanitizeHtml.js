/**
 * 富文本 HTML 白名单安全清洗与有效内容校验工具（基于浏览器原生 DOMParser）
 */

const ALLOWED_TAGS = new Set([
  'p', 'br', 'div', 'span', 'strong', 'b', 'em', 'i', 'u', 's', 'del', 'sub', 'sup',
  'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'ul', 'ol', 'li', 'blockquote', 'pre', 'code',
  'hr', 'a', 'img', 'table', 'thead', 'tbody', 'tfoot', 'tr', 'th', 'td', 'colgroup', 'col'
])

const FOOTER_TAGS = new Set(['a', 'br', 'strong', 'b', 'em', 'i'])

const DROP_SUBTREE_TAGS = new Set([
  'script', 'style', 'iframe', 'object', 'embed', 'form', 'input', 'button',
  'textarea', 'select', 'svg', 'math', 'meta', 'link', 'base'
])

const ALLOWED_STYLE_PROPS = new Set([
  'color', 'background-color', 'font-size', 'font-family', 'font-weight', 'font-style',
  'text-align', 'text-decoration', 'line-height', 'text-indent', 'width', 'height',
  'padding-left', 'margin-left'
])

const SAFE_LINK_RE = /^(https?:\/\/|mailto:|\/(?!\/))/i
const SAFE_IMAGE_RE = /^(https?:\/\/|\/(?!\/)|data:image\/(png|jpeg|jpg|gif|webp);base64,)/i
const UNSAFE_STYLE_VALUE_RE = /expression\s*\(|url\s*\(|javascript:|vbscript:|@import/i

function escapeText(text) {
  return String(text)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
}

function sanitizeStyle(rawStyle) {
  if (!rawStyle || UNSAFE_STYLE_VALUE_RE.test(rawStyle)) {
    return ''
  }
  const safeDeclarations = []
  rawStyle.split(';').forEach(item => {
    const colonIdx = item.indexOf(':')
    if (colonIdx <= 0) {
      return
    }
    const prop = item.slice(0, colonIdx).trim().toLowerCase()
    const value = item.slice(colonIdx + 1).trim()
    if (!ALLOWED_STYLE_PROPS.has(prop) || !value || UNSAFE_STYLE_VALUE_RE.test(value)) {
      return
    }
    safeDeclarations.push(`${prop}: ${value}`)
  })
  return safeDeclarations.join('; ')
}

function cleanNode(node, doc, allowedTags, allowStyle) {
  if (!node) {
    return null
  }
  if (node.nodeType === 3) {
    return doc.createTextNode(node.nodeValue || '')
  }
  if (node.nodeType !== 1) {
    return null
  }
  const tag = node.tagName.toLowerCase()
  if (DROP_SUBTREE_TAGS.has(tag)) {
    return null
  }

  const fragment = doc.createDocumentFragment()
  if (!allowedTags.has(tag)) {
    Array.from(node.childNodes).forEach(child => {
      const cleaned = cleanNode(child, doc, allowedTags, allowStyle)
      if (cleaned) {
        fragment.appendChild(cleaned)
      }
    })
    return fragment
  }

  const el = doc.createElement(tag)
  const safeStyle = allowStyle ? sanitizeStyle(node.getAttribute('style')) : ''
  if (safeStyle) {
    el.setAttribute('style', safeStyle)
  }

  if (tag === 'a') {
    const href = (node.getAttribute('href') || '').trim()
    if (SAFE_LINK_RE.test(href)) {
      el.setAttribute('href', href)
      el.setAttribute('target', '_blank')
      el.setAttribute('rel', 'noopener noreferrer')
    }
  } else if (tag === 'img') {
    const src = (node.getAttribute('src') || '').trim()
    if (!SAFE_IMAGE_RE.test(src)) {
      return null
    }
    el.setAttribute('src', src)
    const alt = node.getAttribute('alt')
    if (alt) {
      el.setAttribute('alt', alt)
    }
    const width = node.getAttribute('width')
    if (width && /^\d+(%|px)?$/i.test(width.trim())) {
      el.setAttribute('width', width.trim())
    }
    const height = node.getAttribute('height')
    if (height && /^\d+(%|px)?$/i.test(height.trim())) {
      el.setAttribute('height', height.trim())
    }
  } else if (tag === 'td' || tag === 'th') {
    const colspan = node.getAttribute('colspan')
    if (colspan && /^\d+$/.test(colspan.trim())) {
      el.setAttribute('colspan', colspan.trim())
    }
    const rowspan = node.getAttribute('rowspan')
    if (rowspan && /^\d+$/.test(rowspan.trim())) {
      el.setAttribute('rowspan', rowspan.trim())
    }
  }

  Array.from(node.childNodes).forEach(child => {
    const cleaned = cleanNode(child, doc, allowedTags, allowStyle)
    if (cleaned) {
      el.appendChild(cleaned)
    }
  })
  return el
}

/**
 * 按调用方指定的白名单清洗 HTML，兼容存量纯文本换行渲染。
 */
function sanitizeHtml(raw, allowedTags, allowStyle) {
  if (raw == null || raw === '') {
    return ''
  }
  const text = String(raw)
  if (!/<[a-z][\s\S]*>/i.test(text)) {
    return escapeText(text).replace(/\r?\n/g, '<br>')
  }
  if (typeof DOMParser === 'undefined') {
    return escapeText(text)
  }
  const parser = new DOMParser()
  const doc = parser.parseFromString(text, 'text/html')
  const container = doc.createElement('div')
  Array.from(doc.body.childNodes).forEach(child => {
    const cleaned = cleanNode(child, doc, allowedTags, allowStyle)
    if (cleaned) {
      container.appendChild(cleaned)
    }
  })
  return container.innerHTML
}

/** 清洗通知公告富文本，保留白名单内的排版、链接和图片。 */
export function sanitizeRichHtml(raw) {
  return sanitizeHtml(raw, ALLOWED_TAGS, true)
}

/** 登录页和后台页脚只保留链接与基本文字格式。 */
export function sanitizeFooterHtml(raw) {
  return sanitizeHtml(raw, FOOTER_TAGS, false)
}

/**
 * 判断富文本是否包含可见正文或有效图片
 */
export function hasRichTextContent(raw) {
  if (raw == null || raw === '') {
    return false
  }
  const cleaned = sanitizeRichHtml(raw)
  if (!cleaned) {
    return false
  }
  if (/<img\b/i.test(cleaned)) {
    return true
  }
  if (typeof DOMParser === 'undefined') {
    return cleaned.trim().length > 0
  }
  const parser = new DOMParser()
  const doc = parser.parseFromString(cleaned, 'text/html')
  const plainText = (doc.body.textContent || '').replace(/\u00A0/g, ' ').trim()
  return plainText.length > 0
}

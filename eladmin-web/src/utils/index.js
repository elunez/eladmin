/**
 * 前端通用工具函数（时间格式化、URL 参数解析、对象拷贝合并、防抖、DOM 类名操作、脱敏与文件下载）
 */

const UNSAFE_KEYS = new Set(['__proto__', 'constructor', 'prototype'])

function safeDecodeURIComponent(value) {
  try {
    return decodeURIComponent(value)
  } catch (e) {
    return value
  }
}

/**
 * 将时间戳或日期对象格式化为指定时间字符串
 *
 * @param {(Object|string|number)} time 日期对象、时间戳或日期字符串
 * @param {string} [cFormat] 格式模板，默认 `{y}-{m}-{d} {h}:{i}:{s}`
 * @returns {string|null} 格式化后的日期字符串
 */
export function parseTime(time, cFormat) {
  if (arguments.length === 0) {
    return null
  }
  const format = cFormat || '{y}-{m}-{d} {h}:{i}:{s}'
  let date
  if (typeof time === 'undefined' || time === null || time === 'null') {
    return ''
  } else if (typeof time === 'object') {
    date = time
  } else {
    if ((typeof time === 'string') && (/^[0-9]+$/.test(time))) {
      time = parseInt(time, 10)
    }
    if ((typeof time === 'number') && (time.toString().length === 10)) {
      time = time * 1000
    }
    date = new Date(time)
  }
  const formatObj = {
    y: date.getFullYear(),
    m: date.getMonth() + 1,
    d: date.getDate(),
    h: date.getHours(),
    i: date.getMinutes(),
    s: date.getSeconds(),
    a: date.getDay()
  }
  return format.replace(/{(y|m|d|h|i|s|a)+}/g, (result, key) => {
    let value = formatObj[key]
    if (key === 'a') { return ['日', '一', '二', '三', '四', '五', '六'][value] }
    if (result.length > 0 && value < 10) {
      value = '0' + value
    }
    return value || 0
  })
}

/**
 * 将时间格式化为相对时间文案（如“刚刚”“5分钟前”），超过 2 天或未来时间按指定格式输出
 *
 * @param {(Date|string|number)} time 日期对象或时间戳
 * @param {string} [option] 超过 2 天时的格式化模板
 * @returns {string} 格式化后的时间文案
 */
export function formatTime(time, option) {
  let d
  if (time instanceof Date) {
    d = time
  } else if (typeof time === 'string' && /^\d+$/.test(time)) {
    const ts = time.length === 10 ? parseInt(time, 10) * 1000 : parseInt(time, 10)
    d = new Date(ts)
  } else if (typeof time === 'number') {
    d = new Date(('' + time).length === 10 ? time * 1000 : time)
  } else {
    d = new Date(time)
  }
  if (Number.isNaN(d.getTime())) {
    return ''
  }

  const diff = (Date.now() - d.getTime()) / 1000
  if (diff < 0) {
    return parseTime(d, option)
  }
  if (diff < 30) {
    return '刚刚'
  } else if (diff < 3600) {
    return Math.ceil(diff / 60) + '分钟前'
  } else if (diff < 3600 * 24) {
    return Math.ceil(diff / 3600) + '小时前'
  } else if (diff < 3600 * 24 * 2) {
    return '1天前'
  }
  if (option) {
    return parseTime(d, option)
  }
  return (
    (d.getMonth() + 1) +
    '月' +
    d.getDate() +
    '日' +
    d.getHours() +
    '时' +
    d.getMinutes() +
    '分'
  )
}

/**
 * 解析 URL 中的查询参数为键值对对象（兼容 hash 路由）
 *
 * @param {string} [url] 目标 URL，不传时默认取当前页面地址
 * @returns {Object} 查询参数对象
 */
export function getQueryObject(url) {
  url = url == null ? window.location.href : String(url)
  const qIndex = url.lastIndexOf('?')
  if (qIndex === -1) {
    return {}
  }
  const search = url.substring(qIndex + 1)
  const obj = {}
  const reg = /([^?&=]+)=([^?&=]*)/g
  search.replace(reg, (rs, $1, $2) => {
    const name = safeDecodeURIComponent($1)
    if (!UNSAFE_KEYS.has(name)) {
      obj[name] = String(safeDecodeURIComponent($2))
    }
    return rs
  })
  return obj
}

/**
 * 计算 UTF-8 字符串的字节长度
 *
 * @param {string} str 输入字符串
 * @returns {number} UTF-8 字节长度
 */
export function byteLength(str) {
  if (!str) {
    return 0
  }
  let s = str.length
  for (let i = str.length - 1; i >= 0; i--) {
    const code = str.charCodeAt(i)
    if (code > 0x7f && code <= 0x7ff) s++
    else if (code > 0x7ff && code <= 0xffff) s += 2
    if (code >= 0xDC00 && code <= 0xDFFF) i--
  }
  return s
}

/**
 * 过滤数组中的假值元素，返回新数组
 *
 * @param {Array} actual 原数组
 * @returns {Array} 过滤后的数组
 */
export function cleanArray(actual) {
  if (!Array.isArray(actual)) {
    return []
  }
  const newArray = []
  for (let i = 0; i < actual.length; i++) {
    if (actual[i]) {
      newArray.push(actual[i])
    }
  }
  return newArray
}

/**
 * 将对象序列化为 URL 查询参数字符串
 *
 * @param {Object} json 待序列化对象
 * @returns {string} 查询字符串（不含前导 `?`）
 */
export function param(json) {
  if (!json) return ''
  return cleanArray(
    Object.keys(json).map(key => {
      if (json[key] === undefined) return ''
      return encodeURIComponent(key) + '=' + encodeURIComponent(json[key])
    })
  ).join('&')
}

/**
 * 安全解析 URL 查询字符串为对象，避免特殊字符引发 JSON.parse 异常或原型污染
 *
 * @param {string} url 包含查询参数的 URL
 * @returns {Object} 解析后的键值对象
 */
export function param2Obj(url) {
  if (!url) {
    return {}
  }
  const qIndex = String(url).indexOf('?')
  if (qIndex === -1) {
    return {}
  }
  const search = String(url).slice(qIndex + 1)
  if (!search) {
    return {}
  }
  const obj = {}
  search.split('&').forEach(pair => {
    if (!pair) return
    const eqIndex = pair.indexOf('=')
    const rawKey = eqIndex === -1 ? pair : pair.slice(0, eqIndex)
    const rawVal = eqIndex === -1 ? '' : pair.slice(eqIndex + 1)
    const key = safeDecodeURIComponent(rawKey.replace(/\+/g, ' '))
    if (!key || UNSAFE_KEYS.has(key)) return
    obj[key] = safeDecodeURIComponent(rawVal.replace(/\+/g, ' '))
  })
  return obj
}

/**
 * 提取 HTML 字符串中的纯文本内容（优先通过 DOMParser 解析，避免触发资源加载）
 *
 * @param {string} val HTML 字符串
 * @returns {string} 纯文本内容
 */
export function html2Text(val) {
  if (val == null) {
    return ''
  }
  const str = String(val)
  if (typeof DOMParser !== 'undefined') {
    const doc = new DOMParser().parseFromString(str, 'text/html')
    return (doc.body && doc.body.textContent) || ''
  }
  const div = document.createElement('div')
  div.innerHTML = str
  return div.textContent || div.innerText || ''
}

/**
 * 递归合并两个对象，后者属性覆盖前者（防护 null 与原型污染）
 *
 * @param {Object} target 目标对象
 * @param {(Object|Array)} source 源对象或数组
 * @returns {Object|Array} 合并结果
 */
export function objectMerge(target, source) {
  if (typeof target !== 'object' || target === null) {
    target = {}
  }
  if (Array.isArray(source)) {
    return source.slice()
  }
  if (typeof source !== 'object' || source === null) {
    return target
  }
  Object.keys(source).forEach(property => {
    if (UNSAFE_KEYS.has(property)) {
      return
    }
    const sourceProperty = source[property]
    if (sourceProperty && typeof sourceProperty === 'object') {
      target[property] = objectMerge(target[property], sourceProperty)
    } else {
      target[property] = sourceProperty
    }
  })
  return target
}

/**
 * 切换 DOM 元素的指定 CSS 类名
 *
 * @param {HTMLElement} element 目标元素
 * @param {string} className CSS 类名
 */
export function toggleClass(element, className) {
  if (!element || !className) {
    return
  }
  if (element.classList) {
    element.classList.toggle(className)
    return
  }
  if (hasClass(element, className)) {
    removeClass(element, className)
  } else {
    addClass(element, className)
  }
}

/**
 * 获取常用起止时间点（`'start'` 返回 90 天前时间戳，其余返回今日零点 Date）
 *
 * @param {string} [type] 时间类型
 * @returns {(number|Date)} 时间戳或日期对象
 */
export function getTime(type) {
  if (type === 'start') {
    return new Date().getTime() - 3600 * 1000 * 24 * 90
  } else {
    return new Date(new Date().toDateString())
  }
}

/**
 * 函数防抖封装，高频触发时延迟执行
 *
 * @param {Function} func 目标函数
 * @param {number} wait 等待毫秒数
 * @param {boolean} [immediate] 是否在首次触发时立即执行
 * @returns {Function} 防抖包装后的函数
 */
export function debounce(func, wait, immediate) {
  let timeout, args, context, timestamp, result

  const later = function() {
    const last = +new Date() - timestamp
    if (last < wait && last > 0) {
      timeout = setTimeout(later, wait - last)
    } else {
      timeout = null
      if (!immediate) {
        result = func.apply(context, args)
        if (!timeout) context = args = null
      }
    }
  }

  return function(...callArgs) {
    args = callArgs
    context = this
    timestamp = +new Date()
    const callNow = immediate && !timeout
    if (!timeout) timeout = setTimeout(later, wait)
    if (callNow) {
      result = func.apply(context, args)
      context = args = null
    }
    return result
  }
}

/**
 * 深拷贝对象或数组（兼容 null、原始值、Date、RegExp 及循环引用）
 *
 * @param {*} source 待拷贝数据
 * @param {WeakMap} [hash] 内部循环引用缓存
 * @returns {*} 深拷贝后的副本
 */
export function deepClone(source, hash = new WeakMap()) {
  if (source === null || typeof source !== 'object') {
    return source
  }
  if (source instanceof Date) {
    return new Date(source.getTime())
  }
  if (source instanceof RegExp) {
    return new RegExp(source.source, source.flags)
  }
  if (hash.has(source)) {
    return hash.get(source)
  }
  const targetObj = Array.isArray(source) ? [] : {}
  hash.set(source, targetObj)
  Object.keys(source).forEach(key => {
    targetObj[key] = deepClone(source[key], hash)
  })
  return targetObj
}

/**
 * 数组去重，返回新数组
 *
 * @param {Array} arr 输入数组
 * @returns {Array} 去重后的数组
 */
export function uniqueArr(arr) {
  if (!Array.isArray(arr)) {
    return []
  }
  return Array.from(new Set(arr))
}

/**
 * 生成基于时间戳与随机数的短唯一字符串
 *
 * @returns {string} 唯一字符串标识
 */
export function createUniqueString() {
  const timestamp = +new Date() + ''
  const randomNum = Math.floor((1 + Math.random()) * 65536) + ''
  return (+(randomNum + timestamp)).toString(32)
}

/**
 * 判断 DOM 元素是否包含指定 CSS 类名
 *
 * @param {HTMLElement} ele 目标元素
 * @param {string} cls CSS 类名
 * @returns {boolean} 是否包含
 */
export function hasClass(ele, cls) {
  if (!ele || !cls) return false
  return !!ele.className.match(new RegExp('(\\s|^)' + cls + '(\\s|$)'))
}

/**
 * 为 DOM 元素添加 CSS 类名
 *
 * @param {HTMLElement} ele 目标元素
 * @param {string} cls CSS 类名
 */
export function addClass(ele, cls) {
  if (!ele || !cls) return
  if (!hasClass(ele, cls)) {
    ele.className = (ele.className ? ele.className.trim() + ' ' : '') + cls
  }
}

/**
 * 从 DOM 元素移除指定 CSS 类名
 *
 * @param {HTMLElement} ele 目标元素
 * @param {string} cls CSS 类名
 */
export function removeClass(ele, cls) {
  if (!ele || !cls) return
  if (hasClass(ele, cls)) {
    const reg = new RegExp('(\\s|^)' + cls + '(\\s|$)')
    ele.className = ele.className.replace(reg, ' ').trim()
  }
}

/**
 * 邮箱地址脱敏（保留 `@` 前最多前 3 位，其余以 `*` 替代）
 *
 * @param {string} email 邮箱地址
 * @returns {string} 脱敏后的邮箱
 */
export function regEmail(email) {
  if (email == null) return ''
  const raw = String(email)
  if (raw.indexOf('@') > 0) {
    const str = raw.split('@')
    let mask = ''
    if (str[0].length > 3) {
      mask = '*'.repeat(str[0].length - 3)
    }
    return str[0].slice(0, 3) + mask + '@' + str[1]
  }
  return raw
}

/**
 * 手机号脱敏（隐藏第 4 至第 7 位为 `****`）
 *
 * @param {string} mobile 手机号码
 * @returns {string} 脱敏后的手机号
 */
export function regMobile(mobile) {
  if (mobile == null) return ''
  const raw = String(mobile)
  if (raw.length > 7) {
    return raw.slice(0, 3) + '****' + raw.slice(7)
  }
  return raw
}

/**
 * 将后端返回的二进制 Blob/ArrayBuffer 触发浏览器下载，并延迟释放 ObjectURL 防止内存泄漏
 *
 * @param {Blob|ArrayBuffer} obj 文件二进制数据
 * @param {string} name 导出文件名（不含后缀）
 * @param {string} suffix 文件扩展名
 */
export function downloadFile(obj, name, suffix) {
  const url = window.URL.createObjectURL(new Blob([obj]))
  const link = document.createElement('a')
  link.style.display = 'none'
  link.href = url
  const fileName = parseTime(new Date()) + '-' + name + '.' + suffix
  link.setAttribute('download', fileName)
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  setTimeout(() => {
    window.URL.revokeObjectURL(url)
  }, 1000)
}

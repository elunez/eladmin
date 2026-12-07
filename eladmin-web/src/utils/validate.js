/**
 * 常用表单与路径校验工具函数集合
 */

/**
 * 判断路径是否为外部链接
 *
 * @param {string} path 路由或链接地址
 * @returns {boolean} 是否为外链
 */
export function isExternal(path) {
  return /^(https?:|mailto:|tel:)/.test(path)
}

/**
 * 校验标准 URL 格式（支持 http/https/ftp）
 *
 * @param {string} url 链接地址
 * @returns {boolean} 是否合法
 */
export function validURL(url) {
  const reg = /^(https?|ftp):\/\/([a-zA-Z0-9.-]+(:[a-zA-Z0-9.&%$-]+)*@)*((25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9][0-9]?)(\.(25[0-5]|2[0-4][0-9]|1[0-9]{2}|[1-9]?[0-9])){3}|([a-zA-Z0-9-]+\.)*[a-zA-Z0-9-]+\.(com|edu|gov|int|mil|net|org|biz|arpa|info|name|pro|aero|coop|museum|[a-zA-Z]{2}))(:[0-9]+)*(\/($|[a-zA-Z0-9.,?'\\+&%$#=~_-]+))*$/
  return reg.test(url)
}

/**
 * 校验字符串是否全部由小写字母组成
 *
 * @param {string} str 待校验字符串
 * @returns {boolean} 是否全为小写字母
 */
export function validLowerCase(str) {
  return /^[a-z]+$/.test(str)
}

/**
 * 校验字符串是否全部由大写字母组成
 *
 * @param {string} str 待校验字符串
 * @returns {boolean} 是否全为大写字母
 */
export function validUpperCase(str) {
  return /^[A-Z]+$/.test(str)
}

/**
 * 校验字符串是否全部由英文字母组成
 *
 * @param {string} str 待校验字符串
 * @returns {boolean} 是否全为英文字母
 */
export function validAlphabets(str) {
  return /^[A-Za-z]+$/.test(str)
}

/**
 * 校验电子邮箱格式
 *
 * @param {string} email 邮箱地址
 * @returns {boolean} 是否合法
 */
export function validEmail(email) {
  const reg = /^(([^<>()\[\]\\.,;:\s@"]+(\.[^<>()\[\]\\.,;:\s@"]+)*)|(".+"))@((\[[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}\.[0-9]{1,3}\])|(([a-zA-Z\-0-9]+\.)+[a-zA-Z]{2,}))$/
  return reg.test(email)
}

/**
 * 校验中国大陆 11 位手机号码格式
 *
 * @param {string} phone 手机号码
 * @returns {boolean} 是否合法
 */
export function isvalidPhone(phone) {
  const reg = /^1([38][0-9]|4[014-9]|[59][0-35-9]|6[2567]|7[0-8])\d{8}$/
  return reg.test(phone)
}

/**
 * 判断值是否为字符串类型
 *
 * @param {*} str 待检测值
 * @returns {boolean} 是否为字符串
 */
export function isString(str) {
  return typeof str === 'string' || str instanceof String
}

/**
 * 判断对象是否为数组
 *
 * @param {*} arg 待检测值
 * @returns {boolean} 是否为数组
 */
export function isArray(arg) {
  if (typeof Array.isArray === 'undefined') {
    return Object.prototype.toString.call(arg) === '[object Array]'
  }
  return Array.isArray(arg)
}

/**
 * Element UI 表单校验器：校验合法 IPv4 地址
 *
 * @param {Object} rule 校验规则
 * @param {string} value 待校验值
 * @param {Function} callback 校验回调
 */
export function validateIP(rule, value, callback) {
  if (value === '' || value === undefined || value == null) {
    callback()
  } else {
    const reg = /^(\d{1,2}|1\d\d|2[0-4]\d|25[0-5])\.(\d{1,2}|1\d\d|2[0-4]\d|25[0-5])\.(\d{1,2}|1\d\d|2[0-4]\d|25[0-5])\.(\d{1,2}|1\d\d|2[0-4]\d|25[0-5])$/
    if (!reg.test(String(value))) {
      callback(new Error('请输入正确的IP地址'))
    } else {
      callback()
    }
  }
}

/**
 * Element UI 表单校验器：校验手机号码或固定电话
 *
 * @param {Object} rule 校验规则
 * @param {string} value 待校验值
 * @param {Function} callback 校验回调
 */
export function validatePhoneTwo(rule, value, callback) {
  const reg = /^((0\d{2,3}-\d{7,8})|(1([38][0-9]|4[014-9]|[59][0-35-9]|6[2567]|7[0-8])\d{8}))$/
  if (value === '' || value === undefined || value == null) {
    callback()
  } else {
    if (!reg.test(String(value))) {
      callback(new Error('请输入正确的电话号码或者固话号码'))
    } else {
      callback()
    }
  }
}

/**
 * Element UI 表单校验器：校验固定电话号码（支持 3~4 位区号）
 *
 * @param {Object} rule 校验规则
 * @param {string} value 待校验值
 * @param {Function} callback 校验回调
 */
export function validateTelephone(rule, value, callback) {
  const reg = /^0\d{2,3}-\d{7,8}$/
  if (value === '' || value === undefined || value == null) {
    callback()
  } else {
    if (!reg.test(String(value))) {
      callback(new Error('请输入正确的固话（格式：区号+号码,如010-1234567）'))
    } else {
      callback()
    }
  }
}

/**
 * Element UI 表单校验器：校验中国大陆手机号码
 *
 * @param {Object} rule 校验规则
 * @param {string} value 待校验值
 * @param {Function} callback 校验回调
 */
export function validatePhone(rule, value, callback) {
  if (value === '' || value === undefined || value == null) {
    callback()
  } else {
    if (!isvalidPhone(String(value))) {
      callback(new Error('请输入正确的电话号码'))
    } else {
      callback()
    }
  }
}

/**
 * Element UI 表单校验器：校验 15 位或 18 位中国大陆居民身份证号格式
 *
 * @param {Object} rule 校验规则
 * @param {string} value 待校验值
 * @param {Function} callback 校验回调
 */
export function validateIdNo(rule, value, callback) {
  const reg = /^(?:\d{15}|\d{17}[\dXx])$/
  if (value === '' || value === undefined || value == null) {
    callback()
  } else {
    if (!reg.test(String(value))) {
      callback(new Error('请输入正确的身份证号码'))
    } else {
      callback()
    }
  }
}

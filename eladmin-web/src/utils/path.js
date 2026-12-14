import { isExternal } from './validate'

/**
 * 浏览器端纯 JS 路由路径拼接工具（替代 Webpack 的 path.resolve polyfill）
 */
export function resolveRoutePath(basePath = '/', routePath = '') {
  if (isExternal(routePath)) {
    return routePath
  }
  if (isExternal(basePath)) {
    return basePath
  }
  if (!routePath) {
    return basePath || '/'
  }
  if (routePath.startsWith('/')) {
    return routePath.replace(/\/+/g, '/')
  }
  const base = (basePath || '/').replace(/\/+$/, '')
  const joined = `${base}/${routePath}`.replace(/\/+/g, '/')
  const segments = []
  for (const seg of joined.split('/')) {
    if (!seg || seg === '.') continue
    if (seg === '..') {
      segments.pop()
    } else {
      segments.push(seg)
    }
  }
  return '/' + segments.join('/')
}

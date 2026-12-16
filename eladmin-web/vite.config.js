import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import { compression } from 'vite-plugin-compression2'

const __dirname = path.dirname(fileURLToPath(import.meta.url))

function resolve(dir) {
  return path.resolve(__dirname, dir)
}

/**
 * 轻量 SVG Sprite 虚拟模块插件：
 * 将 src/assets/icons/svg/*.svg 编译为 <symbol id="icon-xxx"> 并注入 DOM，
 * 零第三方旧插件依赖，兼容现有 <svg-icon icon-class="xxx" /> 写法。
 */
function svgSpritePlugin(iconsDir) {
  const virtualModuleId = 'virtual:svg-icons-register'
  const resolvedVirtualModuleId = '\0' + virtualModuleId
  const namesModuleId = 'virtual:svg-icons-names'
  const resolvedNamesModuleId = '\0' + namesModuleId

  function listIconFiles() {
    if (!fs.existsSync(iconsDir)) return []
    return fs.readdirSync(iconsDir).filter(f => f.endsWith('.svg')).sort()
  }

  function buildSymbols() {
    const files = listIconFiles()
    return files.map(file => {
      const name = path.basename(file, '.svg')
      const raw = fs.readFileSync(path.join(iconsDir, file), 'utf-8')
      const svgOpenTag = (raw.match(/<svg[^>]*>/i) || [''])[0]
      const viewBoxMatch = svgOpenTag.match(/viewBox\s*=\s*["']([^"']+)["']/i)
      let viewBoxValue = viewBoxMatch ? viewBoxMatch[1].trim() : ''
      if (!viewBoxValue) {
        const wMatch = svgOpenTag.match(/\bwidth\s*=\s*["']([\d.]+)/i)
        const hMatch = svgOpenTag.match(/\bheight\s*=\s*["']([\d.]+)/i)
        if (wMatch && hMatch) {
          viewBoxValue = `0 0 ${wMatch[1]} ${hMatch[1]}`
        } else {
          viewBoxValue = '0 0 1024 1024'
        }
      }
      const body = raw
        .replace(/<\?xml[^>]*\?>/gi, '')
        .replace(/<!DOCTYPE[^>]*>/gi, '')
        .replace(/<!--[\s\S]*?-->/g, '')
        .replace(/<svg[^>]*>/i, '')
        .replace(/<\/svg>/i, '')
        .replace(/>\s+</g, '><')
        .trim()
      return `<symbol id="icon-${name}" viewBox="${viewBoxValue}">${body}</symbol>`
    }).join('')
  }

  return {
    name: 'eladmin-svg-sprite',
    resolveId(id) {
      if (id === virtualModuleId) return resolvedVirtualModuleId
      if (id === namesModuleId) return resolvedNamesModuleId
    },
    load(id) {
      if (id === resolvedNamesModuleId) {
        const names = listIconFiles().map(file => path.basename(file, '.svg'))
        return `export default ${JSON.stringify(names)};`
      }
      if (id !== resolvedVirtualModuleId) return
      const symbols = buildSymbols()
      return `
        const symbols = ${JSON.stringify(symbols)};
        if (typeof document !== 'undefined') {
          const id = '__eladmin_svg_sprite__';
          let svg = document.getElementById(id);
          if (!svg) {
            svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
            svg.setAttribute('id', id);
            svg.setAttribute('aria-hidden', 'true');
            svg.style.position = 'absolute';
            svg.style.width = '0';
            svg.style.height = '0';
            svg.style.overflow = 'hidden';
            document.body.insertBefore(svg, document.body.firstChild);
          }
          svg.innerHTML = symbols;
        }
      `
    },
    configureServer(server) {
      server.watcher.add(iconsDir)
      server.watcher.on('all', (event, filePath) => {
        if (filePath.startsWith(iconsDir) && filePath.endsWith('.svg')) {
          let invalidated = false
          ;[resolvedVirtualModuleId, resolvedNamesModuleId].forEach(modId => {
            const mod = server.moduleGraph.getModuleById(modId)
            if (mod) {
              server.moduleGraph.invalidateModule(mod)
              invalidated = true
            }
          })
          if (invalidated) {
            server.ws.send({ type: 'full-reload' })
          }
        }
      })
    }
  }
}

export default defineConfig(({ mode, command }) => {
  const env = loadEnv(mode, __dirname, ['VITE_', 'VUE_APP_'])
  const baseApi = env.VUE_APP_BASE_API || env.VITE_APP_BASE_API || 'http://localhost:8000'

  return {
    base: '/',
    // 同时兼容既有 VUE_APP_* 环境变量与 Vite 默认 VITE_* 前缀
    envPrefix: ['VITE_', 'VUE_APP_'],
    plugins: [
      vue(),
      svgSpritePlugin(resolve('src/assets/icons/svg')),
      command === 'build' && compression({
        algorithm: 'gzip',
        include: /\.(js|css|html|svg)$/i,
        threshold: 10240
      })
    ].filter(Boolean),
    resolve: {
      alias: {
        '@': resolve('src'),
        '@crud': resolve('src/components/Crud')
      },
      extensions: ['.mjs', '.js', '.ts', '.jsx', '.tsx', '.json', '.vue']
    },
    css: {
      preprocessorOptions: {
        scss: {
          api: 'modern-compiler',
          silenceDeprecations: ['import', 'legacy-js-api']
        }
      }
    },
    server: {
      port: 8013,
      open: true,
      proxy: {
        '/api': {
          target: baseApi,
          changeOrigin: true
        },
        '/auth': {
          target: baseApi,
          changeOrigin: true
        },
        '/avatar': {
          target: baseApi,
          changeOrigin: true
        },
        '/file': {
          target: baseApi,
          changeOrigin: true
        },
        '/webSocket': {
          target: baseApi,
          changeOrigin: true,
          ws: true
        }
      }
    },
    build: {
      outDir: 'dist',
      assetsDir: 'static',
      sourcemap: false,
      // 合并零散页面 CSS，避免首次切换菜单时额外发起按需 CSS 请求
      cssCodeSplit: false,
      chunkSizeWarningLimit: 1500,
      rollupOptions: {
        output: {
          manualChunks(id) {
            const normalized = id.replace(/\\/g, '/')
            if (normalized.includes('vite/preload-helper') || normalized.includes('commonjsHelpers')) {
              return 'chunk-vue'
            }
            if (!normalized.includes('/node_modules/')) return
            if (normalized.includes('/node_modules/@wangeditor-next/')) {
              return 'chunk-wangeditor'
            }
            if (normalized.includes('/node_modules/md-editor-v3/') || normalized.includes('/node_modules/@vavt/')) {
              return 'chunk-md-editor'
            }
            if (normalized.includes('/node_modules/codemirror/')) {
              return 'chunk-codemirror'
            }
            if (normalized.includes('/node_modules/echarts/') || normalized.includes('/node_modules/zrender/')) {
              return 'chunk-echarts'
            }
            if (normalized.includes('/node_modules/element-plus/') || normalized.includes('/node_modules/@element-plus/')) {
              return 'chunk-element-plus'
            }
            if (normalized.includes('/node_modules/vue/') || normalized.includes('/node_modules/@vue/') || normalized.includes('/node_modules/vue-router/') || normalized.includes('/node_modules/pinia/')) {
              return 'chunk-vue'
            }
          }
        }
      }
    }
  }
})

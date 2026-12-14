/**
 * 数据字典 Vue 全局插件，自动在组件创建时加载 dicts 声明的字典数据并触发 dictReady
 */
import Dict from './Dict'

const install = function(app) {
  app.mixin({
    data() {
      if (this.$options.dicts instanceof Array) {
        return {
          dict: {
            dict: {},
            label: {},
            tagType: {}
          }
        }
      }
      return {}
    },
    created() {
      if (this.$options.dicts instanceof Array) {
        new Dict(this.dict).init(this.$options.dicts, () => {
          this.$nextTick(() => {
            this.$emit('dictReady')
          })
        })
      }
    }
  })
}

export default { install }

import { getDictMap } from '@/api/system/dictDetail'

export default class Dict {
  constructor(dict) {
    this.dict = dict
  }

  async init(names, completeCallback) {
    if (!Array.isArray(names)) {
      throw new Error('need Dict names')
    }
    const validNames = names.filter(Boolean)
    validNames.forEach(n => {
      this.dict.dict[n] = {}
      this.dict.label[n] = {}
      if (this.dict.tagType) {
        this.dict.tagType[n] = {}
      }
      this.dict[n] = []
    })
    if (validNames.length === 0) {
      completeCallback()
      return
    }
    const dataMap = await getDictMap(validNames.join(','))
    validNames.forEach(n => {
      const items = (dataMap && Array.isArray(dataMap[n])) ? dataMap[n] : []
      // 表单可选列表仅暴露启用项；字典映射与译文回显保留全量项，确保历史数据不丢标签
      const enabledItems = items.filter(d => d.enabled !== false)
      this.dict[n].splice(0, 0, ...enabledItems)
      items.forEach(d => {
        this.dict.dict[n][d.value] = d
        this.dict.label[n][d.value] = d.label
        if (this.dict.tagType) {
          this.dict.tagType[n][d.value] = d.tagType || ''
        }
      })
    })
    completeCallback()
  }
}

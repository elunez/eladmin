import { reactive, markRaw } from 'vue'
import { ElNotification } from 'element-plus'
import { initData, download } from '@/api/data'
import { parseTime, downloadFile } from '@/utils/index'

/**
 * CRUD 配置（Vue 3 适配版，保留 MP 1-based 分页约定）
 * @param {*} options
 * @return crud instance.
 */
function CRUD(options) {
  const defaultOptions = {
    tag: 'default',
    // id字段名
    idField: 'id',
    // 标题
    title: '',
    // 请求数据的url
    url: '',
    // 表格数据
    data: [],
    // 选择项
    selections: [],
    // 待查询的对象
    query: {},
    // 查询数据的参数
    params: {},
    // Form 表单
    form: {},
    // 重置表单
    defaultForm: () => ({}),
    // 排序规则，默认 id 降序，支持多字段排序 ['id,desc', 'createTime,asc']
    sort: ['id,desc'],
    // 等待时间（默认 0，数据到达立即结束 loading；页面可按需覆写）
    time: 0,
    // CRUD Method
    crudMethod: {
      add: () => {},
      del: () => {},
      edit: () => {},
      get: () => {}
    },
    // 主页操作栏显示哪些按钮
    optShow: {
      add: true,
      edit: true,
      del: true,
      download: true,
      reset: true
    },
    // 自定义一些扩展属性（默认展开搜索栏，避免父页面首帧缺失搜索栏后被子组件二次重渲染插入）
    props: {
      searchToggle: true
    },
    // 在主页准备
    queryOnPresenterCreated: true,
    // 调试开关
    debug: false
  }
  options = mergeOptions(defaultOptions, options)
  options.props = { searchToggle: true, ...(options.props || {}) }

  const state = reactive({
    ...options,
    // 记录数据状态
    dataStatus: {},
    status: {
      add: CRUD.STATUS.NORMAL,
      edit: CRUD.STATUS.NORMAL,
      // 添加或编辑状态
      get cu() {
        if (this.add === CRUD.STATUS.NORMAL && this.edit === CRUD.STATUS.NORMAL) {
          return CRUD.STATUS.NORMAL
        } else if (this.add === CRUD.STATUS.PREPARED || this.edit === CRUD.STATUS.PREPARED) {
          return CRUD.STATUS.PREPARED
        } else if (this.add === CRUD.STATUS.PROCESSING || this.edit === CRUD.STATUS.PROCESSING) {
          return CRUD.STATUS.PROCESSING
        }
        throw new Error("wrong crud's cu status")
      },
      // 标题
      get title() {
        return this.add > CRUD.STATUS.NORMAL ? `新增${state.title}` : this.edit > CRUD.STATUS.NORMAL ? `编辑${state.title}` : state.title
      }
    },
    msg: {
      submit: '提交成功',
      add: '新增成功',
      edit: '编辑成功',
      del: '删除成功'
    },
    page: {
      // 页码（UI 从 1 开始，JPA 查询参数自动减 1 转为 0-based）
      page: 1,
      // 每页数据条数
      size: 10,
      // 总数据条数
      total: 0
    },
    // 整体loading
    loading: false,
    // 导出的 Loading
    downloadLoading: false,
    // 删除的 Loading
    delAllLoading: false,
    // 刷新请求序号（防止连续搜索/翻页异步竞态覆盖）
    _refreshToken: 0
  })

  const crud = state

  // 预留4位存储：组件 主页、头部、分页、表单（使用 markRaw 避免 Vue 3 代理组件实例）
  const vms = markRaw(Array(4))
  const defaultQuery = JSON.parse(JSON.stringify(options.query || {}))

  const methods = {
    defaultQuery,
    vms,
    registerVM(type, vm, index = -1) {
      const vmObj = markRaw({ type, vm: markRaw(vm) })
      if (index < 0) {
        vms.push(vmObj)
        return
      }
      if (index < 4) {
        vms[index] = vmObj
        return
      }
      vms.length = Math.max(vms.length, index)
      vms.splice(index, 1, vmObj)
    },
    unregisterVM(type, vm) {
      for (let i = vms.length - 1; i >= 0; i--) {
        if (vms[i] === undefined) {
          continue
        }
        if (vms[i].type === type && vms[i].vm === vm) {
          if (i < 4) {
            vms[i] = undefined
          } else {
            vms.splice(i, 1)
          }
          break
        }
      }
    },
    submitSuccessNotify() {
      crud.notify(crud.msg.submit, CRUD.NOTIFICATION_TYPE.SUCCESS)
    },
    addSuccessNotify() {
      crud.notify(crud.msg.add, CRUD.NOTIFICATION_TYPE.SUCCESS)
    },
    editSuccessNotify() {
      crud.notify(crud.msg.edit, CRUD.NOTIFICATION_TYPE.SUCCESS)
    },
    delSuccessNotify() {
      crud.notify(crud.msg.del, CRUD.NOTIFICATION_TYPE.SUCCESS)
    },
    // 搜索
    toQuery() {
      crud.page.page = 1
      crud.refresh()
    },
    // 刷新
    refresh() {
      if (!callVmHook(crud, CRUD.HOOK.beforeRefresh)) {
        return
      }
      const requestToken = ++crud._refreshToken
      return new Promise((resolve, reject) => {
        crud.loading = true
        initData(crud.url, crud.getQueryParams()).then(data => {
          if (requestToken !== crud._refreshToken) {
            return resolve(data)
          }
          const table = crud.getTable()
          if (table && table.lazy && table.store && table.store.states) {
            // Element Plus 树表懒加载缓存为 Ref
            if (table.store.states.treeData && 'value' in table.store.states.treeData) {
              table.store.states.treeData.value = {}
            } else {
              table.store.states.treeData = {}
            }
            if (table.store.states.lazyTreeNodeMap && 'value' in table.store.states.lazyTreeNodeMap) {
              table.store.states.lazyTreeNodeMap.value = {}
            } else {
              table.store.states.lazyTreeNodeMap = {}
            }
          }
          crud.page.total = data.totalElements
          crud.data = data.content
          crud.resetDataStatus()
          const finishRefresh = () => {
            if (requestToken === crud._refreshToken) {
              crud.loading = false
              callVmHook(crud, CRUD.HOOK.afterRefresh)
            }
          }
          if (crud.time > 0) {
            setTimeout(finishRefresh, crud.time)
          } else {
            finishRefresh()
          }
          resolve(data)
        }).catch(err => {
          if (requestToken === crud._refreshToken) {
            crud.loading = false
          }
          reject(err)
        })
      })
    },
    toAdd() {
      crud.resetForm()
      if (!(callVmHook(crud, CRUD.HOOK.beforeToAdd, crud.form) && callVmHook(crud, CRUD.HOOK.beforeToCU, crud.form))) {
        return
      }
      crud.status.add = CRUD.STATUS.PREPARED
      callVmHook(crud, CRUD.HOOK.afterToAdd, crud.form)
      callVmHook(crud, CRUD.HOOK.afterToCU, crud.form)
      crud.clearFormValidate()
    },
    toEdit(data) {
      crud.resetForm(JSON.parse(JSON.stringify(data)))
      if (!(callVmHook(crud, CRUD.HOOK.beforeToEdit, crud.form) && callVmHook(crud, CRUD.HOOK.beforeToCU, crud.form))) {
        return
      }
      crud.status.edit = CRUD.STATUS.PREPARED
      const statusItem = crud.getDataStatus(crud.getDataId(data))
      if (statusItem) {
        statusItem.edit = CRUD.STATUS.PREPARED
      }
      callVmHook(crud, CRUD.HOOK.afterToEdit, crud.form)
      callVmHook(crud, CRUD.HOOK.afterToCU, crud.form)
      crud.clearFormValidate()
    },
    toDelete(data) {
      const statusItem = crud.getDataStatus(crud.getDataId(data))
      if (statusItem) {
        statusItem.delete = CRUD.STATUS.PREPARED
      }
    },
    cancelDelete(data) {
      if (!callVmHook(crud, CRUD.HOOK.beforeDeleteCancel, data)) {
        return
      }
      const statusItem = crud.getDataStatus(crud.getDataId(data))
      if (statusItem) {
        statusItem.delete = CRUD.STATUS.NORMAL
      }
      callVmHook(crud, CRUD.HOOK.afterDeleteCancel, data)
    },
    cancelCU() {
      const addStatus = crud.status.add
      const editStatus = crud.status.edit
      if (addStatus === CRUD.STATUS.PREPARED) {
        if (!callVmHook(crud, CRUD.HOOK.beforeAddCancel, crud.form)) {
          return
        }
        crud.status.add = CRUD.STATUS.NORMAL
      }
      if (editStatus === CRUD.STATUS.PREPARED) {
        if (!callVmHook(crud, CRUD.HOOK.beforeEditCancel, crud.form)) {
          return
        }
        crud.status.edit = CRUD.STATUS.NORMAL
        const statusItem = crud.getDataStatus(crud.getDataId(crud.form))
        if (statusItem) {
          statusItem.edit = CRUD.STATUS.NORMAL
        }
      }
      crud.resetForm()
      if (addStatus === CRUD.STATUS.PREPARED) {
        callVmHook(crud, CRUD.HOOK.afterAddCancel, crud.form)
      }
      if (editStatus === CRUD.STATUS.PREPARED) {
        callVmHook(crud, CRUD.HOOK.afterEditCancel, crud.form)
      }
      crud.clearFormValidate()
    },
    submitCU() {
      if (!callVmHook(crud, CRUD.HOOK.beforeValidateCU)) {
        return
      }
      const formVM = crud.findVM('form')
      if (!formVM || !formVM.$refs['form']) {
        return
      }
      formVM.$refs['form'].validate(valid => {
        if (!valid) {
          return
        }
        if (!callVmHook(crud, CRUD.HOOK.afterValidateCU)) {
          return
        }
        if (crud.status.add === CRUD.STATUS.PREPARED) {
          crud.doAdd()
        } else if (crud.status.edit === CRUD.STATUS.PREPARED) {
          crud.doEdit()
        }
      })
    },
    doAdd() {
      if (!callVmHook(crud, CRUD.HOOK.beforeSubmit)) {
        return
      }
      crud.status.add = CRUD.STATUS.PROCESSING
      crud.crudMethod.add(crud.form).then(() => {
        crud.status.add = CRUD.STATUS.NORMAL
        crud.resetForm()
        crud.addSuccessNotify()
        callVmHook(crud, CRUD.HOOK.afterSubmit)
        crud.toQuery()
      }).catch(() => {
        crud.status.add = CRUD.STATUS.PREPARED
        callVmHook(crud, CRUD.HOOK.afterAddError)
      })
    },
    doEdit() {
      if (!callVmHook(crud, CRUD.HOOK.beforeSubmit)) {
        return
      }
      crud.status.edit = CRUD.STATUS.PROCESSING
      crud.crudMethod.edit(crud.form).then(() => {
        crud.status.edit = CRUD.STATUS.NORMAL
        const statusItem = crud.getDataStatus(crud.getDataId(crud.form))
        if (statusItem) {
          statusItem.edit = CRUD.STATUS.NORMAL
        }
        crud.editSuccessNotify()
        crud.resetForm()
        callVmHook(crud, CRUD.HOOK.afterSubmit)
        crud.refresh()
      }).catch(() => {
        crud.status.edit = CRUD.STATUS.PREPARED
        callVmHook(crud, CRUD.HOOK.afterEditError)
      })
    },
    doDelete(data) {
      let delAll = false
      let dataStatus
      const ids = []
      if (data instanceof Array) {
        delAll = true
        data.forEach(val => {
          ids.push(crud.getDataId(val))
        })
      } else {
        ids.push(crud.getDataId(data))
        dataStatus = crud.getDataStatus(crud.getDataId(data))
      }
      if (!callVmHook(crud, CRUD.HOOK.beforeDelete, data)) {
        if (delAll) {
          crud.delAllLoading = false
        }
        return
      }
      if (delAll) {
        crud.delAllLoading = true
      } else if (dataStatus) {
        dataStatus.delete = CRUD.STATUS.PROCESSING
      }
      return crud.crudMethod.del(ids).then(() => {
        if (delAll) {
          crud.delAllLoading = false
        } else if (dataStatus) {
          dataStatus.delete = CRUD.STATUS.PREPARED
        }
        crud.dleChangePage(ids.length)
        crud.delSuccessNotify()
        callVmHook(crud, CRUD.HOOK.afterDelete, data)
        crud.refresh()
      }).catch(() => {
        if (delAll) {
          crud.delAllLoading = false
        } else if (dataStatus) {
          dataStatus.delete = CRUD.STATUS.PREPARED
        }
      })
    },
    doExport() {
      if (crud.loading || !crud.data.length) {
        return
      }
      crud.downloadLoading = true
      download(crud.url + '/download', crud.getQueryParams()).then(result => {
        downloadFile(result, crud.title + '数据', 'xlsx')
        crud.downloadLoading = false
      }).catch(() => {
        crud.downloadLoading = false
      })
    },
    getQueryParams() {
      Object.keys(crud.query).forEach(item => {
        if (crud.query[item] === null || crud.query[item] === '') crud.query[item] = undefined
      })
      Object.keys(crud.params).forEach(item => {
        if (crud.params[item] === null || crud.params[item] === '') crud.params[item] = undefined
      })
      return {
        page: Math.max(0, crud.page.page - 1),
        size: crud.page.size,
        sort: crud.sort,
        ...crud.query,
        ...crud.params
      }
    },
    pageChangeHandler(e) {
      crud.page.page = e
      crud.refresh()
    },
    // 计算跨页连续行序号（从 1 开始）
    getRowIndex(index) {
      const page = Math.max(Number(crud.page.page) || 1, 1)
      const size = Number(crud.page.size) || 10
      return (page - 1) * size + index + 1
    },
    sizeChangeHandler(e) {
      crud.page.size = e
      crud.page.page = 1
      crud.refresh()
    },
    dleChangePage(size) {
      if (crud.data.length === size && crud.page.page !== 1) {
        crud.page.page -= 1
      }
    },
    selectionChangeHandler(val) {
      crud.selections = val
    },
    resetQuery(toQuery = true) {
      const resetValues = JSON.parse(JSON.stringify(defaultQuery))
      const query = crud.query
      Object.keys(query).forEach(key => {
        query[key] = resetValues[key]
      })
      crud.params = {}
      if (toQuery) {
        crud.toQuery()
      }
    },
    resetForm(data) {
      delete crud.form['createTime']
      delete crud.form['updateTime']
      delete crud.form['createBy']
      delete crud.form['updateBy']
      const form = data || (typeof crud.defaultForm === 'object' ? JSON.parse(JSON.stringify(crud.defaultForm)) : crud.defaultForm.apply(crud.findVM('form')))
      const crudForm = crud.form
      for (const key in form) {
        crudForm[key] = form[key]
      }
      crud.clearFormValidate()
    },
    clearFormValidate() {
      const formVM = crud.findVM('form')
      if (!formVM) {
        return
      }
      if (formVM.$refs['form']) {
        formVM.$refs['form'].clearValidate()
      }
      formVM.$nextTick(() => {
        if (formVM.$refs['form']) {
          formVM.$refs['form'].clearValidate()
        }
      })
    },
    resetDataStatus() {
      const dataStatus = {}
      function resetStatus(datas) {
        if (!Array.isArray(datas)) return
        datas.forEach(e => {
          dataStatus[crud.getDataId(e)] = {
            delete: 0,
            edit: 0
          }
          if (e.children) {
            resetStatus(e.children)
          }
        })
      }
      resetStatus(crud.data)
      crud.dataStatus = dataStatus
    },
    getDataStatus(id) {
      if (crud.dataStatus[id] === undefined) {
        crud.dataStatus[id] = { delete: 0, edit: 0 }
      }
      return crud.dataStatus[id]
    },
    selectAllChange(selection) {
      if (selection && selection.length === crud.data.length) {
        selection.forEach(val => {
          crud.selectChange(selection, val)
        })
      } else {
        crud.getTable().clearSelection()
      }
    },
    selectChange(selection, row) {
      if (selection.find(val => crud.getDataId(val) === crud.getDataId(row))) {
        if (row.children) {
          row.children.forEach(val => {
            crud.getTable().toggleRowSelection(val, true)
            selection.push(val)
            if (val.children) {
              crud.selectChange(selection, val)
            }
          })
        }
      } else {
        crud.toggleRowSelection(selection, row)
      }
    },
    toggleRowSelection(selection, data) {
      if (data.children) {
        data.children.forEach(val => {
          const idx = selection.findIndex(item => crud.getDataId(item) === crud.getDataId(val))
          if (idx > -1) {
            selection.splice(idx, 1)
          }
          crud.getTable().toggleRowSelection(val, false)
          if (val.children) {
            crud.toggleRowSelection(selection, val)
          }
        })
      }
    },
    findVM(type) {
      const target = vms.find(vm => vm && vm.type === type)
      return target ? target.vm : null
    },
    notify(title, type = CRUD.NOTIFICATION_TYPE.INFO) {
      if (type === CRUD.NOTIFICATION_TYPE.ERROR) {
        ElNotification({
          title: '',
          message: title,
          type,
          duration: 5000
        })
        return
      }
      ElNotification({
        title,
        type,
        duration: 2500
      })
    },
    updateProp(name, value) {
      crud.props[name] = value
    },
    getDataId(data) {
      return data[crud.idField]
    },
    getTable() {
      const presenterVM = crud.findVM('presenter')
      return presenterVM && presenterVM.$refs ? presenterVM.$refs.table : null
    },
    /**
     * 树形懒加载表格展开回调（替代 Vue 2 的 table.$on('expand-change')）
     */
    expandChangeHandler(row, expanded) {
      if (!expanded) {
        return
      }
      const table = crud.getTable()
      if (table && table.lazy && table.store && table.store.states) {
        const lazyMapRef = table.store.states.lazyTreeNodeMap
        const lazyTreeNodeMap = (lazyMapRef && 'value' in lazyMapRef) ? lazyMapRef.value : lazyMapRef
        if (lazyTreeNodeMap) {
          row.children = lazyTreeNodeMap[crud.getDataId(row)]
        }
      }
      if (row.children) {
        row.children.forEach(ele => {
          const id = crud.getDataId(ele)
          if (crud.dataStatus[id] === undefined) {
            crud.dataStatus[id] = {
              delete: 0,
              edit: 0
            }
          }
        })
      }
    },
    attchTable() {
      const table = crud.getTable()
      if (table) {
        crud.updateProp('table', markRaw(table))
      }
    }
  }

  Object.assign(crud, methods)
  return crud
}

// hook VM
function callVmHook(crud, hook) {
  if (crud.debug) {
    console.log('callVmHook: ' + hook)
  }
  const tagHook = crud.tag ? hook + '$' + crud.tag : null
  let ret = true
  const nargs = [crud]
  for (let i = 2; i < arguments.length; ++i) {
    nargs.push(arguments[i])
  }
  const vmSet = new Set()
  crud.vms.forEach(vm => vm && vmSet.add(vm.vm))
  vmSet.forEach(vm => {
    if (vm[hook]) {
      ret = vm[hook].apply(vm, nargs) !== false && ret
    }
    if (tagHook && vm[tagHook]) {
      ret = vm[tagHook].apply(vm, nargs) !== false && ret
    }
  })
  return ret
}

function mergeOptions(src, opts) {
  const optsRet = { ...src }
  for (const key in src) {
    if (Object.prototype.hasOwnProperty.call(opts, key)) {
      optsRet[key] = opts[key]
    }
  }
  return optsRet
}

function lookupCrud(vm, tag) {
  tag = tag || (vm.$attrs && vm.$attrs['crud-tag']) || 'default'
  if (vm.$crud) {
    const ret = vm.$crud[tag]
    if (ret) {
      return ret
    }
  }
  return vm.$parent ? lookupCrud(vm.$parent, tag) : undefined
}

function presenter(crudInstance) {
  return {
    data() {
      return {
        crud: this._crud
      }
    },
    beforeCreate() {
      this.$crud = this.$crud || {}
      let cruds = this.$options.cruds instanceof Function ? this.$options.cruds() : crudInstance
      if (!(cruds instanceof Array)) {
        cruds = [cruds]
      }
      cruds.forEach(ele => {
        if (this.$crud[ele.tag]) {
          console.error('[CRUD error]: crud with tag [' + ele.tag + '] is already exist')
        }
        this.$crud[ele.tag] = ele
        ele.registerVM('presenter', this, 0)
      })
      this._crud = this.$crud['default'] || cruds[0]
    },
    methods: {
      parseTime
    },
    created() {
      for (const k in this.$crud) {
        if (this.$crud[k].queryOnPresenterCreated) {
          this.$crud[k].toQuery()
        }
      }
    },
    unmounted() {
      for (const k in this.$crud) {
        this.$crud[k].unregisterVM('presenter', this)
      }
    },
    mounted() {
      if (this.$refs.table !== undefined) {
        this.crud.attchTable()
      }
    }
  }
}

function header() {
  return {
    data() {
      return {
        crud: this._crud,
        query: this._crud.query
      }
    },
    beforeCreate() {
      this._crud = lookupCrud(this)
      this._crud.registerVM('header', this, 1)
    },
    unmounted() {
      this._crud.unregisterVM('header', this)
    }
  }
}

function pagination() {
  return {
    data() {
      return {
        crud: this._crud,
        page: this._crud.page
      }
    },
    beforeCreate() {
      this._crud = lookupCrud(this)
      this._crud.registerVM('pagination', this, 2)
    },
    unmounted() {
      this._crud.unregisterVM('pagination', this)
    }
  }
}

function form(defaultForm) {
  return {
    data() {
      return {
        crud: this._crud,
        form: this._crud.form
      }
    },
    beforeCreate() {
      this._crud = lookupCrud(this)
      this._crud.registerVM('form', this, 3)
    },
    created() {
      this.crud.defaultForm = defaultForm
      this.crud.resetForm()
    },
    unmounted() {
      this._crud.unregisterVM('form', this)
    }
  }
}

function crud(options = {}) {
  const defaultOptions = {
    type: undefined
  }
  options = mergeOptions(defaultOptions, options)
  return {
    data() {
      return {
        crud: this._crud
      }
    },
    beforeCreate() {
      this._crud = lookupCrud(this)
      this._crud.registerVM(options.type, this)
    },
    unmounted() {
      this._crud.unregisterVM(options.type, this)
    }
  }
}

CRUD.HOOK = {
  beforeRefresh: 'beforeCrudRefresh',
  afterRefresh: 'afterCrudRefresh',
  beforeDelete: 'beforeCrudDelete',
  afterDelete: 'afterCrudDelete',
  beforeDeleteCancel: 'beforeCrudDeleteCancel',
  afterDeleteCancel: 'afterCrudDeleteCancel',
  beforeToAdd: 'beforeCrudToAdd',
  afterToAdd: 'afterCrudToAdd',
  beforeToEdit: 'beforeCrudToEdit',
  afterToEdit: 'afterCrudToEdit',
  beforeToCU: 'beforeCrudToCU',
  afterToCU: 'afterCrudToCU',
  beforeValidateCU: 'beforeCrudValidateCU',
  afterValidateCU: 'afterCrudValidateCU',
  beforeAddCancel: 'beforeCrudAddCancel',
  afterAddCancel: 'afterCrudAddCancel',
  beforeEditCancel: 'beforeCrudEditCancel',
  afterEditCancel: 'afterCrudEditCancel',
  beforeSubmit: 'beforeCrudSubmitCU',
  afterSubmit: 'afterCrudSubmitCU',
  afterAddError: 'afterCrudAddError',
  afterEditError: 'afterCrudEditError'
}

CRUD.STATUS = {
  NORMAL: 0,
  PREPARED: 1,
  PROCESSING: 2
}

CRUD.NOTIFICATION_TYPE = {
  SUCCESS: 'success',
  WARNING: 'warning',
  INFO: 'info',
  ERROR: 'error'
}

export default CRUD

export {
  presenter,
  header,
  form,
  pagination,
  crud
}

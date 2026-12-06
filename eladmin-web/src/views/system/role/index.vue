<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <!-- 搜索 -->
        <el-input v-model="query.blurry" size="small" clearable placeholder="输入名称或者描述搜索" style="width: 200px;" class="filter-item" @keyup.enter.native="crud.toQuery" />
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <el-alert
        v-if="!isAdmin"
        title="首版角色定义、数据范围、可分配白名单与菜单权限仅超级管理员可维护（当前为只读视角）。"
        type="info"
        show-icon
        :closable="false"
        style="margin-bottom: 10px;"
      />
      <crudOperation :permission="isAdmin ? permission : readonlyPermission" />
    </div>

    <!-- 一站式新增/编辑角色弹窗 -->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :visible.sync="crud.status.cu > 0"
      :title="crud.status.title"
      width="680px"
      top="6vh"
    >
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="104px">
        <el-tabs v-model="activeDialogTab" class="role-dialog-tabs">
          <!-- 基本信息与权限范围 -->
          <el-tab-pane label="基础与数据权限" name="basic" class="role-basic-pane">
            <el-form-item label="角色名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入角色名称" />
            </el-form-item>
            <el-form-item label="数据范围" prop="dataScope">
              <el-select
                v-model="form.dataScope"
                style="width: 100%;"
                placeholder="请选择数据范围"
                @change="handleScopeChange"
              >
                <el-option
                  v-for="item in dataScopeOptions"
                  :key="item.code"
                  :label="item.label"
                  :value="item.code"
                >
                  <div class="scope-option-row">
                    <span>{{ item.label }}</span>
                    <span class="scope-option-desc">{{ item.description }}</span>
                  </div>
                </el-option>
              </el-select>
              <div class="form-field-hint">
                控制此角色可查看和操作的数据范围；账号有多个角色时，各角色权限互不影响。
              </div>
            </el-form-item>
            <el-form-item v-if="form.dataScope === 'CUSTOM'" label="自定义部门" prop="deptIds" class="is-required">
              <div class="custom-dept-toolbar">
                <span class="custom-dept-tip">仅对明确勾选的部门生效</span>
                <el-checkbox v-model="cascadeDeptChildren">父子联动</el-checkbox>
              </div>
              <treeselect
                v-model="deptDatas"
                :load-options="loadDepts"
                :options="depts"
                :flat="true"
                :auto-select-descendants="cascadeDeptChildren"
                :auto-deselect-descendants="cascadeDeptChildren"
                :default-expand-level="1"
                multiple
                placeholder="请选择部门"
              />
            </el-form-item>
            <el-form-item label="可分配角色" prop="assignableRoleIds">
              <el-select
                v-model="assignableRoleDatas"
                multiple
                clearable
                style="width: 100%;"
                placeholder="选填，不需要给别人分角色时留空"
              >
                <el-option
                  v-for="role in allRoles"
                  :key="role.id"
                  :label="role.name"
                  :value="role.id"
                />
              </el-select>
              <div class="form-field-hint">
                限制拥有此角色的管理员，最多只能把这里勾选的角色分给其他用户；普通角色留空即可。
              </div>
            </el-form-item>
            <el-form-item label="描述信息" prop="description" style="margin-bottom: 0;">
              <el-input v-model="form.description" rows="3" type="textarea" placeholder="选填，简述该角色的业务职责" />
            </el-form-item>
          </el-tab-pane>

          <!-- 菜单权限 -->
          <el-tab-pane :label="`菜单权限 (${menuIds.length})`" name="menu">
            <div class="menu-tab-toolbar">
              <span class="form-field-hint" style="margin-top: 0;">
                勾选角色可见的菜单与按钮功能权限，与基础配置一并保存
              </span>
              <el-button
                v-if="menuIds.length > 0"
                type="text"
                size="mini"
                @click="clearMenuSelection"
              >清空已选</el-button>
            </div>
            <div class="menu-tree-box">
              <el-tree
                :key="menuTreeKey"
                ref="menu"
                lazy
                :data="menus"
                :default-checked-keys="menuIds"
                :load="getMenuDatas"
                :props="defaultProps"
                check-strictly
                accordion
                show-checkbox
                node-key="id"
                @check="menuChange"
              />
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="text" @click="crud.cancelCU">取消</el-button>
        <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
      </div>
    </el-dialog>

    <!-- 全宽角色表格 -->
    <el-table
      ref="table"
      v-loading="crud.loading"
      style="width: 100%;"
      :data="crud.data"
      @selection-change="crud.selectionChangeHandler"
    >
      <el-table-column :selectable="checkboxT" type="selection" width="48" />
      <el-table-column :show-overflow-tooltip="true" prop="name" width="140" label="名称" />
      <el-table-column prop="dataScope" min-width="120" align="center" label="数据权限">
        <template slot-scope="scope">
          <el-tag size="small" :type="getScopeTagType(scope.row.dataScope)">
            {{ getScopeLabel(scope.row.dataScope) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column min-width="110" align="center" label="菜单权限">
        <template slot-scope="scope">
          <span>{{ scope.row.menuIds ? scope.row.menuIds.length : 0 }} 项</span>
        </template>
      </el-table-column>
      <el-table-column min-width="120" align="center" label="可分配角色">
        <template slot-scope="scope">
          <el-tooltip
            v-if="scope.row.assignableRoleNames && scope.row.assignableRoleNames.length > 0"
            :content="formatAssignableNames(scope.row.assignableRoleNames)"
            placement="top"
          >
            <span class="assignable-count-tip">{{ scope.row.assignableRoleNames.length }} 个</span>
          </el-tooltip>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="160" label="描述">
        <template slot-scope="scope">
          {{ scope.row.description == null || scope.row.description === '' ? '-' : scope.row.description }}
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" min-width="170" prop="createTime" label="创建日期" />
      <el-table-column v-if="isAdmin && checkPer(['admin','roles:edit','roles:del'])" label="操作" width="136" align="center" fixed="right">
        <template slot-scope="scope">
          <udOperation
            :data="scope.row"
            :permission="permission"
          />
        </template>
      </el-table-column>
    </el-table>
    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import crudRoles from '@/api/system/role'
import { getDepts, getDeptSuperior } from '@/api/system/dept'
import { getMenusTree, getChild } from '@/api/system/menu'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import udOperation from '@crud/UD.operation'
import pagination from '@crud/Pagination'
import Treeselect from '@riophae/vue-treeselect'
import '@riophae/vue-treeselect/dist/vue-treeselect.css'
import { LOAD_CHILDREN_OPTIONS } from '@riophae/vue-treeselect'
import DateRangePicker from '@/components/DateRangePicker'
import { mapGetters } from 'vuex'

const defaultForm = {
  id: null,
  name: null,
  dataScope: 'DEPT',
  deptIds: [],
  assignableRoleIds: [],
  menuIds: [],
  description: null
}

const DEFAULT_SCOPE_OPTIONS = [
  { code: 'ALL', label: '全部', description: '可访问全部数据' },
  { code: 'DEPT_AND_CHILD', label: '本部门及以下', description: '可访问本部门及所有下属部门数据' },
  { code: 'DEPT', label: '仅本部门', description: '仅可访问本人所属部门数据' },
  { code: 'CUSTOM', label: '自定义部门', description: '按明确勾选的部门范围访问' },
  { code: 'SELF', label: '仅本人', description: '仅可访问与本人直接关联的数据' }
]

const SCOPE_TAG_TYPE = {
  ALL: '',
  DEPT_AND_CHILD: 'success',
  DEPT: 'info',
  CUSTOM: 'warning',
  SELF: 'info'
}

export default {
  name: 'Role',
  components: { Treeselect, pagination, crudOperation, rrOperation, udOperation, DateRangePicker },
  cruds() {
    return CRUD({ title: '角色', url: 'api/roles', sort: 'id,asc', crudMethod: { ...crudRoles }})
  },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  data() {
    return {
      defaultProps: { children: 'children', label: 'label', isLeaf: 'leaf' },
      activeDialogTab: 'basic',
      menuTreeKey: 0,
      cascadeDeptChildren: false,
      dataScopeOptions: [...DEFAULT_SCOPE_OPTIONS],
      allRoles: [],
      menus: [],
      menuIds: [],
      depts: [],
      deptDatas: [],
      assignableRoleDatas: [],
      permission: {
        add: ['admin', 'roles:add'],
        edit: ['admin', 'roles:edit'],
        del: ['admin', 'roles:del']
      },
      readonlyPermission: {
        add: ['__DISABLED__'],
        edit: ['__DISABLED__'],
        del: ['__DISABLED__']
      },
      rules: {
        name: [
          { required: true, message: '请输入角色名称', trigger: 'blur' }
        ],
        dataScope: [
          { required: true, message: '请选择数据范围', trigger: 'change' }
        ]
      }
    }
  },
  computed: {
    ...mapGetters(['user']),
    isAdmin() {
      return Boolean(this.user && this.user.isAdmin) || this.checkPer(['admin'])
    }
  },
  created() {
    this.loadScopeOptions()
    this.loadAllRoles()
  },
  methods: {
    loadScopeOptions() {
      crudRoles.getDataScopeOptions().then(res => {
        if (Array.isArray(res) && res.length > 0) {
          this.dataScopeOptions = res
        }
      }).catch(() => { })
    },
    loadAllRoles() {
      crudRoles.getAll().then(res => {
        this.allRoles = Array.isArray(res) ? res : []
      }).catch(() => { })
    },
    getScopeLabel(code) {
      const matched = this.dataScopeOptions.find(item => item.code === code)
      return matched ? matched.label : (code || '-')
    },
    getScopeTagType(code) {
      return SCOPE_TAG_TYPE[code] !== undefined ? SCOPE_TAG_TYPE[code] : 'info'
    },
    formatAssignableNames(names) {
      if (!Array.isArray(names) || names.length === 0) {
        return '-'
      }
      return names.join('、')
    },
    getMenuDatas(node, resolve) {
      setTimeout(() => {
        getMenusTree(node.data.id ? node.data.id : 0).then(res => {
          resolve(res)
        })
      }, 100)
    },
    [CRUD.HOOK.afterRefresh]() {
      this.loadAllRoles()
    },
    [CRUD.HOOK.beforeToAdd](crud, form) {
      this.activeDialogTab = 'basic'
      this.cascadeDeptChildren = false
      this.deptDatas = []
      this.assignableRoleDatas = []
      this.menuIds = []
      this.menuTreeKey += 1
      form.dataScope = 'DEPT'
      form.menus = undefined
      this.loadAllRoles()
    },
    [CRUD.HOOK.beforeToEdit](crud, form) {
      this.activeDialogTab = 'basic'
      this.cascadeDeptChildren = false
      this.deptDatas = Array.isArray(form.deptIds) ? [...form.deptIds] : []
      this.assignableRoleDatas = Array.isArray(form.assignableRoleIds) ? [...form.assignableRoleIds] : []
      if (Array.isArray(form.menuIds)) {
        this.menuIds = [...form.menuIds]
      } else if (Array.isArray(form.menus)) {
        this.menuIds = form.menus.map(item => item.id).filter(Boolean)
      } else {
        this.menuIds = []
      }
      this.menuTreeKey += 1
      if (form.dataScope === 'CUSTOM') {
        if (this.deptDatas.length > 0) {
          this.getSupDepts(this.deptDatas)
        } else {
          this.getDepts()
        }
      }
      form.menus = undefined
      this.loadAllRoles()
    },
    [CRUD.HOOK.afterValidateCU](crud) {
      if (crud.form.dataScope === 'CUSTOM' && this.deptDatas.length === 0) {
        this.activeDialogTab = 'basic'
        this.$message({
          message: '自定义数据权限至少需要选择一个部门',
          type: 'warning'
        })
        return false
      }
      crud.form.deptIds = crud.form.dataScope === 'CUSTOM' ? [...this.deptDatas] : []
      crud.form.assignableRoleIds = [...this.assignableRoleDatas]
      crud.form.menuIds = [...this.menuIds]
      crud.form.menus = undefined
      return true
    },
    handleScopeChange(val) {
      if (val === 'CUSTOM') {
        if (this.depts.length === 0) {
          this.getDepts()
        }
      } else {
        this.deptDatas = []
      }
    },
    menuChange(menu) {
      getChild(menu.id).then(childIds => {
        if (this.menuIds.indexOf(menu.id) !== -1) {
          for (let i = 0; i < childIds.length; i++) {
            const index = this.menuIds.indexOf(childIds[i])
            if (index !== -1) {
              this.menuIds.splice(index, 1)
            }
          }
        } else {
          for (let i = 0; i < childIds.length; i++) {
            const index = this.menuIds.indexOf(childIds[i])
            if (index === -1) {
              this.menuIds.push(childIds[i])
            }
          }
        }
        if (this.$refs.menu) {
          this.$refs.menu.setCheckedKeys(this.menuIds)
        }
      })
    },
    clearMenuSelection() {
      this.menuIds = []
      if (this.$refs.menu) {
        this.$refs.menu.setCheckedKeys([])
      }
    },
    getDepts() {
      getDepts({ enabled: true }).then(res => {
        this.depts = res.content.map(function(obj) {
          if (obj.hasChildren) {
            obj.children = null
          }
          return obj
        })
      })
    },
    getSupDepts(ids) {
      getDeptSuperior(ids).then(res => {
        const data = res.content
        this.buildDepts(data)
        this.depts = data
      })
    },
    buildDepts(depts) {
      depts.forEach(data => {
        if (data.children) {
          this.buildDepts(data.children)
        }
        if (data.hasChildren && !data.children) {
          data.children = null
        }
      })
    },
    loadDepts({ action, parentNode, callback }) {
      if (action === LOAD_CHILDREN_OPTIONS) {
        getDepts({ enabled: true, pid: parentNode.id }).then(res => {
          parentNode.children = res.content.map(function(obj) {
            if (obj.hasChildren) {
              obj.children = null
            }
            return obj
          })
          setTimeout(() => {
            callback()
          }, 200)
        })
      }
    },
    checkboxT() {
      return this.isAdmin
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.role-dialog-tabs {
  margin-top: -10px;
}

.role-basic-pane {
  padding-right: 24px;
}

.scope-option-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.scope-option-desc {
  font-size: 12px;
  color: #909399;
}

.form-field-hint {
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
  line-height: 1.45;
}

.custom-dept-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.custom-dept-tip {
  font-size: 12px;
  color: #606266;
}

.menu-tab-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.menu-tree-box {
  height: 320px;
  overflow-y: auto;
  padding: 8px 10px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  background: #fafafa;
}

.assignable-count-tip {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
}

.role-basic-pane ::v-deep .vue-treeselect__control {
  min-height: 32px;
  height: auto;
  padding: 0 6px;
  border-color: #dcdfe6;
  border-radius: 6px;
  line-height: normal;
  transition: border-color 0.2s ease, box-shadow 0.2s ease;
}

.role-basic-pane ::v-deep .vue-treeselect__value-container {
  line-height: normal;
}

.role-basic-pane ::v-deep .vue-treeselect:not(.vue-treeselect--disabled):not(.vue-treeselect--focused) .vue-treeselect__control:hover {
  border-color: #c0c4cc;
}

.role-basic-pane ::v-deep .vue-treeselect--focused .vue-treeselect__control,
.role-basic-pane ::v-deep .vue-treeselect--open .vue-treeselect__control {
  border-color: var(--theme-color, #1677ff);
  box-shadow: 0 0 0 2px var(--theme-color-focus, rgba(22, 119, 255, 0.14));
}

.role-basic-pane ::v-deep .vue-treeselect__placeholder {
  line-height: 30px;
  padding-left: 6px;
  color: #c0c4cc;
  font-size: 13px;
}

.role-basic-pane ::v-deep .vue-treeselect--has-value .vue-treeselect__multi-value,
.role-basic-pane ::v-deep .vue-treeselect__multi-value {
  margin: 0;
  padding: 3px 0;
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 6px;
  line-height: normal;
}

.role-basic-pane ::v-deep .vue-treeselect__multi-value-item-container {
  padding: 0;
}

.role-basic-pane ::v-deep .vue-treeselect__multi-value-item {
  display: inline-flex;
  align-items: center;
  height: 24px;
  line-height: 22px;
  padding: 0 6px 0 8px;
  background: #f4f4f5;
  border: 1px solid #e9e9eb;
  border-radius: 4px;
  color: #606266;
  font-size: 12px;
  transition: background-color 0.15s ease, border-color 0.15s ease;
}

.role-basic-pane ::v-deep .vue-treeselect__multi-value-item:hover {
  background: #eceef2;
  border-color: #dcdfe6;
  color: #303133;
}

.role-basic-pane ::v-deep .vue-treeselect__multi-value-label {
  padding: 0;
  line-height: 22px;
}

.role-basic-pane ::v-deep .vue-treeselect__value-remove {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 14px;
  height: 14px;
  margin-left: 6px;
  padding: 0;
  border-left: none;
  border-radius: 50%;
  background: #c0c4cc;
  color: #ffffff;
  transition: background-color 0.15s ease;
}

.role-basic-pane ::v-deep .vue-treeselect__value-remove > svg {
  width: 7px;
  height: 7px;
}

.role-basic-pane ::v-deep .vue-treeselect__multi-value-item:hover .vue-treeselect__value-remove {
  background: #909399;
  color: #ffffff;
}

.role-basic-pane ::v-deep .vue-treeselect--searchable.vue-treeselect--multi.vue-treeselect--has-value .vue-treeselect__input-container,
.role-basic-pane ::v-deep .vue-treeselect--multi .vue-treeselect__input-container {
  display: inline-flex;
  align-items: center;
  height: 24px;
  line-height: 24px;
  padding: 0;
  margin: 0;
}

.role-basic-pane ::v-deep .vue-treeselect--multi .vue-treeselect__input {
  height: 24px;
  line-height: 24px;
  padding: 0;
  margin: 0;
  font-size: 13px;
}
</style>

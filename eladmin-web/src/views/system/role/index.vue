<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <!-- 搜索 -->
        <el-input v-model="query.blurry" size="small" clearable placeholder="输入名称、编码或者描述搜索" style="width: 220px;" class="filter-item" @keyup.enter="crud.toQuery" />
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
      <crudOperation
        :permission="isAdmin ? permission : readonlyPermission"
        :hidden-columns="['description']"
      />
    </div>

    <!-- 一站式新增/编辑角色弹窗 -->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :model-value="crud.status.cu > 0"
      :title="crud.status.title"
      width="580px"
      top="6vh"
    >
      <el-form ref="form" v-loading="dialogLoading" :model="form" :rules="rules" size="small" label-width="84px" class="role-dialog-form">
        <el-tabs v-model="activeDialogTab" class="role-dialog-tabs">
          <!-- 基本信息与权限范围 -->
          <el-tab-pane label="基础与数据权限" name="basic">
            <el-alert
              v-if="isBuiltInSuperAdminForm"
              title="内置超级管理员默认拥有全部权限，仅支持修改名称与描述。"
              type="info"
              show-icon
              :closable="false"
              style="margin-bottom: 14px;"
            />
            <el-form-item label="角色名称" prop="name">
              <el-input v-model="form.name" placeholder="请输入角色名称" />
            </el-form-item>
            <el-form-item label="角色编码" prop="code">
              <el-input
                v-model="form.code"
                :disabled="isBuiltInSuperAdminForm"
                placeholder="如 finance_auditor（字母开头，允许字母、数字、下划线和连字符）"
              />
              <div class="form-field-hint">
                后端可用 @el.hasRole('角色编码') 鉴权，内置超管编码固定为 super_admin。
              </div>
            </el-form-item>
            <el-form-item label="数据范围" prop="dataScope">
              <el-select
                v-model="form.dataScope"
                :disabled="isBuiltInSuperAdminForm"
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
            <el-form-item v-if="form.dataScope === 'CUSTOM'" label="指定部门" prop="deptIds" class="is-required">
              <div class="custom-dept-toolbar">
                <span class="custom-dept-tip">仅对明确勾选的部门生效</span>
                <el-checkbox v-model="cascadeDeptChildren">父子联动</el-checkbox>
              </div>
              <el-tree-select
                ref="deptSelect"
                :key="deptSelectKey"
                v-model="deptDatas"
                :data="depts"
                :cache-data="deptCacheData"
                :props="deptTreeProps"
                :default-expanded-keys="deptExpandedKeys"
                node-key="id"
                lazy
                :load="loadDepts"
                multiple
                show-checkbox
                check-strictly
                clearable
                style="width: 100%;"
                placeholder="请选择部门"
                @check="handleDeptCheck"
              />
            </el-form-item>
            <el-form-item v-if="!isBuiltInSuperAdminForm" label="可分配角色" prop="assignableRoleIds">
              <el-select
                v-model="assignableRoleDatas"
                multiple
                clearable
                style="width: 100%;"
                placeholder="选填，不需要给别人分角色时留空"
              >
                <el-option
                  v-for="role in assignableRoleOptions"
                  :key="role.id"
                  :label="role.name"
                  :value="role.id"
                />
              </el-select>
              <div class="form-field-hint">
                限制该角色最多只能把所选角色分配给其他用户；普通角色留空即可。
              </div>
            </el-form-item>
            <el-form-item label="描述信息" prop="description" style="margin-bottom: 0;">
              <el-input v-model="form.description" :rows="3" type="textarea" placeholder="选填，简述该角色的业务职责" />
            </el-form-item>
          </el-tab-pane>

          <!-- 菜单权限 -->
          <el-tab-pane :label="isBuiltInSuperAdminForm ? '菜单权限 (全部)' : (dialogLoading ? `菜单权限 (${form.menuCount != null ? form.menuCount : '...'})` : `菜单权限 (${menuIds.length})`)" name="menu">
            <el-alert
              v-if="isBuiltInSuperAdminForm"
              title="内置超级管理员默认拥有全部菜单权限，当前仅支持只读查看。"
              type="info"
              show-icon
              :closable="false"
              style="margin-bottom: 10px;"
            />
            <el-input
              v-model="menuFilterText"
              size="small"
              clearable
              prefix-icon="Search"
              placeholder="搜索菜单名称或权限标识"
              style="margin-bottom: 8px;"
            />
            <div class="menu-tab-toolbar">
              <div class="menu-tree-controls">
                <el-checkbox v-model="menuExpandAll" @change="handleMenuExpandAll">展开/折叠</el-checkbox>
                <el-checkbox v-if="!isBuiltInSuperAdminForm" v-model="menuSelectAll" @change="handleMenuSelectAll">全选/全不选</el-checkbox>
                <el-checkbox v-if="!isBuiltInSuperAdminForm" v-model="menuCascade">父子联动</el-checkbox>
              </div>
              <el-button
                v-if="!isBuiltInSuperAdminForm && menuIds.length > 0"
                link
                type="primary"
                size="small"
                @click="clearMenuSelection"
              >清空已选</el-button>
            </div>
            <div class="menu-tree-box">
              <el-tree
                ref="menu"
                :data="menuTree"
                :props="menuTreeProps"
                :filter-node-method="filterMenuNode"
                check-strictly
                show-checkbox
                node-key="id"
                @check="handleMenuCheck"
              >
                <template #default="{ node, data }">
                  <span class="menu-tree-node">
                    <span class="menu-tree-node-main">
                      <span class="menu-tree-node-label">{{ node.label }}</span>
                      <el-tag
                        size="small"
                        :type="getMenuTypeTag(data.type)"
                        effect="plain"
                        class="menu-tree-type-tag"
                      >{{ getMenuTypeText(data.type) }}</el-tag>
                    </span>
                    <span v-if="data.permission" class="menu-tree-perm">{{ data.permission }}</span>
                  </span>
                </template>
              </el-tree>
            </div>
          </el-tab-pane>
        </el-tabs>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="crud.cancelCU">取消</el-button>
          <el-button :loading="crud.status.cu === 2" :disabled="dialogLoading" type="primary" @click="crud.submitCU">确认</el-button>
        </div>
      </template>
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
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="58" />
      <el-table-column :show-overflow-tooltip="true" prop="name" min-width="120" label="名称" />
      <el-table-column :show-overflow-tooltip="true" prop="code" min-width="110" label="角色编码" />
      <el-table-column prop="dataScope" min-width="104" align="center" label="数据权限">
        <template #default="scope">
          <el-tag size="small" :type="getScopeTagType(scope.row.dataScope)">
            {{ getScopeLabel(scope.row.dataScope) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column min-width="88" align="center" label="菜单权限">
        <template #default="scope">
          <el-tag v-if="scope.row.code === 'super_admin'" size="small">全部</el-tag>
          <span v-else>{{ scope.row.menuCount != null ? scope.row.menuCount : (scope.row.menuIds ? scope.row.menuIds.length : 0) }} 项</span>
        </template>
      </el-table-column>
      <el-table-column min-width="96" align="center" label="可分配角色">
        <template #default="scope">
          <el-tag v-if="scope.row.code === 'super_admin'" size="small">全部</el-tag>
          <el-tooltip
            v-else-if="scope.row.assignableRoleNames && scope.row.assignableRoleNames.length > 0"
            :content="formatAssignableNames(scope.row.assignableRoleNames)"
            placement="top"
          >
            <span class="assignable-count-tip">{{ scope.row.assignableRoleNames.length }} 个</span>
          </el-tooltip>
          <span v-else>-</span>
        </template>
      </el-table-column>
      <el-table-column min-width="88" align="center" label="关联用户">
        <template #default="scope">
          <span
            v-if="canViewRoleUsers"
            :class="(scope.row.userCount || 0) > 0 ? 'user-count-link' : 'user-count-empty'"
            @click.stop="openUsersDrawer(scope.row)"
          >{{ scope.row.userCount != null ? scope.row.userCount : 0 }} 人</span>
          <span v-else>{{ scope.row.userCount != null ? scope.row.userCount : 0 }} 人</span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="160" label="描述">
        <template #default="scope">
          {{ scope.row.description == null || scope.row.description === '' ? '-' : scope.row.description }}
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" min-width="156" prop="createTime" label="创建日期" />
      <el-table-column
        v-if="canViewRoleUsers || (isAdmin && checkPer(['roles:edit','roles:del']))"
        label="操作"
        :width="(isAdmin && checkPer(['roles:edit','roles:del'])) ? 218 : 112"
        align="center"
        fixed="right"
      >
        <template #default="scope">
          <div class="role-row-actions">
            <el-button
              v-if="canViewRoleUsers"
              size="small"
              link
              type="primary"
              icon="User"
              class="role-action-btn"
              @click.stop="openUsersDrawer(scope.row)"
            >{{ canManageRoleUsers(scope.row) ? '分配用户' : '关联用户' }}</el-button>
            <udOperation
              v-if="isAdmin && checkPer(['roles:edit','roles:del'])"
              :data="scope.row"
              :permission="permission"
              :disabled-dle="scope.row.code === 'super_admin'"
            />
          </div>
        </template>
      </el-table-column>
    </el-table>
    <!--分页组件-->
    <pagination />

    <!--角色关联用户抽屉-->
    <roleUsersDrawer
      v-model:visible="usersDrawerVisible"
      :role="activeRoleForUsers"
      :can-manage="activeRoleCanManage"
      @changed="handleRoleUsersChanged"
    />
  </div>
</template>

<script>
import crudRoles from '@/api/system/role'
import roleUsersDrawer from './roleUsersDrawer.vue'
import { getDepts, getDeptSuperior } from '@/api/system/dept'
import { getMenusFullTree } from '@/api/system/menu'
import { normalizeDeptNodes, flattenTreeNodes, collectExpandedKeys, collectDescendantIds } from '@/utils/tree'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation.vue'
import crudOperation from '@crud/CRUD.operation.vue'
import udOperation from '@crud/UD.operation.vue'
import pagination from '@crud/Pagination.vue'
import DateRangePicker from '@/components/DateRangePicker/index.vue'
import { useUserStore } from '@/store'

const defaultForm = {
  id: null,
  name: null,
  code: null,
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
  ALL: 'primary',
  DEPT_AND_CHILD: 'success',
  DEPT: 'info',
  CUSTOM: 'warning',
  SELF: 'info'
}

/**
 * 角色与菜单/数据权限管理页（支持全量菜单树父子联动与级别权限约束）
 */
export default {
  name: 'Role',
  components: { pagination, crudOperation, rrOperation, udOperation, DateRangePicker, roleUsersDrawer },
  cruds() {
    return CRUD({ title: '角色', url: 'api/roles', sort: 'id,asc', crudMethod: { ...crudRoles }})
  },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  data() {
    return {
      usersDrawerVisible: false,
      activeRoleForUsers: null,
      assignableRoleIds: [],
      activeDialogTab: 'basic',
      dialogLoading: false,
      detailRequestSeq: 0,
      cascadeDeptChildren: false,
      dataScopeOptions: [...DEFAULT_SCOPE_OPTIONS],
      allRoles: [],
      menuTree: [],
      menuFilterText: '',
      menuExpandAll: false,
      menuSelectAll: false,
      menuCascade: true,
      menuParentMap: {},
      menuDescendantsMap: {},
      allMenuIds: [],
      menuIds: [],
      depts: [],
      deptCacheData: [],
      deptExpandedKeys: [],
      deptSelectKey: 0,
      deptTreeProps: {
        value: 'id',
        label: 'label',
        children: 'children',
        isLeaf: 'isLeaf'
      },
      deptDatas: [],
      assignableRoleDatas: [],
      permission: {
        add: ['roles:add'],
        edit: ['roles:edit'],
        del: ['roles:del']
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
        code: [
          { required: true, message: '请输入角色编码', trigger: 'blur' },
          { pattern: /^[A-Za-z][A-Za-z0-9_-]{0,63}$/, message: '须以字母开头，最多 64 位，可包含字母、数字、下划线和连字符', trigger: 'blur' },
          {
            validator: (rule, value, callback) => {
              if (!this.isBuiltInSuperAdminForm && value && value.trim().toLowerCase() === 'super_admin') {
                callback(new Error('内置超级管理员编码不允许新建或复用'))
                return
              }
              if (value && value.trim().toUpperCase().startsWith('ROLE_')) {
                callback(new Error('角色编码不能以 ROLE_ 开头'))
              } else {
                callback()
              }
            },
            trigger: 'blur'
          }
        ],
        dataScope: [
          { required: true, message: '请选择数据范围', trigger: 'change' }
        ]
      }
    }
  },
  computed: {
    user() {
      return useUserStore().user
    },
    isAdmin() {
      return Boolean(this.user && this.user.isAdmin) || this.checkRole(['super_admin'])
    },
    isBuiltInSuperAdminForm() {
      return Boolean(this.form && this.form.id != null && this.form.code === 'super_admin')
    },
    menuTreeProps() {
      return {
        children: 'children',
        label: 'label',
        isLeaf: 'leaf',
        disabled: () => this.isBuiltInSuperAdminForm
      }
    },
    assignableRoleOptions() {
      return (this.allRoles || []).filter(item => item && item.code !== 'super_admin')
    },
    canViewRoleUsers() {
      return this.isAdmin || this.checkPer(['roles:list', 'user:list', 'user:assignRole'])
    },
    activeRoleCanManage() {
      return this.canManageRoleUsers(this.activeRoleForUsers)
    }
  },
  watch: {
    menuFilterText(val) {
      if (this.$refs.menu) {
        this.$refs.menu.filter(val)
      }
    },
    activeDialogTab(tab) {
      if (tab === 'menu') {
        this.$nextTick(() => {
          this.syncMenuTreeState()
        })
      }
    }
  },
  created() {
    this.loadScopeOptions()
    this.loadAssignableRoleIds()
  },
  methods: {
    loadAssignableRoleIds() {
      if (this.isAdmin || !this.checkPer(['user:assignRole'])) {
        this.assignableRoleIds = []
        return
      }
      crudRoles.getAssignable().then(res => {
        this.assignableRoleIds = Array.isArray(res) ? res.map(item => item && item.id).filter(Boolean) : []
      }).catch(() => {
        this.assignableRoleIds = []
      })
    },
    canManageRoleUsers(row) {
      if (!row || row.id == null) {
        return false
      }
      if (this.isAdmin) {
        return true
      }
      if (!this.checkPer(['user:assignRole'])) {
        return false
      }
      if (row.code === 'super_admin') {
        return false
      }
      return this.assignableRoleIds.includes(row.id)
    },
    openUsersDrawer(row) {
      if (!row || !this.canViewRoleUsers) {
        return
      }
      this.activeRoleForUsers = {
        id: row.id,
        name: row.name,
        code: row.code
      }
      this.usersDrawerVisible = true
    },
    handleRoleUsersChanged() {
      this.crud.refresh()
    },
    [CRUD.HOOK.afterRefresh]() {
      if (this.usersDrawerVisible && this.activeRoleForUsers) {
        const latest = this.crud.data.find(item => item && item.id === this.activeRoleForUsers.id)
        if (latest) {
          this.activeRoleForUsers = {
            id: latest.id,
            name: latest.name,
            code: latest.code
          }
        }
      }
    },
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
    loadMenuTree() {
      return getMenusFullTree().then(res => {
        const tree = Array.isArray(res) ? res : []
        this.menuTree = tree
        this.buildMenuIndex(tree)
        this.$nextTick(() => {
          this.syncMenuTreeState()
        })
      }).catch(() => { })
    },
    buildMenuIndex(nodes) {
      const parentMap = {}
      const descendantsMap = {}
      const allIds = []
      const walk = (items, parentId) => {
        const collected = []
        if (!Array.isArray(items)) {
          return collected
        }
        items.forEach(node => {
          if (!node || node.id == null) {
            return
          }
          allIds.push(node.id)
          if (parentId != null) {
            parentMap[node.id] = parentId
          }
          const childDesc = walk(node.children, node.id)
          descendantsMap[node.id] = childDesc
          collected.push(node.id, ...childDesc)
        })
        return collected
      }
      walk(nodes, null)
      this.menuParentMap = parentMap
      this.menuDescendantsMap = descendantsMap
      this.allMenuIds = allIds
    },
    getMenuTypeText(type) {
      if (type === 0) {
        return '目录'
      }
      if (type === 1) {
        return '菜单'
      }
      return '按钮'
    },
    getMenuTypeTag(type) {
      if (type === 0) {
        return 'primary'
      }
      if (type === 1) {
        return 'success'
      }
      return 'info'
    },
    filterMenuNode(value, data) {
      if (!value) {
        return true
      }
      const keyword = value.trim().toLowerCase()
      if (!keyword) {
        return true
      }
      const label = (data.label || data.title || '').toLowerCase()
      const perm = (data.permission || '').toLowerCase()
      return label.indexOf(keyword) !== -1 || perm.indexOf(keyword) !== -1
    },
    handleMenuExpandAll(expanded) {
      if (!this.$refs.menu || !this.$refs.menu.store || !this.$refs.menu.store.nodesMap) {
        return
      }
      const nodesMap = this.$refs.menu.store.nodesMap
      Object.keys(nodesMap).forEach(key => {
        nodesMap[key].expanded = expanded
      })
    },
    handleMenuSelectAll(checked) {
      if (this.isBuiltInSuperAdminForm) {
        return
      }
      this.menuIds = checked ? [...this.allMenuIds] : []
      if (this.$refs.menu) {
        this.$refs.menu.setCheckedKeys(this.menuIds)
      }
    },
    syncMenuTreeState() {
      const targetKeys = this.isBuiltInSuperAdminForm ? this.allMenuIds : this.menuIds
      if (this.$refs.menu) {
        this.$refs.menu.setCheckedKeys(targetKeys)
        this.handleMenuExpandAll(this.menuExpandAll)
        if (this.menuFilterText) {
          this.$refs.menu.filter(this.menuFilterText)
        }
      }
      this.menuSelectAll = !this.isBuiltInSuperAdminForm &&
        this.allMenuIds.length > 0 &&
        this.menuIds.length === this.allMenuIds.length
    },
    [CRUD.HOOK.beforeToAdd](crud, form) {
      this.detailRequestSeq += 1
      this.dialogLoading = false
      this.activeDialogTab = 'basic'
      this.cascadeDeptChildren = false
      this.deptDatas = []
      this.assignableRoleDatas = []
      this.menuFilterText = ''
      this.menuExpandAll = false
      this.menuSelectAll = false
      this.menuCascade = true
      this.menuIds = []
      form.dataScope = 'DEPT'
      form.menus = undefined
      form.menuCount = undefined
      this.loadAllRoles()
      if (this.menuTree.length === 0) {
        this.loadMenuTree()
      } else {
        this.$nextTick(() => {
          this.syncMenuTreeState()
        })
      }
    },
    [CRUD.HOOK.beforeToEdit](crud, form) {
      const reqSeq = ++this.detailRequestSeq
      this.activeDialogTab = 'basic'
      this.cascadeDeptChildren = false
      this.menuFilterText = ''
      this.menuExpandAll = false
      this.menuSelectAll = false
      this.menuCascade = true
      this.deptDatas = []
      this.assignableRoleDatas = []
      this.menuIds = []
      form.menus = undefined

      if (form.code === 'super_admin') {
        this.dialogLoading = false
        if (this.menuTree.length === 0) {
          this.loadMenuTree()
        } else {
          this.$nextTick(() => {
            this.syncMenuTreeState()
          })
        }
        return
      }

      this.dialogLoading = true
      this.loadAllRoles()
      if (this.menuTree.length === 0) {
        this.loadMenuTree()
      }

      crudRoles.get(form.id).then(detail => {
        if (reqSeq !== this.detailRequestSeq || crud.status.edit !== CRUD.STATUS.PREPARED) {
          return
        }
        if (detail) {
          form.name = detail.name
          form.code = detail.code
          form.dataScope = detail.dataScope
          form.description = detail.description
          this.deptDatas = Array.isArray(detail.deptIds) ? [...detail.deptIds] : []
          this.assignableRoleDatas = Array.isArray(detail.assignableRoleIds) ? [...detail.assignableRoleIds] : []
          if (Array.isArray(detail.menuIds)) {
            this.menuIds = [...detail.menuIds]
          } else if (Array.isArray(detail.menus)) {
            this.menuIds = detail.menus.map(item => item.id).filter(Boolean)
          } else {
            this.menuIds = []
          }
          if (form.dataScope === 'CUSTOM') {
            if (this.deptDatas.length > 0) {
              this.getSupDepts(this.deptDatas)
            } else {
              this.getDepts()
            }
          }
        }
        this.dialogLoading = false
        this.$nextTick(() => {
          this.syncMenuTreeState()
          crud.clearFormValidate()
        })
      }).catch(() => {
        if (reqSeq === this.detailRequestSeq) {
          this.dialogLoading = false
          crud.cancelCU()
        }
      })
    },
    [CRUD.HOOK.afterAddCancel]() {
      this.detailRequestSeq += 1
      this.dialogLoading = false
    },
    [CRUD.HOOK.afterEditCancel]() {
      this.detailRequestSeq += 1
      this.dialogLoading = false
    },
    [CRUD.HOOK.beforeValidateCU]() {
      return !this.dialogLoading
    },
    [CRUD.HOOK.afterValidateCU](crud) {
      if (this.dialogLoading) {
        return false
      }
      if (!this.isBuiltInSuperAdminForm && crud.form.dataScope === 'CUSTOM' && this.deptDatas.length === 0) {
        this.activeDialogTab = 'basic'
        this.$message({
          message: '自定义数据权限至少需要选择一个部门',
          type: 'warning'
        })
        return false
      }
      crud.form.code = (crud.form.code || '').trim()
      crud.form.menuCount = undefined
      crud.form.userCount = undefined
      if (this.isBuiltInSuperAdminForm) {
        crud.form.deptIds = []
        crud.form.assignableRoleIds = undefined
        crud.form.menuIds = undefined
        crud.form.menus = undefined
      } else {
        crud.form.deptIds = crud.form.dataScope === 'CUSTOM' ? [...this.deptDatas] : []
        crud.form.assignableRoleIds = [...this.assignableRoleDatas]
        crud.form.menuIds = [...this.menuIds]
        crud.form.menus = undefined
      }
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
    handleMenuCheck(nodeData, checkedState) {
      if (this.isBuiltInSuperAdminForm || !nodeData || nodeData.id == null) {
        return
      }
      const checkedKeys = checkedState && Array.isArray(checkedState.checkedKeys) ? checkedState.checkedKeys : []
      const isChecked = checkedKeys.indexOf(nodeData.id) !== -1
      const selectedSet = new Set(this.menuIds)
      if (this.menuCascade) {
        const descendants = this.menuDescendantsMap[nodeData.id] || []
        if (isChecked) {
          selectedSet.add(nodeData.id)
          descendants.forEach(id => selectedSet.add(id))
          // 勾选子节点时向上自动补全祖先，避免仅勾选按钮/子菜单时上级菜单未关联
          let parentId = this.menuParentMap[nodeData.id]
          while (parentId != null) {
            selectedSet.add(parentId)
            parentId = this.menuParentMap[parentId]
          }
        } else {
          // 取消勾选节点时仅同步取消自身及全部下级，不误删仍被其他同级或自身使用的上级节点
          selectedSet.delete(nodeData.id)
          descendants.forEach(id => selectedSet.delete(id))
        }
      } else if (isChecked) {
        selectedSet.add(nodeData.id)
      } else {
        selectedSet.delete(nodeData.id)
      }
      this.menuIds = Array.from(selectedSet)
      if (this.$refs.menu) {
        this.$refs.menu.setCheckedKeys(this.menuIds)
      }
      this.menuSelectAll = this.allMenuIds.length > 0 && this.menuIds.length === this.allMenuIds.length
    },
    clearMenuSelection() {
      this.menuIds = []
      this.menuSelectAll = false
      if (this.$refs.menu) {
        this.$refs.menu.setCheckedKeys([])
      }
    },
    getDepts() {
      getDepts({ enabled: true }).then(res => {
        const data = normalizeDeptNodes(res.content || [])
        this.depts = data
        this.deptCacheData = flattenTreeNodes(data)
        this.deptExpandedKeys = []
        this.deptSelectKey += 1
      })
    },
    getSupDepts(ids) {
      getDeptSuperior(ids).then(res => {
        const data = normalizeDeptNodes(res.content || [])
        this.depts = data
        this.deptCacheData = flattenTreeNodes(data)
        this.deptExpandedKeys = collectExpandedKeys(data)
        this.deptSelectKey += 1
      })
    },
    loadDepts(node, resolve) {
      if (node.level === 0) {
        resolve(this.depts)
        return
      }
      if (node.data && Array.isArray(node.data.children) && node.data.children.length > 0) {
        resolve(node.data.children)
        return
      }
      if (!node.data || !node.data.hasChildren) {
        resolve([])
        return
      }
      getDepts({ enabled: true, pid: node.data.id }).then(res => {
        const children = normalizeDeptNodes(res.content || [])
        this.deptCacheData = [...this.deptCacheData, ...flattenTreeNodes(children)]
        resolve(children)
      }).catch(() => {
        resolve([])
      })
    },
    handleDeptCheck(nodeData, checkedState) {
      if (!this.cascadeDeptChildren || !nodeData || nodeData.id == null) {
        return
      }
      const treeRef = this.$refs.deptSelect
      if (!treeRef || typeof treeRef.getNode !== 'function') {
        return
      }
      const treeNode = treeRef.getNode(nodeData.id)
      const descendants = collectDescendantIds(treeNode)
      if (!descendants.length) {
        return
      }
      const checkedKeys = checkedState && Array.isArray(checkedState.checkedKeys) ? checkedState.checkedKeys : []
      const isChecked = checkedKeys.includes(nodeData.id)
      const nextSet = new Set(this.deptDatas)
      if (isChecked) {
        nextSet.add(nodeData.id)
        descendants.forEach(id => nextSet.add(id))
      } else {
        nextSet.delete(nodeData.id)
        descendants.forEach(id => nextSet.delete(id))
      }
      this.deptDatas = Array.from(nextSet)
    },
    checkboxT(row) {
      return this.isAdmin && (!row || row.code !== 'super_admin')
    }
  }
}
</script>

<style lang="scss" scoped>
.role-dialog-form :deep(.el-form-item__label) {
  padding-right: 10px;
}

.role-dialog-tabs {
  margin-top: -10px;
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
  width: 100%;
  margin-top: 4px;
  font-size: 12px;
  color: #909399;
  line-height: 1.45;
}

.custom-dept-toolbar {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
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
  gap: 8px;
  min-height: 28px;
  margin-bottom: 8px;
}

.menu-tree-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;

  :deep(.el-checkbox) {
    margin-right: 0;
  }
}

.menu-tree-node {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  padding-right: 6px;
}

.menu-tree-node-main {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.menu-tree-node-label {
  font-size: 13px;
  color: #303133;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.menu-tree-type-tag {
  height: 18px;
  line-height: 16px;
  padding: 0 5px;
  font-size: 11px;
  flex-shrink: 0;
}

.menu-tree-perm {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 11.5px;
  color: #909399;
  flex-shrink: 0;
}

.menu-tree-box {
  min-height: 200px;
  max-height: 320px;
  overflow-y: auto;
  padding: 8px 10px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  background: #ffffff;
}

.assignable-count-tip {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
}

.user-count-link {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
  transition: opacity 0.15s ease;

  &:hover {
    opacity: 0.8;
  }
}

.user-count-empty {
  cursor: pointer;
  font-size: 12.5px;
  color: #94a3b8;
  transition: color 0.15s ease;

  &:hover {
    color: var(--theme-color, #1677ff);
  }
}

.role-row-actions {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;

  .role-action-btn {
    font-size: 13px;
    padding: 2px 3px;
    margin-left: 0;
  }
}
</style>

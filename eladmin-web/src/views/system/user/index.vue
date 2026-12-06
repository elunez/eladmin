<template>
  <div class="app-container user-page-container">
    <div class="user-split-layout" :class="{ 'is-dept-collapsed': deptCollapsed }">
      <!-- 左侧组织机构面板 -->
      <div class="dept-panel">
        <div class="dept-panel-header">
          <span class="dept-panel-title">
            <i class="el-icon-office-building" />
            <span>组织机构</span>
          </span>
          <div class="dept-panel-actions">
            <el-tooltip content="刷新组织机构" placement="top">
              <i class="el-icon-refresh dept-action-icon" @click="refreshDepts" />
            </el-tooltip>
          </div>
        </div>
        <div class="dept-search-box">
          <el-input
            v-model="deptName"
            clearable
            size="small"
            placeholder="请输入部门名称"
            prefix-icon="el-icon-search"
            @input="getDeptDatas"
          />
        </div>
        <div class="dept-tree-wrap">
          <el-tree
            :key="deptTreeKey"
            :data="deptDatas"
            :load="getDeptDatas"
            :props="defaultProps"
            :expand-on-click-node="false"
            highlight-current
            lazy
            @node-click="handleNodeClick"
          >
            <span slot-scope="{ node, data }" class="dept-tree-node">
              <i
                :class="data.leaf ? 'el-icon-document dept-node-leaf' : (node.expanded ? 'el-icon-folder-opened dept-node-folder' : 'el-icon-folder dept-node-folder')"
              />
              <span class="dept-node-label" :title="node.label">{{ node.label }}</span>
            </span>
          </el-tree>
        </div>
      </div>

      <!-- 折叠分割把手 -->
      <div class="dept-divider">
        <el-tooltip :content="deptCollapsed ? '展开组织机构' : '收起组织机构'" placement="right">
          <button
            type="button"
            class="dept-toggle-btn"
            @click="toggleDeptPanel"
          >
            <i :class="deptCollapsed ? 'el-icon-d-arrow-right' : 'el-icon-d-arrow-left'" />
          </button>
        </el-tooltip>
      </div>

      <!-- 右侧用户数据区 -->
      <div class="user-main-panel">
        <!--工具栏-->
        <div class="head-container">
          <div v-if="crud.props.searchToggle" class="search-bar">
            <div class="search-field">
              <span class="el-form-item-label">用户搜索</span>
              <el-input
                v-model="query.blurry"
                clearable
                size="small"
                placeholder="输入名称或邮箱搜索"
                style="width: 200px;"
                class="filter-item"
                @keyup.enter.native="crud.toQuery"
              />
            </div>
            <div class="search-field">
              <span class="el-form-item-label">状态</span>
              <el-select
                v-model="query.enabled"
                clearable
                size="small"
                placeholder="用户状态"
                class="filter-item"
                style="width: 115px"
                @change="crud.toQuery"
              >
                <el-option
                  v-for="item in enabledTypeOptions"
                  :key="item.key"
                  :label="item.display_name"
                  :value="item.key"
                />
              </el-select>
            </div>
            <div class="search-field">
              <span class="el-form-item-label">创建时间</span>
              <date-range-picker v-model="query.createTime" range-separator="-" class="date-item" />
            </div>
            <div class="search-field">
              <rrOperation />
            </div>
          </div>
          <crudOperation show="" :permission="permission">
            <el-button
              slot="beforeDownload"
              v-permission="permission.add"
              class="filter-item"
              size="small"
              type="primary"
              plain
              icon="el-icon-upload2"
              @click="openImportDialog"
            >导入</el-button>
            <el-button
              slot="right"
              v-permission="permission.resetPwd"
              :disabled="!canBatchResetPwd || showResetPasswords"
              :loading="resetPwdLoading"
              class="filter-item"
              size="small"
              type="info"
              plain
              icon="el-icon-refresh-left"
              @click="resetPwd(crud.selections)"
            >重置密码
            </el-button>
          </crudOperation>
        </div>
        <!--新增/编辑表单渲染-->
        <el-dialog append-to-body :close-on-click-modal="false" :before-close="crud.cancelCU" :visible.sync="crud.status.cu > 0" :title="crud.status.title" width="600px">
          <el-form ref="form" :model="form" :rules="rules" size="small" label-width="76px">
            <el-row :gutter="16" class="dialog-grid-row">
              <el-col :span="12">
                <el-form-item label="用户名" prop="username">
                  <el-input v-model="form.username" @keydown.native="keydown($event)" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="电话" prop="phone">
                  <el-input v-model.number="form.phone" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="昵称" prop="nickName">
                  <el-input v-model="form.nickName" @keydown.native="keydown($event)" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="邮箱" prop="email">
                  <el-input v-model="form.email" />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="部门" prop="dept.id">
                  <treeselect
                    v-model="form.dept.id"
                    :options="depts"
                    :load-options="loadDepts"
                    :disabled="form.id === user.id && !isAdmin"
                    style="width: 100%"
                    placeholder="选择部门"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="岗位" prop="jobDatas" class="is-required">
                  <el-select
                    v-model="jobDatas"
                    style="width: 100%"
                    multiple
                    placeholder="请选择"
                  >
                    <el-option
                      v-for="item in jobs"
                      :key="item.id"
                      :label="item.name"
                      :value="item.id"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="性别">
                  <el-radio-group v-model="form.gender">
                    <el-radio label="男">男</el-radio>
                    <el-radio label="女">女</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="状态">
                  <el-radio-group v-model="form.enabled" :disabled="form.id === user.id">
                    <el-radio
                      v-for="item in dict.user_status"
                      :key="item.id"
                      :label="item.value"
                    >{{ item.label }}</el-radio>
                  </el-radio-group>
                </el-form-item>
              </el-col>
              <el-col v-if="form.id == null && canAssignInitialRoles" :span="24">
                <el-form-item style="margin-bottom: 0;" label="初始角色">
                  <el-select
                    v-model="roleDatas"
                    style="width: 100%"
                    multiple
                    clearable
                    placeholder="可选，仅显示当前账号允许分配的角色"
                  >
                    <el-option
                      v-for="item in assignableRoles"
                      :key="item.id"
                      :label="item.name"
                      :value="item.id"
                    />
                  </el-select>
                </el-form-item>
              </el-col>
              <el-col v-else-if="form.id != null" :span="24">
                <el-form-item style="margin-bottom: 0;" label="角色">
                  <span class="role-readonly-tip">
                    {{ formatRoleNames(form.roles) }}（角色变更请使用独立的“分配角色”操作）
                  </span>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
          <div slot="footer" class="dialog-footer">
            <el-button type="text" @click="crud.cancelCU">取消</el-button>
            <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
          </div>
        </el-dialog>
        <!--独立分配角色弹窗-->
        <el-dialog
          append-to-body
          :close-on-click-modal="false"
          :visible.sync="assignDialogVisible"
          title="分配角色"
          width="480px"
        >
          <el-form label-width="76px" size="small">
            <el-form-item label="目标用户">
              <span>{{ assignTarget.username }}</span>
              <span v-if="assignTarget.dept && assignTarget.dept.name" class="assign-dept-tag">
                （{{ assignTarget.dept.name }}）
              </span>
            </el-form-item>
            <el-form-item label="分配角色">
              <el-select
                v-model="assignRoleIds"
                multiple
                clearable
                style="width: 100%"
                placeholder="请选择允许分配的角色"
              >
                <el-option
                  v-for="item in assignableRoles"
                  :key="item.id"
                  :label="item.name"
                  :value="item.id"
                />
              </el-select>
              <div class="assign-role-hint">仅显示当前账号允许分配的角色。</div>
            </el-form-item>
          </el-form>
          <div slot="footer" class="dialog-footer">
            <el-button type="text" @click="assignDialogVisible = false">取消</el-button>
            <el-button :loading="assignLoading" type="primary" @click="submitAssignRoles">保存</el-button>
          </div>
        </el-dialog>
        <!--表格渲染-->
        <el-table ref="table" v-loading="crud.loading" :data="crud.data" class="user-data-table" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
          <el-table-column :selectable="checkboxT" type="selection" width="48" fixed="left" />
          <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" fixed="left" />
          <el-table-column :show-overflow-tooltip="true" prop="username" width="120" label="用户名" fixed="left" />
          <el-table-column :show-overflow-tooltip="true" prop="nickName" min-width="120" label="昵称" />
          <el-table-column prop="gender" width="60" align="center" label="性别" />
          <el-table-column :show-overflow-tooltip="true" prop="phone" width="125" label="电话" />
          <el-table-column :show-overflow-tooltip="true" min-width="190" prop="email" label="邮箱" />
          <el-table-column :show-overflow-tooltip="true" prop="dept" min-width="100" label="部门">
            <template slot-scope="scope">
              <span>{{ scope.row.dept ? scope.row.dept.name : '-' }}</span>
            </template>
          </el-table-column>
          <el-table-column width="90" align="center" label="角色">
            <template slot-scope="scope">
              <el-tooltip
                v-if="getRoleNames(scope.row.roles).length > 0"
                :content="formatRoleNames(scope.row.roles)"
                placement="top"
              >
                <span class="user-role-count">{{ getRoleNames(scope.row.roles).length }} 个</span>
              </el-tooltip>
              <span v-else class="user-role-empty">未分配</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" align="center" width="72" prop="enabled">
            <template slot-scope="scope">
              <el-switch
                v-model="scope.row.enabled"
                :disabled="user.id === scope.row.id || scope.row.canEdit === false"
                inactive-color="#dcdfe6"
                @change="changeEnabled(scope.row, scope.row.enabled)"
              />
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="createTime" width="165" label="创建日期" />
          <el-table-column
            v-if="checkPer(['admin','user:edit','user:del','user:assignRole'])"
            label="操作"
            width="228"
            align="center"
            fixed="right"
          >
            <template slot-scope="scope">
              <div class="user-row-actions">
                <el-button
                  v-permission="permission.assignRole"
                  :disabled="scope.row.canAssignRole === false"
                  size="mini"
                  type="text"
                  icon="el-icon-user"
                  class="user-action-btn"
                  @click.stop="openAssignRoleDialog(scope.row)"
                >分配角色</el-button>
                <udOperation
                  :data="scope.row"
                  :permission="permission"
                  :disabled-edit="scope.row.canEdit === false"
                  :disabled-dle="scope.row.id === user.id || scope.row.canDelete === false"
                />
              </div>
            </template>
          </el-table-column>
        </el-table>
        <!--分页组件-->
        <pagination />
        <el-dialog
          title="密码重置结果"
          :visible.sync="showResetPasswords"
          :close-on-click-modal="false"
          append-to-body
          width="520px"
          @close="resetPasswords = []"
        >
          <p>新密码仅在此处显示。请分别通过安全渠道告知对应用户。</p>
          <el-table :data="resetPasswords" row-key="username" max-height="350">
            <el-table-column prop="username" label="用户名" width="150" />
            <el-table-column prop="password" label="新密码" />
          </el-table>
        </el-dialog>
        <import-dialog
          :visible.sync="importDialogVisible"
          :can-update="canImportUpdate"
          @success="handleImportSuccess"
        />
      </div>
    </div>
  </div>
</template>

<script>
import crudUser from '@/api/system/user'
import { isvalidPhone } from '@/utils/validate'
import { getDepts, getDeptSuperior } from '@/api/system/dept'
import { getAssignable } from '@/api/system/role'
import { getAllJob } from '@/api/system/job'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import udOperation from '@crud/UD.operation'
import pagination from '@crud/Pagination'
import DateRangePicker from '@/components/DateRangePicker'
import ImportDialog from './ImportDialog'
import Treeselect from '@riophae/vue-treeselect'
import { mapGetters } from 'vuex'
import '@riophae/vue-treeselect/dist/vue-treeselect.css'
import { LOAD_CHILDREN_OPTIONS } from '@riophae/vue-treeselect'

const defaultForm = {
  id: null,
  username: null,
  nickName: null,
  gender: '男',
  email: null,
  enabled: 'false',
  roles: [],
  jobs: [],
  dept: { id: null },
  phone: null
}
export default {
  name: 'User',
  components: { Treeselect, crudOperation, rrOperation, udOperation, pagination, DateRangePicker, ImportDialog },
  cruds() {
    return CRUD({ title: '用户', url: 'api/users', crudMethod: { ...crudUser }})
  },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  // 数据字典
  dicts: ['user_status'],
  data() {
    // 自定义验证
    const validPhone = (rule, value, callback) => {
      if (!value) {
        callback(new Error('请输入电话号码'))
      } else if (!isvalidPhone(value)) {
        callback(new Error('请输入正确的11位手机号码'))
      } else {
        callback()
      }
    }
    return {
      deptCollapsed: false,
      deptTreeKey: 0,
      resetPwdLoading: false,
      showResetPasswords: false,
      resetPasswords: [],
      assignDialogVisible: false,
      assignLoading: false,
      assignTarget: {},
      assignRoleIds: [],
      importDialogVisible: false,
      dialogDeptPermission: 'user:add',
      height: document.documentElement.clientHeight - 180 + 'px;',
      deptName: '',
      depts: [],
      deptDatas: [],
      jobs: [],
      assignableRoles: [],
      jobDatas: [],
      roleDatas: [],
      defaultProps: { children: 'children', label: 'name', isLeaf: 'leaf' },
      permission: {
        add: ['admin', 'user:add'],
        edit: ['admin', 'user:edit'],
        del: ['admin', 'user:del'],
        assignRole: ['admin', 'user:assignRole'],
        resetPwd: ['admin', 'user:resetPwd']
      },
      enabledTypeOptions: [
        { key: 'true', display_name: '激活' },
        { key: 'false', display_name: '锁定' }
      ],
      rules: {
        username: [
          { required: true, message: '请输入用户名', trigger: 'blur' },
          { min: 2, max: 20, message: '长度在 2 到 20 个字符', trigger: 'blur' }
        ],
        nickName: [
          { required: true, message: '请输入用户昵称', trigger: 'blur' },
          { min: 2, max: 20, message: '长度在 2 到 20 个字符', trigger: 'blur' }
        ],
        email: [
          { required: true, message: '请输入邮箱地址', trigger: 'blur' },
          { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
        ],
        phone: [
          { required: true, trigger: 'blur', validator: validPhone }
        ],
        'dept.id': [
          { required: true, message: '部门不能为空', trigger: 'blur' }
        ],
        jobDatas: [
          {
            validator: (rule, value, callback) => {
              const currentJobs = this.jobDatas
              if (!currentJobs || currentJobs.length === 0) {
                callback(new Error('请选择至少一个岗位'))
              } else {
                callback()
              }
            },
            trigger: 'change'
          }
        ]
      }
    }
  },
  computed: {
    ...mapGetters([
      'user'
    ]),
    isAdmin() {
      return Boolean(this.user && this.user.isAdmin) || this.checkPer(['admin'])
    },
    canAssignInitialRoles() {
      return this.checkPer(this.permission.assignRole)
    },
    canBatchResetPwd() {
      return this.crud.selections.length > 0 &&
        this.crud.selections.every(row => row.canResetPwd !== false)
    },
    canImportUpdate() {
      return this.checkPer(this.permission.edit)
    }
  },
  deactivated() {
    this.showResetPasswords = false
    this.resetPasswords = []
    this.assignDialogVisible = false
  },
  created() {
    this.crud.msg.add = '新增成功，默认密码：123456'
  },
  mounted: function() {
    const that = this
    window.onresize = function temp() {
      that.height = document.documentElement.clientHeight - 180 + 'px;'
    }
  },
  methods: {
    getRoleNames(roles) {
      if (!roles || !roles.length) {
        return []
      }
      return roles.map(item => item.name).filter(Boolean)
    },
    formatRoleNames(roles) {
      const names = this.getRoleNames(roles)
      if (!names.length) {
        return '未分配'
      }
      return names.join('、')
    },
    // 禁止输入空格
    keydown(e) {
      if (e.keyCode === 32) {
        e.returnValue = false
      }
    },
    // 新增与编辑前做的操作
    [CRUD.HOOK.afterToCU](crud, form) {
      this.dialogDeptPermission = form.id == null ? 'user:add' : 'user:edit'
      if (form.id == null) {
        this.getDepts(this.dialogDeptPermission)
        if (this.canAssignInitialRoles) {
          this.loadAssignableRoles()
        }
      } else {
        this.getSupDepts(form.dept.id, this.dialogDeptPermission)
      }
      this.getJobs()
      form.enabled = form.enabled.toString()
    },
    // 新增前将多选的值设置为空
    [CRUD.HOOK.beforeToAdd]() {
      this.jobDatas = []
      this.roleDatas = []
    },
    // 初始化编辑时候的岗位（角色变更独立到分配角色弹窗）
    [CRUD.HOOK.beforeToEdit](crud, form) {
      this.jobDatas = (form.jobs || []).map(job => job.id)
      this.roleDatas = []
    },
    // 提交前组装数据
    [CRUD.HOOK.afterValidateCU](crud) {
      crud.form.jobs = this.jobDatas.map(id => ({ id }))
      if (crud.form.id == null) {
        crud.form.roles = this.canAssignInitialRoles
          ? this.roleDatas.map(id => ({ id }))
          : []
      } else {
        crud.form.roles = undefined
      }
      return true
    },
    // 折叠/展开组织机构面板并重算表格固定列布局
    toggleDeptPanel() {
      this.deptCollapsed = !this.deptCollapsed
      this.$nextTick(() => {
        setTimeout(() => {
          if (this.$refs.table) {
            this.$refs.table.doLayout()
          }
        }, 250)
      })
    },
    // 刷新左侧部门树
    refreshDepts() {
      this.deptName = ''
      this.query.deptId = null
      this.deptDatas = []
      this.deptTreeKey += 1
      this.crud.toQuery()
    },
    // 获取左侧部门数据（严格使用 user:list 权限场景）
    getDeptDatas(node, resolve) {
      const params = { permission: 'user:list' }
      if (typeof node !== 'object') {
        if (node) {
          params['name'] = node
        }
      } else if (node.level !== 0) {
        params['pid'] = node.data.id
      }
      setTimeout(() => {
        getDepts(params).then(res => {
          if (resolve) {
            resolve(res.content)
          } else {
            this.deptDatas = res.content
          }
        })
      }, 100)
    },
    getDepts(permission) {
      getDepts({ enabled: true, permission }).then(res => {
        this.depts = res.content.map(function(obj) {
          if (obj.hasChildren) {
            obj.children = null
          }
          return obj
        })
      })
    },
    getSupDepts(deptId, permission) {
      getDeptSuperior(deptId, false, permission).then(res => {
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
    // 获取弹窗内部门数据
    loadDepts({ action, parentNode, callback }) {
      if (action === LOAD_CHILDREN_OPTIONS) {
        getDepts({ enabled: true, pid: parentNode.id, permission: this.dialogDeptPermission }).then(res => {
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
    // 切换部门筛选
    handleNodeClick(data) {
      this.query.deptId = data.id
      this.crud.toQuery()
    },
    // 改变状态
    changeEnabled(data, val) {
      this.$confirm('此操作将 "' + this.dict.label.user_status[val] + '" ' + data.username + ', 是否继续？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        crudUser.edit(data).then(() => {
          this.crud.notify(this.dict.label.user_status[val] + '成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
        }).catch(() => {
          data.enabled = !data.enabled
        })
      }).catch(() => {
        data.enabled = !data.enabled
      })
    },
    // 加载当前操作者允许分配的白名单角色
    loadAssignableRoles() {
      return getAssignable().then(res => {
        this.assignableRoles = res || []
      }).catch(() => {
        this.assignableRoles = []
      })
    },
    // 打开独立分配角色弹窗
    openAssignRoleDialog(row) {
      this.assignTarget = row
      this.assignRoleIds = (row.roles || []).map(item => item.id)
      this.loadAssignableRoles().then(() => {
        this.assignDialogVisible = true
      })
    },
    // 保存独立分配的角色
    submitAssignRoles() {
      if (this.assignLoading || !this.assignTarget.id) return
      this.assignLoading = true
      crudUser.assignRoles(this.assignTarget.id, this.assignRoleIds).then(() => {
        this.crud.notify('角色分配成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
        this.assignDialogVisible = false
        this.crud.refresh()
      }).catch(() => {
        // 错误由全局拦截器提示
      }).finally(() => {
        this.assignLoading = false
      })
    },
    // 获取弹窗内岗位数据
    getJobs() {
      getAllJob().then(res => {
        this.jobs = res.content
      }).catch(() => { })
    },
    checkboxT(row) {
      return row.id !== this.user.id && (row.canDelete !== false || row.canResetPwd !== false)
    },
    async resetPwd(users) {
      if (this.resetPwdLoading || !users.length) return
      this.resetPwdLoading = true
      const route = this.$route
      try {
        await this.$confirm(`确认重置 ${users.length} 位用户的密码吗？每位用户将获得不同的新密码。`, '提示', {
          confirmButtonText: '确定',
          cancelButtonText: '取消',
          type: 'warning'
        })
        const results = await crudUser.resetPwd(users.map(user => user.id))
        if (this.$route === route) {
          this.resetPasswords = results
          this.showResetPasswords = true
        }
      } catch {
        // 确认框取消和请求错误由对应组件处理。
      } finally {
        this.resetPwdLoading = false
      }
    },
    openImportDialog() {
      this.importDialogVisible = true
    },
    handleImportSuccess() {
      this.crud.refresh()
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.user-page-container {
  padding: 0 28px 0 0;
  flex: 1;
  display: flex;
  flex-direction: column;
}

.user-split-layout {
  flex: 1;
  display: flex;
  align-items: stretch;

  &.is-dept-collapsed {
    .dept-panel {
      width: 0;
      padding: 0;
      overflow: hidden;
      opacity: 0;
      border-right-color: transparent;
    }

    .user-main-panel {
      padding-left: 20px;
    }
  }
}

.dept-panel {
  width: 220px;
  flex-shrink: 0;
  padding: 16px 14px 16px 18px;
  border-right: 1px solid #ebeef5;
  background: #ffffff;
  transition: width 0.22s ease, padding 0.22s ease, opacity 0.18s ease;
  display: flex;
  flex-direction: column;
}

.dept-panel-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;

  .dept-panel-title {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 14px;
    font-weight: 600;
    color: #1f2937;

    i {
      color: var(--theme-color, #1677ff);
      font-size: 15px;
    }
  }

  .dept-panel-actions {
    display: inline-flex;
    align-items: center;
    gap: 4px;
  }

  .dept-action-icon {
    width: 26px;
    height: 26px;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    border-radius: 6px;
    color: #6b7280;
    cursor: pointer;
    font-size: 14px;
    transition: background-color 0.2s ease, color 0.2s ease;

    &:hover {
      background-color: #f3f6fa;
      color: var(--theme-color, #1677ff);
    }
  }
}

.dept-search-box {
  margin-bottom: 12px;
}

.dept-tree-wrap {
  flex: 1;
  overflow-y: auto;
}

.dept-tree-node {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex: 1;

  .dept-node-folder {
    color: #f59e0b;
    font-size: 14px;
    flex-shrink: 0;
  }

  .dept-node-leaf {
    color: #94a3b8;
    font-size: 13px;
    flex-shrink: 0;
  }

  .dept-node-label {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
}

.dept-divider {
  position: relative;
  width: 0;
  flex-shrink: 0;

  .dept-toggle-btn {
    position: absolute;
    top: 210px;
    left: -12px;
    z-index: 3;
    width: 24px;
    height: 36px;
    padding: 0;
    border: 1px solid #e5e7eb;
    border-radius: 6px;
    background: #ffffff;
    color: #9ca3af;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    box-shadow: 0 2px 6px rgba(15, 23, 42, 0.06);
    transition: color 0.2s ease, border-color 0.2s ease, background-color 0.2s ease;

    &:hover {
      color: var(--theme-color, #1677ff);
      border-color: var(--theme-color-border, #b3d4ff);
      background-color: var(--theme-color-light, #f0f7ff);
    }
  }
}

.user-main-panel {
  flex: 1;
  min-width: 0;
  padding: 16px 0 20px 20px;
}

.search-bar {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  column-gap: 4px;

  .search-field {
    display: inline-flex;
    align-items: center;
    flex-shrink: 0;
  }
}

.user-row-actions {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;

  .user-action-btn {
    font-size: 13px;
    padding: 2px 3px;
    margin-left: 0;
  }
}

.user-role-count {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
}

.user-role-empty {
  color: #909399;
}

.role-readonly-tip {
  color: #606266;
  font-size: 12px;
}

.assign-dept-tag {
  color: #909399;
  font-size: 12px;
}

.assign-role-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
}

.dialog-grid-row {
  display: flex;
  flex-wrap: wrap;
}

@media (max-width: 768px) {
  .user-page-container {
    padding: 16px;
  }

  .user-split-layout {
    flex-direction: column;
  }

  .dept-panel {
    width: 100%;
    padding: 0 0 14px;
    border-right: none;
    border-bottom: 1px solid #ebeef5;
  }

  .dept-divider {
    display: none;
  }

  .user-main-panel {
    padding: 14px 0 0;
  }
}
</style>

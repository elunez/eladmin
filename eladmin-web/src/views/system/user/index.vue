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
              slot="right"
              v-permission="permission.edit"
              :disabled="crud.selections.length === 0 || showResetPasswords"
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
        <!--表单渲染-->
        <el-dialog append-to-body :close-on-click-modal="false" :before-close="crud.cancelCU" :visible.sync="crud.status.cu > 0" :title="crud.status.title" width="555px">
          <el-form ref="form" :inline="true" :model="form" :rules="rules" size="small" label-width="66px">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" @keydown.native="keydown($event)" />
            </el-form-item>
            <el-form-item label="电话" prop="phone">
              <el-input v-model.number="form.phone" />
            </el-form-item>
            <el-form-item label="昵称" prop="nickName">
              <el-input v-model="form.nickName" @keydown.native="keydown($event)" />
            </el-form-item>
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" />
            </el-form-item>
            <el-form-item label="部门" prop="dept.id">
              <treeselect
                v-model="form.dept.id"
                :options="depts"
                :load-options="loadDepts"
                style="width: 173px"
                placeholder="选择部门"
              />
            </el-form-item>
            <el-form-item label="岗位" prop="jobDatas" class="is-required">
              <el-select
                v-model="jobDatas"
                style="width: 172px"
                multiple
                placeholder="请选择"
                @remove-tag="deleteTag"
                @change="changeJob"
              >
                <el-option
                  v-for="item in jobs"
                  :key="item.name"
                  :label="item.name"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
            <el-form-item label="性别">
              <el-radio-group v-model="form.gender" style="width: 178px">
                <el-radio label="男">男</el-radio>
                <el-radio label="女">女</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item label="状态">
              <el-radio-group v-model="form.enabled" :disabled="form.id === user.id">
                <el-radio
                  v-for="item in dict.user_status"
                  :key="item.id"
                  :label="item.value"
                >{{ item.label }}</el-radio>
              </el-radio-group>
            </el-form-item>
            <el-form-item style="margin-bottom: 0;" label="角色" prop="roleDatas" class="is-required">
              <el-select
                v-model="roleDatas"
                :disabled="form.id === user.id"
                style="width: 426px"
                multiple
                placeholder="请选择"
                @remove-tag="deleteTag"
                @change="changeRole"
              >
                <el-option
                  v-for="item in roles"
                  :key="item.name"
                  :disabled="level !== 1 && item.level <= level"
                  :label="item.name"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
          </el-form>
          <div slot="footer" class="dialog-footer">
            <el-button type="text" @click="crud.cancelCU">取消</el-button>
            <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
          </div>
        </el-dialog>
        <!--表格渲染-->
        <el-table ref="table" v-loading="crud.loading" :data="crud.data" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
          <el-table-column :selectable="checkboxT" type="selection" width="44" />
          <el-table-column :show-overflow-tooltip="true" prop="username" min-width="70" label="用户名" />
          <el-table-column :show-overflow-tooltip="true" prop="nickName" min-width="70" label="昵称" />
          <el-table-column prop="gender" width="52" align="center" label="性别" />
          <el-table-column :show-overflow-tooltip="true" prop="phone" width="112" label="电话" />
          <el-table-column :show-overflow-tooltip="true" min-width="156" prop="email" label="邮箱" />
          <el-table-column :show-overflow-tooltip="true" prop="dept" min-width="72" label="部门">
            <template slot-scope="scope">
              <div>{{ scope.row.dept.name }}</div>
            </template>
          </el-table-column>
          <el-table-column label="状态" align="center" width="68" prop="enabled">
            <template slot-scope="scope">
              <el-switch
                v-model="scope.row.enabled"
                :disabled="user.id === scope.row.id"
                inactive-color="#dcdfe6"
                @change="changeEnabled(scope.row, scope.row.enabled)"
              />
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="createTime" width="162" label="创建日期" />
          <el-table-column
            v-if="checkPer(['admin','user:edit','user:del'])"
            label="操作"
            width="134"
            align="center"
            fixed="right"
          >
            <template slot-scope="scope">
              <udOperation
                :data="scope.row"
                :permission="permission"
                :disabled-dle="scope.row.id === user.id"
              />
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
      </div>
    </div>
  </div>
</template>

<script>
import crudUser from '@/api/system/user'
import { isvalidPhone } from '@/utils/validate'
import { getDepts, getDeptSuperior } from '@/api/system/dept'
import { getAll, getLevel } from '@/api/system/role'
import { getAllJob } from '@/api/system/job'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import udOperation from '@crud/UD.operation'
import pagination from '@crud/Pagination'
import DateRangePicker from '@/components/DateRangePicker'
import Treeselect from '@riophae/vue-treeselect'
import { mapGetters } from 'vuex'
import '@riophae/vue-treeselect/dist/vue-treeselect.css'
import { LOAD_CHILDREN_OPTIONS } from '@riophae/vue-treeselect'
let userRoles = []
let userJobs = []
const defaultForm = { id: null, username: null, nickName: null, gender: '男', email: null, enabled: 'false', roles: [], jobs: [], dept: { id: null }, phone: null }
export default {
  name: 'User',
  components: { Treeselect, crudOperation, rrOperation, udOperation, pagination, DateRangePicker },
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
      height: document.documentElement.clientHeight - 180 + 'px;',
      deptName: '', depts: [], deptDatas: [], jobs: [], level: 3, roles: [],
      jobDatas: [], roleDatas: [], // 多选时使用
      defaultProps: { children: 'children', label: 'name', isLeaf: 'leaf' },
      permission: {
        add: ['admin', 'user:add'],
        edit: ['admin', 'user:edit'],
        del: ['admin', 'user:del']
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
              value = this.jobDatas
              if (!value || value.length === 0) {
                callback(new Error('请选择至少一个岗位'))
              } else {
                callback()
              }
            },
            trigger: 'change'
          }
        ],
        roleDatas: [
          {
            validator: (rule, value, callback) => {
              value = this.roleDatas
              if (!value || value.length === 0) {
                callback(new Error('请选择至少一个角色'))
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
    ])
  },
  deactivated() {
    this.showResetPasswords = false
    this.resetPasswords = []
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
    // 禁止输入空格
    keydown(e) {
      if (e.keyCode === 32) {
        e.returnValue = false
      }
    },
    changeRole(value) {
      userRoles = []
      value.forEach(function(data, index) {
        const role = { id: data }
        userRoles.push(role)
      })
    },
    changeJob(value) {
      userJobs = []
      value.forEach(function(data, index) {
        const job = { id: data }
        userJobs.push(job)
      })
    },
    deleteTag(value) {
      userRoles.forEach(function(data, index) {
        if (data.id === value) {
          userRoles.splice(index, value)
        }
      })
    },
    // 新增与编辑前做的操作
    [CRUD.HOOK.afterToCU](crud, form) {
      this.getRoles()
      if (form.id == null) {
        this.getDepts()
      } else {
        this.getSupDepts(form.dept.id)
      }
      this.getRoleLevel()
      this.getJobs()
      form.enabled = form.enabled.toString()
    },
    // 新增前将多选的值设置为空
    [CRUD.HOOK.beforeToAdd]() {
      this.jobDatas = []
      this.roleDatas = []
    },
    // 初始化编辑时候的角色与岗位
    [CRUD.HOOK.beforeToEdit](crud, form) {
      this.getJobs(this.form.dept.id)
      this.jobDatas = []
      this.roleDatas = []
      userRoles = []
      userJobs = []
      const _this = this
      form.roles.forEach(function(role, index) {
        _this.roleDatas.push(role.id)
        const rol = { id: role.id }
        userRoles.push(rol)
      })
      form.jobs.forEach(function(job, index) {
        _this.jobDatas.push(job.id)
        const data = { id: job.id }
        userJobs.push(data)
      })
    },
    // 提交前做的操作
    [CRUD.HOOK.afterValidateCU](crud) {
      crud.form.roles = userRoles
      crud.form.jobs = userJobs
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
    // 获取左侧部门数据
    getDeptDatas(node, resolve) {
      const sort = 'id,desc'
      const params = { sort: sort }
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
    getSupDepts(deptId) {
      getDeptSuperior(deptId).then(res => {
        const date = res.content
        this.buildDepts(date)
        this.depts = date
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
    // 切换部门
    handleNodeClick(data) {
      if (data.pid === 0) {
        this.query.deptId = null
      } else {
        this.query.deptId = data.id
      }
      this.crud.toQuery()
    },
    // 改变状态
    changeEnabled(data, val) {
      this.$confirm('此操作将 "' + this.dict.label.user_status[val] + '" ' + data.username + ', 是否继续？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        crudUser.edit(data).then(res => {
          this.crud.notify(this.dict.label.user_status[val] + '成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
        }).catch(() => {
          data.enabled = !data.enabled
        })
      }).catch(() => {
        data.enabled = !data.enabled
      })
    },
    // 获取弹窗内角色数据
    getRoles() {
      getAll().then(res => {
        this.roles = res
      }).catch(() => { })
    },
    // 获取弹窗内岗位数据
    getJobs() {
      getAllJob().then(res => {
        this.jobs = res.content
      }).catch(() => { })
    },
    // 获取权限级别
    getRoleLevel() {
      getLevel().then(res => {
        this.level = res.level
      }).catch(() => { })
    },
    checkboxT(row, rowIndex) {
      return row.id !== this.user.id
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
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.user-page-container {
  padding: 0 20px 0 0;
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

::v-deep .vue-treeselect__control,
::v-deep .vue-treeselect__placeholder,
::v-deep .vue-treeselect__single-value {
  height: 32px;
  line-height: 32px;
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

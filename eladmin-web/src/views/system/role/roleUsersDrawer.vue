<template>
  <div>
    <el-drawer
      v-model="drawerVisible"
      :with-header="true"
      :close-on-click-modal="true"
      append-to-body
      size="920px"
      class="role-users-drawer"
    >
      <template #header>
        <div class="drawer-title-bar">
          <span class="drawer-title-text">{{ role ? role.name : '角色关联用户' }}</span>
          <span v-if="role && role.code" class="drawer-code-pill">{{ role.code }}</span>
          <span class="drawer-count-text">共 {{ total }} 人</span>
        </div>
      </template>

      <div class="drawer-body">
        <el-alert
          v-if="!canManage"
          title="当前为只读视角：仅支持查看可见范围内的已关联用户，需具备分配角色权限且目标角色在可分配白名单内才可调整绑定。"
          type="info"
          show-icon
          :closable="false"
          style="margin-bottom: 12px;"
        />

        <!-- 工具栏 -->
        <div class="drawer-toolbar">
          <div class="drawer-filters">
            <el-input
              v-model="query.blurry"
              clearable
              size="small"
              placeholder="用户名、昵称、电话或邮箱"
              style="width: 210px;"
              @keyup.enter="handleSearch"
            />
            <el-select
              v-model="query.enabled"
              clearable
              size="small"
              placeholder="状态"
              style="width: 100px;"
              @change="handleSearch"
            >
              <el-option label="启用" :value="true" />
              <el-option label="停用" :value="false" />
            </el-select>
            <el-button size="small" type="primary" icon="Search" @click="handleSearch">搜索</el-button>
            <el-button size="small" icon="RefreshLeft" @click="resetQuery">重置</el-button>
          </div>
          <div v-if="canManage" class="drawer-actions">
            <el-button
              size="small"
              type="primary"
              plain
              icon="Plus"
              @click="openAddDialog"
            >添加用户</el-button>
            <el-button
              size="small"
              type="danger"
              plain
              icon="Close"
              :loading="batchCancelLoading"
              :disabled="selections.length === 0"
              @click="handleCancelBatch"
            >取消授权</el-button>
          </div>
        </div>

        <!-- 已关联用户表格 -->
        <el-table
          ref="table"
          v-loading="loading"
          :data="list"
          style="width: 100%;"
          @selection-change="handleSelectionChange"
        >
          <el-table-column v-if="canManage" type="selection" width="44" :selectable="row => Boolean(row.canCancel)" />
          <el-table-column type="index" :index="getAllocatedRowIndex" label="序号" width="54" />
          <el-table-column :show-overflow-tooltip="true" prop="username" min-width="115" label="用户名" />
          <el-table-column :show-overflow-tooltip="true" prop="nickName" min-width="105" label="昵称" />
          <el-table-column :show-overflow-tooltip="true" prop="deptName" width="95" label="部门">
            <template #default="scope">
              {{ scope.row.deptName || '-' }}
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="phone" width="120" label="手机号">
            <template #default="scope">
              {{ scope.row.phone || '-' }}
            </template>
          </el-table-column>
          <el-table-column prop="enabled" width="68" align="center" label="状态">
            <template #default="scope">
              <el-tag size="small" :type="scope.row.enabled ? 'success' : 'info'">
                {{ scope.row.enabled ? '启用' : '停用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="createTime" width="162" label="创建日期" />
          <el-table-column
            v-if="canManage"
            label="操作"
            width="88"
            align="center"
          >
            <template #default="scope">
              <el-button
                v-if="scope.row.canCancel"
                size="small"
                link
                type="danger"
                class="cancel-link-btn"
                @click="handleCancelSingle(scope.row)"
              >取消授权</el-button>
              <el-tooltip
                v-else
                :content="scope.row.cancelDisabledReason || '当前用户受权限保护，不可取消'"
                placement="top"
              >
                <span class="disabled-action-wrap">
                  <el-button size="small" link disabled>取消授权</el-button>
                </span>
              </el-tooltip>
            </template>
          </el-table-column>
        </el-table>

        <!-- 分页组件 -->
        <div class="pagination-wrapper">
          <el-pagination
            :current-page="page"
            :page-sizes="[10, 20, 50, 100]"
            :page-size="size"
            :total="total"
            background
            layout="total, sizes, prev, pager, next, jumper"
            @size-change="handleSizeChange"
            @current-change="handlePageChange"
          />
        </div>
      </div>
    </el-drawer>

    <!-- 添加待分配用户弹窗 -->
    <el-dialog
      v-model="addDialogVisible"
      append-to-body
      :close-on-click-modal="false"
      :title="`为「${role ? role.name : ''}」添加用户`"
      width="780px"
      top="6vh"
    >
      <div class="dialog-toolbar">
        <el-input
          v-model="addQuery.blurry"
          clearable
          size="small"
          placeholder="搜索用户名、昵称、电话或邮箱"
          style="width: 230px;"
          @keyup.enter="handleAddSearch"
        />
        <el-select
          v-model="addQuery.enabled"
          clearable
          size="small"
          placeholder="状态"
          style="width: 100px;"
          @change="handleAddSearch"
        >
          <el-option label="启用" :value="true" />
          <el-option label="停用" :value="false" />
        </el-select>
        <el-button size="small" type="primary" icon="Search" @click="handleAddSearch">搜索</el-button>
        <el-button size="small" icon="RefreshLeft" @click="resetAddQuery">重置</el-button>
      </div>

      <el-table
        ref="addTable"
        v-loading="addLoading"
        :data="addList"
        max-height="380"
        style="width: 100%;"
        @selection-change="handleAddSelectionChange"
      >
        <el-table-column type="selection" width="46" :selectable="row => row.canAssign !== false" />
        <el-table-column type="index" :index="getAddRowIndex" label="序号" width="60" />
        <el-table-column :show-overflow-tooltip="true" prop="username" width="120" label="用户名" />
        <el-table-column :show-overflow-tooltip="true" prop="nickName" min-width="110" label="昵称" />
        <el-table-column :show-overflow-tooltip="true" prop="deptName" width="115" label="部门">
          <template #default="scope">
            {{ scope.row.deptName || '-' }}
          </template>
        </el-table-column>
        <el-table-column :show-overflow-tooltip="true" prop="phone" width="120" label="手机号">
          <template #default="scope">
            {{ scope.row.phone || '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="enabled" width="84" align="center" label="状态">
          <template #default="scope">
            <el-tooltip
              v-if="scope.row.canAssign === false && scope.row.assignDisabledReason"
              :content="scope.row.assignDisabledReason"
              placement="top"
            >
              <el-tag size="small" type="warning">受限</el-tag>
            </el-tooltip>
            <el-tag v-else size="small" :type="scope.row.enabled ? 'success' : 'info'">
              {{ scope.row.enabled ? '启用' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrapper dialog-pagination-wrapper">
        <el-pagination
          :current-page="addPage"
          :page-sizes="[10, 20, 50]"
          :page-size="addSize"
          :total="addTotal"
          background
          layout="total, sizes, prev, pager, next"
          @size-change="handleAddSizeChange"
          @current-change="handleAddPageChange"
        />
      </div>

      <template #footer>
        <div class="dialog-footer dialog-footer-bar">
          <span class="dialog-selected-tip">已选择 {{ addSelections.length }} 位用户</span>
          <div>
            <el-button link @click="addDialogVisible = false">取消</el-button>
            <el-button
              :loading="assignSubmitting"
              :disabled="addSelections.length === 0"
              type="primary"
              @click="submitAssignUsers"
            >确认添加</el-button>
          </div>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import {
  getRoleUsers,
  getUnallocatedUsers,
  assignRoleUsers,
  cancelRoleUsers
} from '@/api/system/role'

/**
 * 角色关联用户管理抽屉（支持已关联用户反查、批量添加与取消授权）
 */
export default {
  name: 'RoleUsersDrawer',
  props: {
    visible: {
      type: Boolean,
      default: false
    },
    role: {
      type: Object,
      default: null
    },
    canManage: {
      type: Boolean,
      default: false
    }
  },
  emits: ['update:visible', 'changed'],
  data() {
    return {
      loading: false,
      batchCancelLoading: false,
      list: [],
      selections: [],
      page: 1,
      size: 10,
      total: 0,
      query: {
        blurry: '',
        enabled: null
      },
      addDialogVisible: false,
      addLoading: false,
      assignSubmitting: false,
      addList: [],
      addSelections: [],
      addPage: 1,
      addSize: 10,
      addTotal: 0,
      addQuery: {
        blurry: '',
        enabled: null
      }
    }
  },
  computed: {
    drawerVisible: {
      get() {
        return this.visible
      },
      set(val) {
        this.$emit('update:visible', val)
      }
    }
  },
  watch: {
    visible(val) {
      if (val && this.role && this.role.id != null) {
        this.resetAndLoad()
      } else if (!val) {
        this.selections = []
        this.addDialogVisible = false
      }
    },
    'role.id'(newId, oldId) {
      if (this.visible && newId != null && newId !== oldId) {
        this.resetAndLoad()
      }
    }
  },
  methods: {
    resetAndLoad() {
      this.page = 1
      this.query.blurry = ''
      this.query.enabled = null
      this.selections = []
      this.loadAllocatedUsers()
    },
    loadAllocatedUsers() {
      if (!this.role || this.role.id == null) {
        this.list = []
        this.total = 0
        return
      }
      this.loading = true
      const params = {
        page: this.page - 1,
        size: this.size,
        sort: 'id,desc'
      }
      if (this.query.blurry) {
        params.blurry = this.query.blurry.trim()
      }
      if (this.query.enabled !== null && this.query.enabled !== '') {
        params.enabled = this.query.enabled
      }
      getRoleUsers(this.role.id, params).then(res => {
        this.list = Array.isArray(res && res.content) ? res.content : []
        this.total = Number(res && res.totalElements) || 0
        this.loading = false
      }).catch(() => {
        this.list = []
        this.total = 0
        this.loading = false
      })
    },
    handleSearch() {
      this.page = 1
      this.loadAllocatedUsers()
    },
    resetQuery() {
      this.query.blurry = ''
      this.query.enabled = null
      this.handleSearch()
    },
    handlePageChange(val) {
      this.page = val
      this.loadAllocatedUsers()
    },
    handleSizeChange(val) {
      this.size = val
      this.page = 1
      this.loadAllocatedUsers()
    },
    handleSelectionChange(rows) {
      this.selections = Array.isArray(rows) ? rows : []
    },
    getAllocatedRowIndex(index) {
      return (this.page - 1) * this.size + index + 1
    },
    handleCancelSingle(row) {
      if (!row || row.id == null) {
        return
      }
      const label = row.nickName || row.username
      this.$confirm(`确定取消用户“${label}”的当前角色授权吗？`, '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.executeCancelUsers([row.id])
      }).catch(() => { })
    },
    handleCancelBatch() {
      if (this.selections.length === 0) {
        return
      }
      const userIds = this.selections.map(item => item.id).filter(Boolean)
      this.$confirm(`确定取消所选 ${userIds.length} 位用户的当前角色授权吗？`, '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.executeCancelUsers(userIds)
      }).catch(() => { })
    },
    executeCancelUsers(userIds) {
      if (!this.role || this.role.id == null || !userIds.length) {
        return
      }
      this.batchCancelLoading = true
      cancelRoleUsers(this.role.id, userIds).then(() => {
        this.batchCancelLoading = false
        this.$notify({
          title: '取消授权成功',
          type: 'success',
          duration: 2500
        })
        this.selections = []
        if (this.list.length <= userIds.length && this.page > 1) {
          this.page -= 1
        }
        this.loadAllocatedUsers()
        this.$emit('changed')
      }).catch(() => {
        this.batchCancelLoading = false
      })
    },
    openAddDialog() {
      this.addPage = 1
      this.addQuery.blurry = ''
      this.addQuery.enabled = null
      this.addSelections = []
      this.addDialogVisible = true
      this.loadUnallocatedUsers()
    },
    loadUnallocatedUsers() {
      if (!this.role || this.role.id == null) {
        this.addList = []
        this.addTotal = 0
        return
      }
      this.addLoading = true
      const params = {
        page: this.addPage - 1,
        size: this.addSize,
        sort: 'id,desc'
      }
      if (this.addQuery.blurry) {
        params.blurry = this.addQuery.blurry.trim()
      }
      if (this.addQuery.enabled !== null && this.addQuery.enabled !== '') {
        params.enabled = this.addQuery.enabled
      }
      getUnallocatedUsers(this.role.id, params).then(res => {
        this.addList = Array.isArray(res && res.content) ? res.content : []
        this.addTotal = Number(res && res.totalElements) || 0
        this.addLoading = false
      }).catch(() => {
        this.addList = []
        this.addTotal = 0
        this.addLoading = false
      })
    },
    handleAddSearch() {
      this.addPage = 1
      this.loadUnallocatedUsers()
    },
    resetAddQuery() {
      this.addQuery.blurry = ''
      this.addQuery.enabled = null
      this.handleAddSearch()
    },
    handleAddPageChange(val) {
      this.addPage = val
      this.loadUnallocatedUsers()
    },
    handleAddSizeChange(val) {
      this.addSize = val
      this.addPage = 1
      this.loadUnallocatedUsers()
    },
    handleAddSelectionChange(rows) {
      this.addSelections = Array.isArray(rows) ? rows : []
    },
    getAddRowIndex(index) {
      return (this.addPage - 1) * this.addSize + index + 1
    },
    submitAssignUsers() {
      if (!this.role || this.role.id == null || this.addSelections.length === 0) {
        return
      }
      const userIds = this.addSelections.map(item => item.id).filter(Boolean)
      this.assignSubmitting = true
      assignRoleUsers(this.role.id, userIds).then(() => {
        this.assignSubmitting = false
        this.$notify({
          title: '分配用户成功',
          type: 'success',
          duration: 2500
        })
        this.addDialogVisible = false
        this.page = 1
        this.loadAllocatedUsers()
        this.$emit('changed')
      }).catch(() => {
        this.assignSubmitting = false
      })
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.drawer-title-bar {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-title-text {
  font-size: 16px;
  font-weight: 600;
  color: #1e293b;
}

.drawer-code-pill {
  padding: 2px 8px;
  border-radius: 4px;
  background: #f1f5f9;
  color: #475569;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
}

.drawer-count-text {
  font-size: 12.5px;
  color: #64748b;
}

.drawer-body {
  padding: 14px 24px 20px;
}

.drawer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}

.drawer-filters,
.drawer-actions,
.dialog-toolbar {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;

  :deep(.el-button + .el-button) {
    margin-left: 0;
  }
}

.dialog-toolbar {
  margin-bottom: 12px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  padding: 16px 0 4px;
}

.dialog-pagination-wrapper {
  padding: 12px 0 0;
}

.cancel-link-btn {
  color: #f56c6c;

  &:hover {
    color: #f78989;
  }
}

.disabled-action-wrap {
  display: inline-block;
  cursor: not-allowed;
}

.dialog-footer-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.dialog-selected-tip {
  font-size: 13px;
  color: #64748b;
}
</style>

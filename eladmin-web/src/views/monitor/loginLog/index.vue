<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input
          v-model="query.blurry"
          clearable
          size="small"
          placeholder="输入用户名、IP、地点或消息搜索"
          style="width: 230px;"
          class="filter-item"
          @keyup.enter="crud.toQuery"
        />
        <el-select
          v-model="query.status"
          clearable
          size="small"
          placeholder="登录状态"
          class="filter-item"
          style="width: 110px;"
          @change="crud.toQuery"
        >
          <el-option label="成功" :value="true" />
          <el-option label="失败" :value="false" />
        </el-select>
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <crudOperation>
        <template #left>
          <el-button
            v-permission="['loginLog:del']"
            class="filter-item"
            type="danger"
            plain
            icon="Delete"
            size="small"
            :loading="crud.delAllLoading"
            @click="confirmClearAll"
          >
            清空
          </el-button>
        </template>
        <template #right>
          <el-button
            v-permission="['loginLog:unlock']"
            class="filter-item"
            type="primary"
            plain
            icon="Unlock"
            size="small"
            :loading="unlockPromptLoading"
            @click="handleUnlockByInput"
          >
            解锁账号
          </el-button>
        </template>
      </crudOperation>
    </div>

    <!--表格渲染-->
    <el-table
      ref="table"
      v-loading="crud.loading"
      :data="crud.data"
      style="width: 100%;"
    >
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="64" />
      <el-table-column :show-overflow-tooltip="true" prop="username" min-width="130" label="用户名">
        <template #default="scope">
          <div class="login-user-cell">
            <span>{{ scope.row.username || '-' }}</span>
            <el-tag v-if="scope.row.locked" type="danger" size="small" effect="plain">已锁定</el-tag>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="status" width="88" label="登录状态" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.status ? 'success' : 'danger'" size="small" effect="plain">
            {{ scope.row.status ? '成功' : '失败' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="requestIp" width="128" label="登录IP" />
      <el-table-column :show-overflow-tooltip="true" prop="address" min-width="115" label="登录地点">
        <template #default="scope">
          {{ scope.row.address || '-' }}
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="135" label="浏览器" />
      <el-table-column :show-overflow-tooltip="true" prop="os" min-width="120" label="操作系统" />
      <el-table-column :show-overflow-tooltip="true" prop="msg" min-width="180" label="提示消息" />
      <el-table-column :show-overflow-tooltip="true" prop="createTime" width="166" label="登录时间" />
      <el-table-column
        v-if="checkPer(['loginLog:unlock'])"
        label="操作"
        width="88"
        align="center"
        fixed="right"
      >
        <template #default="scope">
          <el-popover
            v-if="scope.row.locked"
            :ref="el => setPopoverRef('unlock-' + scope.row.id, el)"
            placement="top"
            popper-class="confirm-popover"
          >
            <div class="confirm-popover-body">
              <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
              <span class="confirm-popover-msg">确定解除账号「{{ scope.row.username }}」的登录锁定吗？</span>
            </div>
            <div class="confirm-popover-actions">
              <el-button size="small" @click="closePopover('unlock-' + scope.row.id)">取消</el-button>
              <el-button
                :loading="unlockingRowId === scope.row.id"
                type="primary"
                size="small"
                @click="handleRowUnlock(scope.row)"
              >
                确定
              </el-button>
            </div>
            <template #reference>
              <el-button size="small" link icon="Unlock">解锁</el-button>
            </template>
          </el-popover>
          <el-button v-else size="small" link icon="Unlock" disabled>解锁</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import { clearAll, unlockAccount } from '@/api/monitor/loginLog'
import DateRangePicker from '@/components/DateRangePicker'
import CRUD, { presenter, header } from '@crud/crud'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'
import rrOperation from '@crud/RR.operation'

export default {
  name: 'LoginLog',
  components: { DateRangePicker, crudOperation, pagination, rrOperation },
  cruds() {
    return CRUD({
      title: '登录日志',
      url: 'api/login-logs',
      sort: 'id,desc'
    })
  },
  mixins: [presenter(), header()],
  data() {
    return {
      unlockingRowId: null,
      unlockPromptLoading: false
    }
  },
  created() {
    this.popoverRefs = {}
    this.crud.optShow = {
      add: false,
      edit: false,
      del: false,
      download: true,
      reset: true
    }
  },
  methods: {
    setPopoverRef(key, el) {
      if (!this.popoverRefs) this.popoverRefs = {}
      if (el) {
        this.popoverRefs[key] = el
      } else {
        delete this.popoverRefs[key]
      }
    },
    closePopover(key) {
      const pop = this.popoverRefs && this.popoverRefs[key]
      if (!pop) return
      if (typeof pop.hide === 'function') pop.hide()
      else if (typeof pop.doClose === 'function') pop.doClose()
    },
    confirmClearAll() {
      this.$confirm('确认清空全部登录日志吗？', '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.crud.delAllLoading = true
        clearAll().then(() => {
          this.crud.delAllLoading = false
          this.crud.dleChangePage(1)
          this.$notify({
            title: '清空成功',
            type: 'success',
            duration: 2500
          })
          this.crud.toQuery()
        }).catch(() => {
          this.crud.delAllLoading = false
        })
      }).catch(() => {})
    },
    handleRowUnlock(row) {
      if (!row || !row.username) {
        return
      }
      this.unlockingRowId = row.id
      unlockAccount(row.username).then(() => {
        this.unlockingRowId = null
        this.closePopover('unlock-' + row.id)
        this.$notify({
          title: '解锁成功',
          message: `账号「${row.username}」已解除登录锁定`,
          type: 'success',
          duration: 2500
        })
        this.crud.toQuery()
      }).catch(() => {
        this.unlockingRowId = null
      })
    },
    handleUnlockByInput() {
      this.$prompt('请输入需要解除登录锁定的用户名', '解锁账号', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：admin',
        inputValidator: val => (val && val.trim().length > 0) || '请输入用户名'
      }).then(({ value }) => {
        const username = value.trim()
        this.unlockPromptLoading = true
        unlockAccount(username).then(() => {
          this.unlockPromptLoading = false
          this.$notify({
            title: '解锁成功',
            message: `账号「${username}」已解除登录锁定`,
            type: 'success',
            duration: 2500
          })
          this.crud.toQuery()
        }).catch(() => {
          this.unlockPromptLoading = false
        })
      }).catch(() => {})
    }
  }
}
</script>

<style lang="scss" scoped>
.login-user-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}
</style>

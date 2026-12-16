<template>
  <div class="app-container">
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input v-model="query.username" clearable size="small" placeholder="输入用户名称查询" style="width: 200px;" class="filter-item" @keyup.enter="crud.toQuery" />
        <rrOperation />
      </div>
      <crudOperation>
        <template #left>
          <el-button
            v-permission="['online:del']"
            class="filter-item"
            type="danger"
            plain
            icon="SwitchButton"
            size="small"
            :loading="delLoading"
            :disabled="crud.selections.length === 0"
            @click="doDelete(crud.selections)"
          >
            强退
          </el-button>
        </template>
      </crudOperation>
    </div>
    <!--表格渲染-->
    <el-table ref="table" v-loading="crud.loading" :data="crud.data" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
      <el-table-column type="selection" width="48" />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
      <el-table-column :show-overflow-tooltip="true" prop="sessionId" :formatter="formatSessionId" min-width="180" label="会话编号" />
      <el-table-column :show-overflow-tooltip="true" prop="userName" width="90" label="用户名" />
      <el-table-column :show-overflow-tooltip="true" prop="nickName" width="90" label="用户昵称" />
      <el-table-column :show-overflow-tooltip="true" prop="dept" min-width="80" label="部门" />
      <el-table-column :show-overflow-tooltip="true" prop="ip" width="120" label="登录IP" />
      <el-table-column :show-overflow-tooltip="true" prop="address" min-width="80" label="登录地点" />
      <el-table-column :show-overflow-tooltip="true" prop="browser" width="185" label="浏览器" />
      <el-table-column :show-overflow-tooltip="true" prop="loginTime" width="165" label="登录时间" />
      <el-table-column v-if="checkPer(['online:del'])" label="操作" width="80" align="center" fixed="right">
        <template #default="scope">
          <el-popover
            :ref="el => setPopoverRef(scope.$index, el)"
            v-permission="['online:del']"
            placement="top"
            popper-class="confirm-popover"
          >
            <div class="confirm-popover-body">
              <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
              <span class="confirm-popover-msg">确定强制退出该用户吗？</span>
            </div>
            <div class="confirm-popover-actions">
              <el-button size="small" @click="closePopover(scope.$index)">取消</el-button>
              <el-button :loading="delLoading" type="primary" size="small" @click="delMethod(scope.row.sessionId, scope.$index)">确定</el-button>
            </div>
            <template #reference>
              <el-button size="small" link icon="SwitchButton" style="color: #f53f3f;">强退</el-button>
            </template>
          </el-popover>
        </template>
      </el-table-column>
    </el-table>
    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import { del } from '@/api/monitor/online'
import CRUD, { presenter, header, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'

export default {
  name: 'OnlineUser',
  components: { pagination, crudOperation, rrOperation },
  cruds() {
    return CRUD({ url: 'auth/online', title: '在线用户' })
  },
  mixins: [presenter(), header(), crud()],
  data() {
    return {
      delLoading: false,
      permission: {}
    }
  },
  created() {
    this.popoverRefs = {}
    this.crud.msg.del = '强退成功！'
    this.crud.optShow = {
      add: false,
      edit: false,
      del: false,
      download: true,
      reset: true
    }
  },
  methods: {
    formatSessionId(row) {
      const sessionId = row && row.sessionId
      if (!sessionId) {
        return ''
      }
      const idx = sessionId.lastIndexOf(':')
      return idx >= 0 ? sessionId.slice(idx + 1) : sessionId
    },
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
    doDelete(datas) {
      this.$confirm(`确认强退选中的${datas.length}个用户?`, '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.delMethod(datas)
      }).catch(() => {})
    },
    // 踢出用户
    delMethod(session, index) {
      const ids = []
      if (Array.isArray(session)) {
        session.forEach(user => {
          ids.push(user.sessionId)
        })
      } else ids.push(session)
      this.delLoading = true
      del(ids).then(() => {
        this.delLoading = false
        this.closePopover(index)
        this.crud.dleChangePage(1)
        this.crud.delSuccessNotify()
        this.crud.toQuery()
      }).catch(() => {
        this.delLoading = false
        this.closePopover(index)
      })
    }
  }
}
</script>

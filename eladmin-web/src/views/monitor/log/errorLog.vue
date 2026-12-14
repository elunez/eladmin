<template>
  <div class="app-container">
    <div class="head-container">
      <Search />
      <crudOperation>
        <template #left>
          <el-button
            v-permission="['errorLog:del']"
            class="filter-item"
            type="danger"
            plain
            icon="Delete"
            size="small"
            :loading="crud.delAllLoading"
            @click="confirmDelAll()"
          >
            清空
          </el-button>
        </template>
      </crudOperation>
    </div>
    <!--表格渲染-->
    <el-table ref="table" v-loading="crud.loading" :data="crud.data" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
      <el-table-column type="expand" width="48">
        <template #default="props">
          <el-form label-position="left" class="demo-table-expand">
            <el-form-item label="请求方法">
              <span>{{ props.row.method }}</span>
            </el-form-item>
            <el-form-item label="请求参数">
              <span>{{ props.row.params }}</span>
            </el-form-item>
          </el-form>
        </template>
      </el-table-column>
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
      <el-table-column :show-overflow-tooltip="true" prop="username" min-width="100" label="用户名" />
      <el-table-column :show-overflow-tooltip="true" prop="requestIp" min-width="125" label="IP" />
      <el-table-column :show-overflow-tooltip="true" prop="address" min-width="120" label="IP来源" />
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="180" label="描述" />
      <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="175" label="浏览器" />
      <el-table-column :show-overflow-tooltip="true" prop="createTime" min-width="175" label="创建日期" />
      <el-table-column label="异常详情" width="105" align="center" fixed="right">
        <template #default="scope">
          <el-button size="small" link icon="View" @click="info(scope.row.id)">查看详情</el-button>
        </template>
      </el-table-column>
    </el-table>
    <el-dialog v-model="dialog" title="异常详情" append-to-body top="5vh" width="82%">
      <div v-loading="detailLoading" class="error-stack-wrap">
        <pre class="error-stack">{{ errorInfo || '暂无异常堆栈信息' }}</pre>
      </div>
    </el-dialog>
    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import { getErrDetail, delAllError } from '@/api/monitor/log'
import Search from './search'
import CRUD, { presenter } from '@crud/crud'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'

export default {
  name: 'ErrorLog',
  components: { Search, crudOperation, pagination },
  cruds() {
    return CRUD({ title: '异常日志', url: 'api/logs/error' })
  },
  mixins: [presenter()],
  data() {
    return {
      errorInfo: '', dialog: false, detailLoading: false
    }
  },
  created() {
    this.crud.optShow = {
      add: false,
      edit: false,
      del: false,
      download: true,
      reset: true
    }
  },
  methods: {
    // 获取异常详情
    info(id) {
      this.dialog = true
      this.errorInfo = ''
      this.detailLoading = true
      getErrDetail(id).then(res => {
        this.errorInfo = res.exception
      }).finally(() => {
        this.detailLoading = false
      })
    },
    confirmDelAll() {
      this.$confirm(`确认清空所有异常日志吗?`, '提示', {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        type: 'warning'
      }).then(() => {
        this.crud.delAllLoading = true
        delAllError().then(res => {
          this.crud.delAllLoading = false
          this.crud.dleChangePage(1)
          this.crud.delSuccessNotify()
          this.crud.toQuery()
        }).catch(() => {
          this.crud.delAllLoading = false
        })
      }).catch(() => {
      })
    }
  }
}
</script>

<style lang="scss" scoped>
.demo-table-expand {
  padding: 10px 18px;
  background: #f8fafc;
  border-radius: 6px;
  border: 1px solid #eef2f6;

  :deep(.el-form-item) {
    display: flex;
    align-items: flex-start;
    margin-right: 0;
    margin-bottom: 6px;
    width: 100%;

    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(.el-form-item__label) {
    width: 78px;
    flex-shrink: 0;
    line-height: 22px;
    font-size: 12.5px;
    color: #64748b;
    font-weight: 500;
    padding-right: 12px;
  }

  :deep(.el-form-item__content) {
    flex: 1;
    min-width: 0;
    line-height: 22px;
    font-size: 12.5px;
    color: #334155;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    word-break: break-all;
  }
}

.error-stack-wrap {
  min-height: 160px;
}

.error-stack {
  margin: 0;
  padding: 14px 16px;
  max-height: 68vh;
  overflow: auto;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  color: #1e293b;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12.5px;
  line-height: 1.65;
  white-space: pre-wrap;
  word-break: break-word;
}
</style>

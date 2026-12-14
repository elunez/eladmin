<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input v-model="query.name" clearable size="small" placeholder="请输入表名" style="width: 200px;" class="filter-item" @keyup.enter="crud.toQuery" />
        <rrOperation />
      </div>
      <crudOperation>
        <template #right>
          <el-tooltip class="item" effect="dark" content="同步当前页选中表的字段" placement="top-start">
            <el-button
              class="filter-item"
              size="small"
              type="success"
              plain
              icon="Refresh"
              :loading="syncLoading"
              :disabled="!selectedTablesOnPage.length"
              @click="sync"
            >同步</el-button>
          </el-tooltip>
          <el-button
            class="filter-item"
            size="small"
            type="warning"
            plain
            icon="Download"
            :loading="batchDownloadLoading"
            :disabled="!crud.selections.length"
            @click="toDownloadBatch"
          >批量下载<span v-if="crud.selections.length">（{{ crud.selections.length }}）</span></el-button>
          <el-button v-if="crud.selections.length" link type="primary" size="small" @click="$refs.table.clearSelection()">清空选择</el-button>
        </template>
      </crudOperation>
    </div>
    <!--表格渲染-->
    <el-table ref="table" v-loading="crud.loading" :data="crud.data" row-key="tableName" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
      <el-table-column type="selection" width="48" reserve-selection />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
      <el-table-column :show-overflow-tooltip="true" prop="tableName" min-width="160" label="表名" />
      <el-table-column :show-overflow-tooltip="true" prop="engine" min-width="105" label="数据库引擎" />
      <el-table-column :show-overflow-tooltip="true" prop="coding" min-width="155" label="字符编码集" />
      <el-table-column :show-overflow-tooltip="true" prop="remark" min-width="145" label="备注" />
      <el-table-column label="配置状态" width="110" align="center">
        <template #default="scope">
          <el-tooltip v-if="scope.row.configured && scope.row.cover" content="已开启覆盖同名文件" placement="top">
            <el-tag size="small" type="warning" effect="plain">已配置(覆盖)</el-tag>
          </el-tooltip>
          <el-tag v-else-if="scope.row.configured" size="small" type="success" effect="plain">已配置</el-tag>
          <el-tag v-else size="small" type="info" effect="plain">默认</el-tag>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="createTime" min-width="165" label="创建日期" />
      <el-table-column label="操作" width="196" align="center" fixed="right">
        <template #default="scope">
          <div class="table-action-group">
            <el-button size="small" link type="primary">
              <router-link :to="'/sys-tools/generator/preview/' + encodeURIComponent(scope.row.tableName)">
                预览
              </router-link>
            </el-button>
            <el-button
              size="small"
              link
              type="primary"
              :loading="!!downloadLoadingMap[scope.row.tableName]"
              @click="toDownload(scope.row.tableName)"
            >下载</el-button>
            <el-button size="small" link type="primary">
              <router-link :to="'/sys-tools/generator/config/' + encodeURIComponent(scope.row.tableName)">
                配置
              </router-link>
            </el-button>
            <el-tooltip
              v-if="!generatorEnabled"
              content="当前环境禁止直接生成到本地，请使用预览或下载"
              placement="top"
            >
              <span class="disabled-action-wrap">
                <el-button link type="primary" size="small" disabled>生成</el-button>
              </span>
            </el-tooltip>
            <el-button
              v-else
              link
              type="primary"
              size="small"
              :loading="!!genLoadingMap[scope.row.tableName]"
              @click="toGen(scope.row)"
            >生成</el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import { download, downloadBatch, generate, getMeta, sync } from '@/api/generator/generator'
import { downloadFile } from '@/utils/index'
import CRUD, { presenter, header } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'

export default {
  name: 'GeneratorIndex',
  components: { pagination, crudOperation, rrOperation },
  cruds() {
    return CRUD({ url: 'api/generator/tables' })
  },
  mixins: [presenter(), header()],
  data() {
    return {
      generatorEnabled: true,
      syncLoading: false,
      batchDownloadLoading: false,
      downloadLoadingMap: {},
      genLoadingMap: {}
    }
  },
  computed: {
    selectedTablesOnPage() {
      const selectedNames = new Set(this.crud.selections.map(row => row.tableName))
      return this.crud.data.filter(row => selectedNames.has(row.tableName)).map(row => row.tableName)
    }
  },
  created() {
    this.crud.optShow = { add: false, edit: false, del: false, download: false }
    getMeta().then(data => {
      if (data && typeof data.generatorEnabled === 'boolean') {
        this.generatorEnabled = data.generatorEnabled
      }
    }).catch(() => {
      // 忽略元信息加载异常，避免阻塞列表展示
    })
  },
  methods: {
    toGen(row) {
      const tableName = row.tableName
      if (!row.configured) {
        this.$message.warning('请先进入「配置」保存生成配置后再直接生成')
        return
      }
      const message = row.cover
        ? `表「${tableName}」已开启覆盖模式，直接生成将覆盖本地同名源码文件，是否继续？`
        : `确定将表「${tableName}」的代码生成到本地项目目录吗？`
      this.$confirm(message, '生成确认', {
        confirmButtonText: '确定生成',
        cancelButtonText: '取消',
        type: row.cover ? 'warning' : 'info'
      }).then(() => {
        this.genLoadingMap[tableName] = true
        generate(tableName).then(() => {
          this.$notify({
            title: '生成成功',
            type: 'success',
            duration: 2500
          })
        }).catch(() => {
          // 错误提示由响应拦截器处理
        }).finally(() => {
          this.genLoadingMap[tableName] = false
        })
      }).catch(() => {})
    },
    toDownload(tableName) {
      this.downloadLoadingMap[tableName] = true
      download(tableName).then(data => {
        downloadFile(data, tableName, 'zip')
      }).catch(() => {
        // 下载错误由响应拦截器提示
      }).finally(() => {
        this.downloadLoadingMap[tableName] = false
      })
    },
    toDownloadBatch() {
      const tables = this.crud.selections.map(row => row.tableName)
      this.batchDownloadLoading = true
      return downloadBatch(tables).then(data => {
        downloadFile(data, 'eladmin-batch', 'zip')
      }).catch(() => {
        // 下载错误由响应拦截器提示
      }).finally(() => {
        this.batchDownloadLoading = false
      })
    },
    sync() {
      this.syncLoading = true
      sync(this.selectedTablesOnPage).then(() => {
        this.crud.refresh()
        this.crud.notify('同步成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
      }).catch(() => {
        // 错误提示由响应拦截器处理
      }).finally(() => {
        this.syncLoading = false
      })
    }
  }
}
</script>

<style scoped>
.disabled-action-wrap {
  display: inline-flex;
  align-items: center;
}
</style>

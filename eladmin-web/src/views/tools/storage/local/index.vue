<template>
  <div class="app-container" style="padding: 8px 0;">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <!-- 搜索 -->
        <el-input v-model="query.blurry" clearable size="small" placeholder="输入名称、后缀或上传人搜索" style="width: 240px;" class="filter-item" @keyup.enter="crud.toQuery" />
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <crudOperation :permission="permission">
        <!-- 新增 -->
        <template #left>
          <el-button
            v-permission="['storage:add']"
            class="filter-item"
            size="small"
            type="primary"
            plain
            icon="Upload"
            @click="crud.toAdd"
          >上传
          </el-button>
        </template>
      </crudOperation>
    </div>
    <!--表单组件-->
    <el-dialog append-to-body :close-on-click-modal="false" :before-close="crud.cancelCU" :model-value="crud.status.cu > 0" :title="crud.status.add ? '文件上传' : '编辑文件'" width="500px">
      <el-form ref="form" :model="form" :rules="crud.status.edit ? rules : {}" size="small" label-width="68px">
        <el-form-item label="文件名" prop="name">
          <el-input v-model="form.name" :placeholder="crud.status.add ? '留空则默认使用原文件名' : '请输入文件名'" clearable>
            <template v-if="crud.status.edit && editSuffix" #append>.{{ editSuffix }}</template>
          </el-input>
        </el-form-item>
        <!--   上传文件   -->
        <el-form-item v-if="crud.status.add" label="上传" style="margin-bottom: 0;">
          <el-upload
            ref="upload"
            class="storage-upload"
            :limit="1"
            :before-upload="beforeUpload"
            :auto-upload="false"
            :headers="headers"
            :on-success="handleSuccess"
            :on-error="handleError"
            :action="uploadAction"
          >
            <el-icon><UploadFilled /></el-icon>
            <span>添加文件</span>
            <template #tip>
              <div class="el-upload__tip">可上传任意格式文件，默认不超过 100MB</div>
            </template>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="crud.cancelCU">取消</el-button>
          <el-button v-if="crud.status.add" :loading="loading" type="primary" @click="upload">确认</el-button>
          <el-button v-else :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
        </div>
      </template>
    </el-dialog>
    <!--表格渲染-->
    <el-table ref="table" v-loading="crud.loading" :data="crud.data" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
      <el-table-column type="selection" width="48" />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="70" />
      <el-table-column prop="name" :show-overflow-tooltip="true" min-width="200" label="文件名">
        <template #default="scope">
          <span class="storage-file-link" @click="openFile(scope.row)">{{ formatFileName(scope.row) }}</span>
        </template>
      </el-table-column>
      <el-table-column width="100" align="center" label="预览">
        <template #default="{ row }">
          <el-image
            v-if="row.type === '图片' && row.url"
            :src="baseApi + row.url"
            :preview-src-list="[baseApi + row.url]"
            fit="contain"
            lazy
            class="el-avatar storage-preview"
          >
            <template #error>
              <div>
                <el-icon><Document /></el-icon>
              </div>
            </template>
          </el-image>
          <el-icon v-else class="storage-file-icon"><Document /></el-icon>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="type" min-width="110" label="文件分类" />
      <el-table-column :show-overflow-tooltip="true" prop="sizeText" min-width="120" label="文件大小" />
      <el-table-column :show-overflow-tooltip="true" prop="createBy" :formatter="row => row.createBy || '-'" min-width="130" label="上传人" />
      <el-table-column :show-overflow-tooltip="true" prop="createTime" width="180" label="上传时间" />
      <el-table-column v-if="checkPer(['storage:list', 'storage:edit', 'storage:del'])" label="操作" width="208" align="center" fixed="right">
        <template #default="scope">
          <udOperation :data="scope.row" :permission="permission">
            <template #left>
              <el-button
                v-permission="['storage:list']"
                size="small"
                link
                icon="Download"
                @click.stop="downloadFile(scope.row)"
              >下载</el-button>
            </template>
          </udOperation>
        </template>
      </el-table-column>
    </el-table>
    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import { useApiStore } from '@/store/modules/api'
import { getToken } from '@/utils/auth'
import crudFile from '@/api/tools/localStorage'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import udOperation from '@crud/UD.operation'
import pagination from '@crud/Pagination'
import DateRangePicker from '@/components/DateRangePicker'

const defaultForm = { id: null, name: '' }
export default {
  components: { pagination, crudOperation, rrOperation, udOperation, DateRangePicker },
  cruds() {
    return CRUD({ title: '文件', url: 'api/localStorage', crudMethod: { ...crudFile }})
  },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  data() {
    return {
      delAllLoading: false,
      loading: false,
      editSuffix: '',
      headers: { 'Authorization': getToken() },
      permission: {
        edit: ['storage:edit'],
        del: ['storage:del']
      },
      rules: {
        name: [
          { required: true, validator: this.validateName, trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    baseApi() {
      return useApiStore().baseApi
    },
    fileUploadApi() {
      return useApiStore().fileUploadApi
    },
    uploadAction() {
      const name = this.form.name ? this.form.name.trim() : ''
      return this.fileUploadApi + (name ? '?name=' + encodeURIComponent(name) : '')
    }
  },
  created() {
    this.crud.optShow.add = false
  },
  methods: {
    [CRUD.HOOK.beforeToAdd]() {
      this.editSuffix = ''
    },
    [CRUD.HOOK.beforeToEdit](crud, form) {
      this.editSuffix = form.suffix || ''
      form.name = this.stripSuffix(form.name, this.editSuffix)
      Object.keys(form).forEach(key => {
        if (key !== 'id' && key !== 'name') {
          delete form[key]
        }
      })
    },
    [CRUD.HOOK.beforeSubmit]() {
      const trimmed = this.form.name ? this.form.name.trim() : ''
      const baseName = this.stripSuffix(trimmed, this.editSuffix)
      this.form.name = this.editSuffix ? baseName + '.' + this.editSuffix : baseName
    },
    [CRUD.HOOK.afterEditError]() {
      this.form.name = this.stripSuffix(this.form.name, this.editSuffix)
    },
    stripSuffix(name, suffix) {
      if (!name || !suffix) {
        return name || ''
      }
      const ext = '.' + suffix.toLowerCase()
      return name.toLowerCase().endsWith(ext) ? name.slice(0, name.length - ext.length) : name
    },
    validateName(rule, value, callback) {
      const trimmed = value ? value.trim() : ''
      if (!trimmed) {
        callback(new Error('请输入文件名'))
        return
      }
      if (trimmed.indexOf('/') >= 0 || trimmed.indexOf('\\') >= 0) {
        callback(new Error('文件名不能包含路径分隔符'))
        return
      }
      const baseName = this.stripSuffix(trimmed, this.editSuffix)
      if (!baseName) {
        callback(new Error('请输入文件名'))
        return
      }
      const fullName = this.editSuffix ? baseName + '.' + this.editSuffix : baseName
      if (fullName.length > 255) {
        callback(new Error('文件名最多 255 个字符'))
        return
      }
      callback()
    },
    formatFileName(row) {
      if (!row || !row.name) {
        return '-'
      }
      if (!row.suffix) {
        return row.name
      }
      const ext = '.' + row.suffix.toLowerCase()
      return row.name.toLowerCase().endsWith(ext) ? row.name : row.name + '.' + row.suffix
    },
    // 打开文件
    openFile(row) {
      if (!row || !row.url) {
        return
      }
      window.open(this.baseApi + row.url, '_blank', 'noopener,noreferrer')
    },
    // 下载文件
    downloadFile(row) {
      if (!row || !row.id) {
        return
      }
      crudFile.download(row.id).then(res => {
        const blob = new Blob([res])
        const url = window.URL.createObjectURL(blob)
        const link = document.createElement('a')
        link.style.display = 'none'
        link.href = url
        link.setAttribute('download', this.formatFileName(row))
        document.body.appendChild(link)
        link.click()
        document.body.removeChild(link)
        setTimeout(() => {
          window.URL.revokeObjectURL(url)
        }, 1000)
      }).catch(() => {})
    },
    // 上传文件
    upload() {
      this.$refs.upload.submit()
    },
    beforeUpload(file) {
      const isLt100M = file.size / 1024 / 1024 < 100
      if (!isLt100M) {
        this.loading = false
        this.$message.error('上传文件大小不能超过 100MB!')
        return false
      }
      this.loading = true
      return true
    },
    handleSuccess(response, file, fileList) {
      this.loading = false
      this.crud.notify('上传成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
      this.$refs.upload.clearFiles()
      this.crud.status.add = CRUD.STATUS.NORMAL
      this.crud.resetForm()
      this.crud.toQuery()
    },
    // 监听上传失败
    handleError(e, file, fileList) {
      let msg = '上传失败'
      try {
        const parsed = JSON.parse(e.message)
        if (parsed && parsed.message) {
          msg = parsed.message
        }
      } catch (err) {
        // 保持默认错误提示
      }
      this.$notify({
        title: '',
        message: msg,
        type: 'error',
        duration: 5000
      })
      this.loading = false
    }
  }
}
</script>

<style scoped>
 .storage-file-link {
    color: var(--theme-color, #1677ff);
    font-size: 13px;
    cursor: pointer;
  }
 .storage-file-link:hover {
    opacity: 0.85;
  }
 .storage-preview {
    width: 24px;
    height: 24px;
    line-height: 24px;
  }
 .storage-file-icon {
    font-size: 18px;
    color: #909399;
    vertical-align: middle;
  }
 :deep(.el-image__error), :deep(.el-image__placeholder){
    background: none;
  }
 :deep(.el-image-viewer__wrapper){
    top: 55px;
  }
 .storage-upload {
    width: 100%;
    min-width: 0;
  }
 .storage-upload :deep(.el-upload) {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 6px;
    width: 100%;
    height: var(--app-control-height);
    border: 1px dashed #cbd5e1;
    border-radius: 6px;
    font-size: var(--app-control-font-size);
  }
 .storage-upload :deep(.el-upload:hover),
 .storage-upload :deep(.el-upload:focus-visible) {
    border-color: var(--el-color-primary);
    color: var(--el-color-primary);
  }
 .storage-upload .el-upload__tip {
    line-height: 1.5;
  }
</style>

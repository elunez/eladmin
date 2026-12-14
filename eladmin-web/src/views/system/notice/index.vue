<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input
          v-model="query.blurry"
          clearable
          size="small"
          placeholder="输入通知标题或内容搜索"
          style="width: 210px;"
          class="filter-item"
          @keyup.enter="crud.toQuery"
        />
        <el-select
          v-model="query.type"
          clearable
          size="small"
          placeholder="类型"
          class="filter-item"
          style="width: 100px;"
          @change="crud.toQuery"
        >
          <el-option label="通知" value="NOTICE" />
          <el-option label="公告" value="ANNOUNCEMENT" />
        </el-select>
        <el-select
          v-model="query.level"
          clearable
          size="small"
          placeholder="级别"
          class="filter-item"
          style="width: 100px;"
          @change="crud.toQuery"
        >
          <el-option label="普通" value="NORMAL" />
          <el-option label="重要" value="IMPORTANT" />
          <el-option label="紧急" value="URGENT" />
        </el-select>
        <el-select
          v-model="query.status"
          clearable
          size="small"
          placeholder="状态"
          class="filter-item"
          style="width: 105px;"
          @change="crud.toQuery"
        >
          <el-option label="草稿" value="DRAFT" />
          <el-option label="已发布" value="PUBLISHED" />
          <el-option label="已撤回" value="REVOKED" />
        </el-select>
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <crudOperation :permission="permission" />
    </div>

    <!--新增/编辑通知公告弹窗-->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :model-value="crud.status.cu > 0"
      :title="crud.status.title"
      top="6vh"
      width="780px"
    >
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="84px">
        <el-form-item label="标题" prop="title">
          <el-input v-model.trim="form.title" placeholder="请输入通知或公告标题" maxlength="150" />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="类型" prop="type">
              <el-radio-group v-model="form.type">
                <el-radio value="NOTICE">通知</el-radio>
                <el-radio value="ANNOUNCEMENT">公告</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="重要程度" prop="level">
              <el-select v-model="form.level" style="width: 100%;" placeholder="请选择重要程度">
                <el-option label="普通" value="NORMAL" />
                <el-option label="重要" value="IMPORTANT" />
                <el-option label="紧急" value="URGENT" />
              </el-select>
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="推送范围" prop="targetType">
          <el-radio-group v-model="form.targetType" @change="handleTargetTypeChange">
            <el-radio value="ALL">全部用户</el-radio>
            <el-radio value="USER">指定用户</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="form.targetType === 'USER'" label="接收用户" prop="targetUserIds">
          <el-select
            v-model="form.targetUserIds"
            multiple
            filterable
            remote
            reserve-keyword
            :loading="userSearchLoading"
            :remote-method="handleSearchUsers"
            style="width: 100%;"
            placeholder="请输入用户名或昵称搜索并选择接收人"
          >
            <el-option
              v-for="item in userOptions"
              :key="item.id"
              :label="formatUserOption(item)"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="正文内容" prop="content" style="margin-bottom: 0;">
          <div class="notice-editor-wrap">
            <wang-editor
              v-if="crud.status.cu > 0"
              v-model="form.content"
              :editor-height="300"
              @update:model-value="handleEditorInput"
            />
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button :disabled="crud.status.cu === 2 || savePublishLoading" link @click="crud.cancelCU">取消</el-button>
          <el-button
            :loading="crud.status.cu === 2"
            :disabled="savePublishLoading"
            :plain="canSaveAndPublish"
            type="primary"
            @click="crud.submitCU"
          >保存草稿</el-button>
          <el-button
            v-if="canSaveAndPublish"
            :loading="savePublishLoading"
            :disabled="crud.status.cu === 2"
            type="primary"
            @click="handleSaveAndPublish"
          >保存并发布</el-button>
        </div>
      </template>
    </el-dialog>

    <!--预览弹窗-->
    <el-dialog
      v-model="previewVisible"
      :title="previewData ? previewData.title : '通知预览'"
      width="680px"
      append-to-body
    >
      <div v-loading="previewLoading" class="notice-preview-box">
        <template v-if="previewData">
          <div class="preview-meta">
            <el-tag :type="previewData.type === 'ANNOUNCEMENT' ? 'primary' : 'info'" size="small" effect="plain">
              {{ typeLabel(previewData.type) }}
            </el-tag>
            <el-tag :type="levelTagType(previewData.level)" size="small" effect="plain">
              {{ levelLabel(previewData.level) }}
            </el-tag>
            <el-tag :type="statusTagType(previewData.status)" size="small" effect="plain">
              {{ statusLabel(previewData.status) }}
            </el-tag>
            <span class="meta-item">范围：{{ targetLabel(previewData) }}</span>
            <span class="meta-item">发布时间：{{ previewData.publishTime || '-' }}</span>
          </div>
          <div v-if="previewData.targetType === 'USER' && previewData.targetUsers && previewData.targetUsers.length" class="preview-receivers">
            <span class="receiver-label">接收人：</span>
            <el-tag
              v-for="u in previewData.targetUsers"
              :key="u.id"
              size="small"
              type="info"
              effect="plain"
              class="receiver-tag"
            >
              {{ formatUserOption(u) }}
            </el-tag>
          </div>
          <div class="preview-content notice-rich-content" v-html="sanitizeRichHtml(previewData.content)" />
        </template>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" size="small" @click="previewVisible = false">关闭</el-button>
        </div>
      </template>
    </el-dialog>

    <!--已读用户明细弹窗-->
    <el-dialog
      v-model="readersVisible"
      :width="readersHistory ? '760px' : '680px'"
      append-to-body
      @closed="handleReadersClosed"
    >
      <template #header>
        <div class="readers-dialog-title">
          <span class="readers-title-main">已读用户</span>
          <span v-if="readersNotice" class="readers-title-notice" :title="readersNotice.title">
            {{ readersNotice.title }}
          </span>
          <span v-if="readersNotice && !readersHistory" class="readers-title-count">
            {{ readersHeaderCountText }}
          </span>
        </div>
      </template>
      <div class="readers-toolbar">
        <el-input
          v-model.trim="readersQuery.blurry"
          clearable
          size="small"
          placeholder="输入用户名或昵称搜索"
          style="width: 240px;"
          @keyup.enter="handleReadersSearch"
          @clear="handleReadersSearch"
        />
        <el-button size="small" type="primary" icon="Search" @click="handleReadersSearch">搜索</el-button>
        <el-button size="small" icon="RefreshLeft" @click="resetReadersQuery">重置</el-button>
        <el-checkbox v-model="readersHistory" @change="handleReadersSearch">包含历史阅读</el-checkbox>
      </div>
      <el-table
        v-loading="readersLoading"
        :data="readersList"
        max-height="380"
        empty-text="暂无已读用户"
        style="width: 100%;"
      >
        <el-table-column type="index" :index="getReaderRowIndex" label="序号" width="56" />
        <el-table-column :show-overflow-tooltip="true" prop="username" min-width="120" label="用户名">
          <template #default="scope">
            {{ scope.row.username || (scope.row.userId ? `用户#${scope.row.userId}` : '-') }}
          </template>
        </el-table-column>
        <el-table-column :show-overflow-tooltip="true" prop="nickName" min-width="110" label="昵称">
          <template #default="scope">
            {{ scope.row.nickName || '-' }}
          </template>
        </el-table-column>
        <el-table-column :show-overflow-tooltip="true" prop="deptName" min-width="110" label="所属部门">
          <template #default="scope">
            {{ scope.row.deptName || '-' }}
          </template>
        </el-table-column>
        <el-table-column v-if="readersHistory" prop="publishVersion" width="85" label="发布轮次">
          <template #default="scope">{{ scope.row.publishVersion || '初始版本' }}</template>
        </el-table-column>
        <el-table-column :show-overflow-tooltip="true" prop="readTime" width="165" label="阅读时间">
          <template #default="scope">
            {{ scope.row.readTime || '-' }}
          </template>
        </el-table-column>
      </el-table>
      <div class="readers-pagination">
        <el-pagination
          background
          :total="readersTotal"
          :current-page="readersPage + 1"
          :page-size="readersSize"
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          @size-change="handleReadersSizeChange"
          @current-change="handleReadersPageChange"
        />
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" size="small" @click="readersVisible = false">关闭</el-button>
        </div>
      </template>
    </el-dialog>

    <!--表格渲染-->
    <el-table
      ref="table"
      v-loading="crud.loading"
      :data="crud.data"
      style="width: 100%;"
      @selection-change="crud.selectionChangeHandler"
    >
      <el-table-column type="selection" width="48" :selectable="checkboxT" />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="54" />
      <el-table-column :show-overflow-tooltip="true" prop="title" min-width="180" label="标题">
        <template #default="scope">
          <span class="notice-title-link" @click="openPreview(scope.row.id)">
            {{ scope.row.title }}
          </span>
        </template>
      </el-table-column>
      <el-table-column prop="type" width="72" label="类型" align="center">
        <template #default="scope">
          <el-tag :type="scope.row.type === 'ANNOUNCEMENT' ? 'primary' : 'info'" size="small" effect="plain">
            {{ typeLabel(scope.row.type) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="level" width="72" label="级别" align="center">
        <template #default="scope">
          <el-tag :type="levelTagType(scope.row.level)" size="small" effect="plain">
            {{ levelLabel(scope.row.level) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column width="92" label="推送范围" align="center">
        <template #default="scope">
          <span>{{ targetLabel(scope.row) }}</span>
        </template>
      </el-table-column>
      <el-table-column prop="status" width="80" label="状态" align="center">
        <template #default="scope">
          <el-tag :type="statusTagType(scope.row.status)" size="small" effect="plain">
            {{ statusLabel(scope.row.status) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="readCount" width="86" label="已读数" align="center">
        <template #default="scope">
          <span
            v-if="scope.row.status !== 'DRAFT' || (scope.row.readCount || 0) > 0"
            :class="(scope.row.readCount || 0) > 0 ? 'read-count-link' : 'read-count-empty'"
            title="点击查看已读用户"
            @click.stop="openReadersDialog(scope.row)"
          >
            {{ formatReadCountText(scope.row) }}
          </span>
          <span v-else class="read-count-draft">
            {{ formatReadCountText(scope.row) }}
          </span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="createBy" width="84" label="创建人" />
      <el-table-column :show-overflow-tooltip="true" prop="publishTime" width="160" label="发布时间">
        <template #default="scope">
          {{ scope.row.publishTime || '-' }}
        </template>
      </el-table-column>
      <el-table-column
        v-if="checkPer(['notice:list', 'notice:edit', 'notice:del', 'notice:publish'])"
        label="操作"
        width="248"
        align="center"
        fixed="right"
      >
        <template #default="scope">
          <div class="table-action-group">
            <el-button size="small" link icon="View" @click="openPreview(scope.row.id)">预览</el-button>
            <el-popover
              v-if="scope.row.status !== 'PUBLISHED'"
              :ref="el => setPopoverRef('pub-' + scope.row.id, el)"
              v-permission="['notice:publish']"
              placement="top"
              popper-class="confirm-popover"
            >
              <div class="confirm-popover-body">
                <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
                <span class="confirm-popover-msg">确定发布并实时推送「{{ scope.row.title }}」吗？</span>
              </div>
              <div class="confirm-popover-actions">
                <el-button size="small" @click="closePopover('pub-' + scope.row.id)">取消</el-button>
                <el-button
                  :loading="actionRowId === scope.row.id"
                  type="primary"
                  size="small"
                  @click="handlePublish(scope.row)"
                >
                  确定
                </el-button>
              </div>
              <template #reference>
                <el-button size="small" link icon="Promotion">发布</el-button>
              </template>
            </el-popover>
            <el-popover
              v-else
              :ref="el => setPopoverRef('rev-' + scope.row.id, el)"
              v-permission="['notice:publish']"
              placement="top"
              popper-class="confirm-popover"
            >
              <div class="confirm-popover-body">
                <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
                <span class="confirm-popover-msg">确定撤回通知「{{ scope.row.title }}」吗？撤回后用户端将不再显示。</span>
              </div>
              <div class="confirm-popover-actions">
                <el-button size="small" @click="closePopover('rev-' + scope.row.id)">取消</el-button>
                <el-button
                  :loading="actionRowId === scope.row.id"
                  type="primary"
                  size="small"
                  @click="handleRevoke(scope.row)"
                >
                  确定
                </el-button>
              </div>
              <template #reference>
                <el-button size="small" link icon="RefreshLeft" style="color: #d97706;">撤回</el-button>
              </template>
            </el-popover>
            <el-button
              v-permission="['notice:edit']"
              size="small"
              link
              icon="Edit"
              :disabled="scope.row.status === 'PUBLISHED'"
              @click="crud.toEdit(scope.row)"
            >编辑</el-button>
            <el-popover
              :ref="el => setPopoverRef('del-' + scope.row.id, el)"
              v-permission="['notice:del']"
              placement="top"
              popper-class="confirm-popover"
            >
              <div class="confirm-popover-body">
                <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
                <span class="confirm-popover-msg">确定删除该条通知公告吗？</span>
              </div>
              <div class="confirm-popover-actions">
                <el-button size="small" @click="closePopover('del-' + scope.row.id)">取消</el-button>
                <el-button
                  :loading="crud.dataStatus[crud.getDataId(scope.row)].delete === 2"
                  type="primary"
                  size="small"
                  @click="handleRowDelete(scope.row)"
                >
                  确定
                </el-button>
              </div>
              <template #reference>
                <el-button
                  size="small"
                  link
                  icon="Delete"
                  :disabled="scope.row.status === 'PUBLISHED'"
                  :style="scope.row.status === 'PUBLISHED' ? '' : 'color: #f53f3f;'"
                >删除</el-button>
              </template>
            </el-popover>
          </div>
        </template>
      </el-table-column>
    </el-table>

    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import crudNotice, { createAndPublish, getDetail, getNoticeReaders, publishNotice, revokeNotice, searchNoticeUsers, updateAndPublish } from '@/api/system/notice'
import DateRangePicker from '@/components/DateRangePicker'
import WangEditor from '@/components/WangEditor/index'
import { hasRichTextContent, sanitizeRichHtml } from '@/utils/sanitizeHtml'
import CRUD, { presenter, header, form } from '@crud/crud'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'
import rrOperation from '@crud/RR.operation'

const defaultForm = {
  id: null,
  title: null,
  type: 'NOTICE',
  level: 'NORMAL',
  content: '',
  targetType: 'ALL',
  targetUserIds: []
}

export default {
  name: 'Notice',
  components: { DateRangePicker, WangEditor, crudOperation, pagination, rrOperation },
  cruds() {
    return CRUD({
      title: '通知公告',
      url: 'api/notices',
      sort: 'id,desc',
      crudMethod: { ...crudNotice }
    })
  },
  mixins: [presenter(), header(), form(defaultForm)],
  data() {
    const validateTargetUsers = (rule, value, callback) => {
      if (this.form.targetType === 'USER' && (!Array.isArray(value) || value.length === 0)) {
        callback(new Error('请至少选择一位接收用户'))
      } else {
        callback()
      }
    }
    const validateContent = (rule, value, callback) => {
      if (!hasRichTextContent(value)) {
        callback(new Error('请输入正文内容'))
      } else {
        callback()
      }
    }
    return {
      userOptions: [],
      userSearchLoading: false,
      actionRowId: null,
      savePublishLoading: false,
      contentTouched: false,
      noticeEditRequest: 0,
      previewVisible: false,
      previewLoading: false,
      previewData: null,
      readersVisible: false,
      readersHistory: false,
      readersRequest: 0,
      readersLoading: false,
      readersNotice: null,
      readersList: [],
      readersTotal: 0,
      readersPage: 0,
      readersSize: 10,
      readersQuery: {
        blurry: ''
      },
      rules: {
        title: [
          { required: true, message: '请输入通知标题', trigger: 'blur' }
        ],
        type: [
          { required: true, message: '请选择通知类型', trigger: 'change' }
        ],
        level: [
          { required: true, message: '请选择重要程度', trigger: 'change' }
        ],
        targetType: [
          { required: true, message: '请选择推送范围', trigger: 'change' }
        ],
        targetUserIds: [
          { validator: validateTargetUsers, trigger: 'change' }
        ],
        content: [
          { required: true, validator: validateContent, trigger: 'change' }
        ]
      },
      permission: {
        add: ['notice:add'],
        edit: ['notice:edit'],
        del: ['notice:del']
      }
    }
  },
  computed: {
    canSaveAndPublish() {
      if (this.crud.status.edit > 0) {
        return this.checkPer(['notice:edit']) && this.checkPer(['notice:publish'])
      }
      return this.checkPer(['notice:add']) && this.checkPer(['notice:publish'])
    },
    readersHeaderCountText() {
      if (!this.readersNotice) {
        return ''
      }
      const read = this.readersNotice.readCount || 0
      if (this.readersNotice.targetType === 'USER') {
        return `已读 ${read} / ${this.readersNotice.targetCount || 0} 人`
      }
      return `已读 ${read} 人`
    }
  },
  created() {
    this.popoverRefs = {}
    this.crud.optShow = {
      add: true,
      edit: true,
      del: true,
      download: false,
      reset: true
    }
  },
  methods: {
    [CRUD.HOOK.beforeToAdd]() {
      this.noticeEditRequest += 1
      this.contentTouched = false
      this.form.targetUserIds = []
      this.loadUserOptions('')
      this.$nextTick(() => {
        if (this.$refs.form) {
          this.$refs.form.clearValidate()
        }
      })
    },
    [CRUD.HOOK.beforeToEdit](crud, row) {
      const requestId = ++this.noticeEditRequest
      this.contentTouched = false
      this.form.targetUserIds = Array.isArray(row && row.targetUserIdList) ? [...row.targetUserIdList] : []
      this.loadUserOptions('')
      if (row && row.id && row.targetType === 'USER') {
        // 列表已提供正文和接收人 ID，详情只用来补齐已选用户的显示名称。
        getDetail(row.id).then(detail => {
          if (detail && this.noticeEditRequest === requestId && this.crud.status.edit === CRUD.STATUS.PREPARED) {
            this.mergeUserOptions(detail.targetUsers)
          }
        }).catch(() => {})
      }
    },
    sanitizeRichHtml,
    handleEditorInput(val) {
      if (!this.contentTouched && !hasRichTextContent(val)) {
        return
      }
      this.contentTouched = true
      if (this.$refs.form) {
        this.$refs.form.validateField('content')
      }
    },
    [CRUD.HOOK.beforeSubmit]() {
      if (this.form.targetType !== 'USER') {
        this.form.targetUserIds = []
      }
    },
    checkboxT(row) {
      return row.status !== 'PUBLISHED'
    },
    typeLabel(type) {
      return type === 'ANNOUNCEMENT' ? '公告' : '通知'
    },
    levelLabel(level) {
      if (level === 'URGENT') {
        return '紧急'
      }
      if (level === 'IMPORTANT') {
        return '重要'
      }
      return '普通'
    },
    levelTagType(level) {
      if (level === 'URGENT') {
        return 'danger'
      }
      if (level === 'IMPORTANT') {
        return 'warning'
      }
      return 'info'
    },
    statusLabel(status) {
      if (status === 'PUBLISHED') {
        return '已发布'
      }
      if (status === 'REVOKED') {
        return '已撤回'
      }
      return '草稿'
    },
    statusTagType(status) {
      if (status === 'PUBLISHED') {
        return 'success'
      }
      if (status === 'REVOKED') {
        return 'warning'
      }
      return 'info'
    },
    targetLabel(row) {
      if (!row) {
        return '-'
      }
      if (row.targetType === 'USER') {
        const cnt = row.targetCount || (Array.isArray(row.targetUserIdList) ? row.targetUserIdList.length : 0)
        return `指定 ${cnt} 人`
      }
      return '全部用户'
    },
    formatUserOption(item) {
      if (!item) {
        return ''
      }
      const nick = item.nickName ? `（${item.nickName}）` : ''
      const dept = item.deptName ? ` - ${item.deptName}` : ''
      return `${item.username}${nick}${dept}`
    },
    handleTargetTypeChange(val) {
      if (val === 'USER' && this.userOptions.length === 0) {
        this.loadUserOptions('')
      }
      if (val === 'ALL') {
        this.form.targetUserIds = []
      }
    },
    handleSearchUsers(query) {
      this.loadUserOptions(query)
    },
    loadUserOptions(blurry) {
      this.userSearchLoading = true
      searchNoticeUsers(blurry).then(res => {
        this.userSearchLoading = false
        this.mergeUserOptions(res, !blurry)
      }).catch(() => {
        this.userSearchLoading = false
      })
    },
    mergeUserOptions(list, replace = false) {
      const next = Array.isArray(list) ? list : []
      if (replace) {
        const selectedIds = new Set(Array.isArray(this.form.targetUserIds) ? this.form.targetUserIds : [])
        const preserved = this.userOptions.filter(opt => selectedIds.has(opt.id) && !next.some(n => n.id === opt.id))
        this.userOptions = [...preserved, ...next]
        return
      }
      const merged = [...this.userOptions]
      next.forEach(item => {
        if (item && item.id && !merged.some(existing => existing.id === item.id)) {
          merged.push(item)
        }
      })
      this.userOptions = merged
    },
    openPreview(id) {
      if (!id) {
        return
      }
      this.previewVisible = true
      this.previewLoading = true
      this.previewData = null
      getDetail(id).then(res => {
        this.previewData = res || null
        this.previewLoading = false
      }).catch(() => {
        this.previewLoading = false
      })
    },
    formatReadCountText(row) {
      if (!row) {
        return '0'
      }
      const read = row.readCount || 0
      if (row.targetType === 'USER') {
        return `${read} / ${row.targetCount || 0}`
      }
      return String(read)
    },
    openReadersDialog(row) {
      if (!row || !row.id) {
        return
      }
      this.readersNotice = row
      this.readersHistory = false
      this.readersQuery.blurry = ''
      this.readersPage = 0
      this.readersList = []
      this.readersTotal = 0
      this.readersVisible = true
      this.loadReadersList()
    },
    handleReadersSearch() {
      this.readersPage = 0
      this.loadReadersList()
    },
    resetReadersQuery() {
      this.readersHistory = false
      this.readersQuery.blurry = ''
      this.readersPage = 0
      this.loadReadersList()
    },
    handleReadersClosed() {
      this.readersRequest += 1
      this.readersLoading = false
      this.readersHistory = false
      this.readersQuery.blurry = ''
      this.readersList = []
      this.readersTotal = 0
      this.readersNotice = null
    },
    loadReadersList() {
      if (!this.readersNotice || !this.readersNotice.id) {
        return
      }
      const requestId = ++this.readersRequest
      this.readersLoading = true
      const blurry = this.readersQuery.blurry ? this.readersQuery.blurry.trim() : ''
      const params = {
        page: this.readersPage,
        size: this.readersSize,
        history: this.readersHistory
      }
      if (blurry) {
        params.blurry = blurry
      }
      getNoticeReaders(this.readersNotice.id, params).then(res => {
        if (requestId !== this.readersRequest) {
          return
        }
        this.readersList = Array.isArray(res && res.content) ? res.content : []
        const total = Number(res && res.totalElements) || 0
        this.readersTotal = total
        if (!blurry && !params.history && this.readersNotice && this.readersNotice.readCount !== total) {
          this.readersNotice.readCount = total
        }
        this.readersLoading = false
      }).catch(() => {
        if (requestId !== this.readersRequest) {
          return
        }
        this.readersList = []
        this.readersTotal = 0
        this.readersLoading = false
      })
    },
    handleReadersPageChange(val) {
      this.readersPage = val - 1
      this.loadReadersList()
    },
    handleReadersSizeChange(val) {
      this.readersSize = val
      this.readersPage = 0
      this.loadReadersList()
    },
    getReaderRowIndex(index) {
      return this.readersPage * this.readersSize + index + 1
    },
    handleSaveAndPublish() {
      if (this.savePublishLoading || this.crud.status.cu === 2 || !this.$refs.form) {
        return
      }
      this.contentTouched = true
      this.$refs.form.validate(valid => {
        if (!valid) {
          return
        }
        const isEdit = this.crud.status.edit > 0
        const payload = {
          id: isEdit ? this.form.id : null,
          title: this.form.title,
          type: this.form.type,
          level: this.form.level,
          content: this.form.content,
          targetType: this.form.targetType,
          targetUserIds: this.form.targetType === 'USER' && Array.isArray(this.form.targetUserIds)
            ? [...this.form.targetUserIds]
            : []
        }
        this.savePublishLoading = true
        const req = isEdit ? updateAndPublish(payload) : createAndPublish(payload)
        req.then(() => {
          this.savePublishLoading = false
          this.crud.cancelCU()
          this.$notify({
            title: '发布成功',
            message: `通知「${payload.title}」已发布并实时推送`,
            type: 'success',
            duration: 2500
          })
          this.crud.toQuery()
        }).catch(() => {
          this.savePublishLoading = false
        })
      })
    },
    setPopoverRef(key, el) {
      if (!this.popoverRefs) {
        this.popoverRefs = {}
      }
      if (el) {
        this.popoverRefs[key] = el
      } else {
        delete this.popoverRefs[key]
      }
    },
    closePopover(key) {
      const pop = this.popoverRefs && this.popoverRefs[key]
      if (!pop) return
      if (typeof pop.hide === 'function') {
        pop.hide()
      } else if (typeof pop.doClose === 'function') {
        pop.doClose()
      }
    },
    handlePublish(row) {
      if (!row || !row.id) {
        return
      }
      this.actionRowId = row.id
      publishNotice(row.id).then(() => {
        this.actionRowId = null
        this.closePopover('pub-' + row.id)
        this.$notify({
          title: '发布成功',
          message: `通知「${row.title}」已发布并实时推送`,
          type: 'success',
          duration: 2500
        })
        this.crud.toQuery()
      }).catch(() => {
        this.actionRowId = null
      })
    },
    handleRevoke(row) {
      if (!row || !row.id) {
        return
      }
      this.actionRowId = row.id
      revokeNotice(row.id).then(() => {
        this.actionRowId = null
        this.closePopover('rev-' + row.id)
        this.$notify({
          title: '撤回成功',
          message: `通知「${row.title}」已撤回`,
          type: 'success',
          duration: 2500
        })
        this.crud.toQuery()
      }).catch(() => {
        this.actionRowId = null
      })
    },
    handleRowDelete(row) {
      this.closePopover('del-' + row.id)
      this.crud.doDelete(row)
    }
  }
}
</script>

<style lang="scss" scoped>
.notice-title-link {
  color: var(--theme-color, #1677ff);
  cursor: pointer;

  &:hover {
    text-decoration: underline;
  }
}

.read-count-link {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
  font-variant-numeric: tabular-nums;
  transition: opacity 0.15s ease;

  &:hover {
    opacity: 0.8;
  }
}

.read-count-empty {
  cursor: pointer;
  font-size: 12.5px;
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
  transition: color 0.15s ease;

  &:hover {
    color: var(--theme-color, #1677ff);
  }
}

.read-count-draft {
  color: #94a3b8;
  font-variant-numeric: tabular-nums;
}

.readers-dialog-title {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
  padding-right: 28px;

  .readers-title-main {
    flex-shrink: 0;
    font-size: 16px;
    font-weight: 600;
    color: #1f2937;
  }

  .readers-title-notice {
    flex: 1;
    min-width: 0;
    font-size: 13px;
    color: #64748b;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }

  .readers-title-count {
    flex-shrink: 0;
    font-size: 12px;
    font-weight: 500;
    color: var(--theme-color, #1677ff);
    background: #eff6ff;
    padding: 2px 8px;
    border-radius: 10px;
    font-variant-numeric: tabular-nums;
  }
}

.readers-toolbar {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 12px;
}

.readers-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.notice-preview-box {
  min-height: 80px;
}

.preview-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f2f5;

  .meta-item {
    font-size: 12.5px;
    color: #64748b;
  }
}

.preview-receivers {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-top: 10px;
  padding: 8px 10px;
  background: #f8fafc;
  border-radius: 6px;

  .receiver-label {
    font-size: 12.5px;
    color: #64748b;
  }
}

.preview-content {
  margin-top: 14px;
}

.notice-editor-wrap {
  width: 100%;
  line-height: normal;

  :deep(> div) {
    border-color: #dcdfe6 !important;
    border-radius: 6px;
    overflow: hidden;
  }

  :deep(.w-e-bar) {
    border-bottom-color: #ebeef5 !important;
  }
}

.notice-rich-content {
  font-size: 14px;
  line-height: 1.75;
  color: #1f2937;
  word-break: break-word;

  :deep(p) {
    margin: 0 0 10px;
    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(h1),
  :deep(h2),
  :deep(h3),
  :deep(h4) {
    margin: 14px 0 8px;
    font-weight: 600;
    color: #111827;
    line-height: 1.4;
  }

  :deep(ul),
  :deep(ol) {
    margin: 6px 0 10px;
    padding-left: 22px;
  }

  :deep(blockquote) {
    margin: 10px 0;
    padding: 8px 14px;
    border-left: 3px solid var(--theme-color, #1677ff);
    background: #f8fafc;
    color: #475569;
    border-radius: 0 6px 6px 0;
  }

  :deep(pre) {
    margin: 10px 0;
    padding: 12px 14px;
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 6px;
    overflow-x: auto;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;
  }

  :deep(code) {
    padding: 2px 5px;
    background: #f1f5f9;
    border-radius: 4px;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 12.5px;
  }

  :deep(pre code) {
    padding: 0;
    background: transparent;
  }

  :deep(table) {
    width: 100%;
    border-collapse: collapse;
    margin: 10px 0;
    font-size: 13px;
  }

  :deep(th),
  :deep(td) {
    border: 1px solid #e2e8f0;
    padding: 6px 10px;
    text-align: left;
  }

  :deep(th) {
    background: #f8fafc;
    font-weight: 600;
  }

  :deep(img) {
    max-width: 100%;
    height: auto;
    border-radius: 6px;
    display: inline-block;
    margin: 4px 0;
  }

  :deep(a) {
    color: var(--theme-color, #1677ff);
    text-decoration: underline;
  }
}
</style>

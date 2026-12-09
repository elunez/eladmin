<template>
  <div>
    <el-drawer
      :visible.sync="drawerVisible"
      :with-header="true"
      :wrapper-closable="true"
      append-to-body
      size="760px"
      custom-class="dict-detail-drawer"
    >
      <div slot="title" class="drawer-title-bar">
        <span class="drawer-title-text">{{ dict ? (dict.description || dict.name) : '字典项管理' }}</span>
        <span v-if="dict && dict.name" class="drawer-code-pill">{{ dict.name }}</span>
        <span class="drawer-count-text">共 {{ crud.page.total }} 项</span>
      </div>

      <div class="drawer-body">
        <!--工具栏-->
        <div class="drawer-toolbar">
          <div class="drawer-filters">
            <el-input
              v-model="query.label"
              clearable
              size="small"
              placeholder="输入字典标签搜索"
              style="width: 200px;"
              @keyup.enter.native="crud.toQuery"
            />
            <el-select
              v-model="query.enabled"
              clearable
              size="small"
              placeholder="状态"
              style="width: 105px;"
              @change="crud.toQuery"
            >
              <el-option label="启用" :value="true" />
              <el-option label="停用" :value="false" />
            </el-select>
            <el-button size="small" type="primary" icon="el-icon-search" @click="crud.toQuery">搜索</el-button>
            <el-button size="small" icon="el-icon-refresh-left" @click="resetDrawerQuery">重置</el-button>
          </div>
          <el-button
            v-permission="permission.add"
            size="small"
            type="primary"
            plain
            icon="el-icon-plus"
            @click="crud.toAdd()"
          >新增字典项</el-button>
        </div>

        <!--字典项表格-->
        <el-table
          ref="table"
          v-loading="crud.loading"
          :data="crud.data"
          style="width: 100%;"
        >
          <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
          <el-table-column :show-overflow-tooltip="true" prop="label" min-width="150" label="字典标签">
            <template slot-scope="scope">
              <el-tag
                v-if="scope.row.tagType"
                size="small"
                :type="resolveTagType(scope.row.tagType)"
                :class="{ 'is-disabled-label': scope.row.enabled === false }"
              >{{ scope.row.label }}</el-tag>
              <span v-else :class="{ 'is-disabled-label': scope.row.enabled === false }">{{ scope.row.label }}</span>
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="value" min-width="160" label="字典值">
            <template slot-scope="scope">
              <span class="dict-value-code">{{ scope.row.value }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="dictSort" width="70" align="center" label="排序" />
          <el-table-column prop="enabled" width="90" align="center" label="状态">
            <template slot-scope="scope">
              <el-switch
                v-if="checkPer(['admin', 'dict:edit'])"
                :value="scope.row.enabled !== false"
                :disabled="statusLoadingId === scope.row.id"
                @change="val => handleToggleEnabled(scope.row, val)"
              />
              <el-tag v-else size="mini" :type="scope.row.enabled === false ? 'info' : 'success'">
                {{ scope.row.enabled === false ? '停用' : '启用' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column
            v-if="checkPer(['admin','dict:edit','dict:del'])"
            label="操作"
            width="132"
            align="center"
            fixed="right"
          >
            <template slot-scope="scope">
              <udOperation
                :data="scope.row"
                :permission="permission"
              />
            </template>
          </el-table-column>
        </el-table>

        <!--分页组件-->
        <pagination />
      </div>
    </el-drawer>

    <!--新增/编辑字典项弹窗-->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :visible="crud.status.cu > 0"
      :title="crud.status.title"
      width="500px"
    >
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="80px">
        <el-form-item label="字典标签" prop="label">
          <el-input v-model.trim="form.label" placeholder="例如：启用" />
        </el-form-item>
        <el-form-item label="字典值" prop="value">
          <el-input v-model.trim="form.value" placeholder="例如：true" />
        </el-form-item>
        <el-form-item label="标签样式" prop="tagType">
          <el-select v-model="form.tagType" clearable style="width: 100%;" placeholder="默认（纯文本）">
            <el-option
              v-for="item in tagTypeOptions"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            >
              <div class="tag-option-row">
                <el-tag size="mini" :type="resolveTagType(item.value)">{{ item.label }}</el-tag>
                <span class="tag-option-code">{{ item.value }}</span>
              </div>
            </el-option>
          </el-select>
        </el-form-item>
        <el-row :gutter="16" class="detail-dialog-row">
          <el-col :span="12">
            <el-form-item label="排序" prop="dictSort" style="margin-bottom: 0;">
              <el-input-number v-model.number="form.dictSort" :min="0" :max="999" controls-position="right" style="width: 100%;" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态" prop="enabled" label-width="56px" style="margin-bottom: 0;">
              <el-radio-group v-model="form.enabled">
                <el-radio :label="true">启用</el-radio>
                <el-radio :label="false">停用</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <div slot="footer" class="dialog-footer">
        <el-button type="text" @click="crud.cancelCU">取消</el-button>
        <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<script>
import crudDictDetail from '@/api/system/dictDetail'
import CRUD, { presenter, header, form } from '@crud/crud'
import pagination from '@crud/Pagination'
import udOperation from '@crud/UD.operation'

const defaultForm = { id: null, label: null, value: null, tagType: '', dictSort: 1, enabled: true }

const TAG_TYPE_OPTIONS = [
  { value: 'primary', label: '主要' },
  { value: 'success', label: '成功' },
  { value: 'warning', label: '警告' },
  { value: 'danger', label: '危险' },
  { value: 'info', label: '信息' }
]

/**
 * 数据字典明细管理子面板（联动主表选中字典展示与维护键值对）
 */
export default {
  name: 'DictDetailDrawer',
  components: { pagination, udOperation },
  cruds() {
    return [
      CRUD({
        title: '字典项',
        url: 'api/dictDetail',
        query: { dictName: '', label: '', enabled: null },
        sort: ['dictSort,asc', 'id,asc'],
        crudMethod: { ...crudDictDetail },
        optShow: {
          add: true,
          edit: true,
          del: true,
          reset: false
        },
        queryOnPresenterCreated: false
      })
    ]
  },
  mixins: [
    presenter(),
    header(),
    form(function() {
      return Object.assign({ dict: { id: this.dictId }}, defaultForm)
    })
  ],
  props: {
    visible: {
      type: Boolean,
      default: false
    },
    dict: {
      type: Object,
      default: null
    },
    permission: {
      type: Object,
      default: () => ({
        add: ['admin', 'dict:add'],
        edit: ['admin', 'dict:edit'],
        del: ['admin', 'dict:del']
      })
    }
  },
  data() {
    return {
      dictId: null,
      statusLoadingId: null,
      tagTypeOptions: TAG_TYPE_OPTIONS,
      rules: {
        label: [
          { required: true, message: '请输入字典标签', trigger: 'blur' }
        ],
        value: [
          { required: true, message: '请输入字典值', trigger: 'blur' }
        ],
        dictSort: [
          { required: true, message: '请输入序号', trigger: 'blur', type: 'number' }
        ]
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
      if (val && this.dict && this.dict.name) {
        this.loadForDict(this.dict)
      }
    },
    dict(val, oldVal) {
      if (!this.visible || !val || !val.name) {
        return
      }
      if (oldVal && val.id === oldVal.id && val.name === oldVal.name) {
        return
      }
      if (this.dictId === val.id && this.query.dictName === val.name) {
        return
      }
      this.loadForDict(val)
    }
  },
  methods: {
    getCurrentDictId() {
      return (this.dict && this.dict.id != null) ? this.dict.id : this.dictId
    },
    loadForDict(dict) {
      this.dictId = dict.id
      this.query.dictName = dict.name
      this.query.label = ''
      this.query.enabled = null
      this.crud.toQuery()
    },
    resetDrawerQuery() {
      this.query.label = ''
      this.query.enabled = null
      this.crud.toQuery()
    },
    resolveTagType(tagType) {
      return tagType === 'primary' ? '' : (tagType || '')
    },
    getNextSort() {
      const rows = Array.isArray(this.crud.data) ? this.crud.data : []
      if (rows.length === 0) {
        return 1
      }
      const maxSort = rows.reduce((max, item) => {
        const current = Number(item.dictSort)
        return Number.isFinite(current) && current < 999 ? Math.max(max, current) : max
      }, 0)
      return Math.min(maxSort + 1, 999)
    },
    handleToggleEnabled(row, enabled) {
      const previous = row.enabled !== false
      const targetDictId = this.getCurrentDictId()
      this.statusLoadingId = row.id
      row.enabled = enabled
      crudDictDetail.edit({
        id: row.id,
        dict: { id: targetDictId },
        label: row.label,
        value: row.value,
        tagType: row.tagType || '',
        dictSort: row.dictSort,
        enabled
      }).then(() => {
        this.$message.success(enabled ? '已启用该字典项' : '已停用该字典项')
        this.$emit('changed')
      }).catch(() => {
        row.enabled = previous
      }).finally(() => {
        this.statusLoadingId = null
      })
    },
    [CRUD.HOOK.beforeToAdd](crud, form) {
      delete form.dictId
      form.dict = { id: this.getCurrentDictId() }
      form.tagType = ''
      form.enabled = true
      form.dictSort = this.getNextSort()
    },
    [CRUD.HOOK.beforeToEdit](crud, form) {
      delete form.dictId
      form.dict = { id: this.getCurrentDictId() }
      form.tagType = form.tagType || ''
      form.enabled = form.enabled !== false
    },
    [CRUD.HOOK.beforeSubmit](crud) {
      delete crud.form.dictId
      crud.form.dict = { id: this.getCurrentDictId() }
    },
    [CRUD.HOOK.afterSubmit]() {
      this.$emit('changed')
    },
    [CRUD.HOOK.afterDelete]() {
      this.$emit('changed')
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
::v-deep .el-input-number .el-input__inner {
  text-align: left;
}

.drawer-title-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.drawer-title-text {
  font-size: 16px;
  font-weight: 600;
  color: #1f2937;
}

.drawer-code-pill {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  color: #475569;
  background: #f1f5f9;
  border-radius: 4px;
  padding: 2px 8px;
  line-height: 18px;
}

.drawer-count-text {
  font-size: 12.5px;
  color: #94a3b8;
  font-weight: 400;
}

.drawer-body {
  padding: 20px 24px 24px;
}

.drawer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
}

.drawer-filters {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.dict-value-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12.5px;
  color: #334155;
}

.is-disabled-label {
  opacity: 0.55;
  text-decoration: line-through;
}

.tag-option-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
}

.tag-option-code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  color: #94a3b8;
}

.detail-dialog-row {
  display: flex;
  flex-wrap: wrap;
}
</style>

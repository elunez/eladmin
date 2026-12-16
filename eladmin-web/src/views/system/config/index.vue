<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input
          v-model="query.blurry"
          clearable
          size="small"
          placeholder="输入参数名称、键名或备注搜索"
          style="width: 240px;"
          class="filter-item"
          @keyup.enter="crud.toQuery"
        />
        <el-select
          v-model="query.builtIn"
          clearable
          size="small"
          placeholder="系统内置"
          class="filter-item"
          style="width: 120px;"
          @change="crud.toQuery"
        >
          <el-option label="是" :value="true" />
          <el-option label="否" :value="false" />
        </el-select>
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <crudOperation :permission="permission">
        <template #right>
          <el-button
            v-permission="['config:edit']"
            :loading="refreshLoading"
            class="filter-item"
            size="small"
            type="info"
            plain
            icon="Refresh"
            @click="handleRefreshCache"
          >
            刷新缓存
          </el-button>
        </template>
      </crudOperation>
    </div>

    <!--新增/编辑参数弹窗-->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :model-value="crud.status.cu > 0"
      :title="crud.status.title"
      width="520px"
    >
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="80px">
        <el-form-item label="参数名称" prop="name">
          <el-input v-model.trim="form.name" placeholder="例如：用户初始密码" maxlength="120" />
        </el-form-item>
        <el-form-item label="参数键名" prop="configKey">
          <el-input
            v-model.trim="form.configKey"
            :disabled="isBuiltInEditing"
            placeholder="例如：sys.user.initPassword"
            maxlength="120"
          />
          <div class="config-form-hint">
            {{ isBuiltInEditing ? '系统内置参数不允许修改参数键名' : '须以字母开头，可包含字母、数字、点、下划线和连字符' }}
          </div>
        </el-form-item>
        <el-form-item label="参数键值" prop="configValue">
          <el-input
            v-model="form.configValue"
            type="textarea"
            :rows="2"
            maxlength="1000"
            placeholder="请输入参数键值（可选参数可留空，如备案号）"
          />
        </el-form-item>
        <el-form-item label="系统内置" prop="builtIn">
          <el-radio-group v-model="form.builtIn" :disabled="isBuiltInEditing">
            <el-radio :value="true">是</el-radio>
            <el-radio :value="false">否</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="排序" prop="configSort">
          <el-input-number v-model.number="form.configSort" :min="0" :max="999" controls-position="right" style="width: 140px;" />
          <span class="config-form-hint" style="display: inline-block; margin-left: 10px; margin-top: 0;">数值越小排在越前面</span>
        </el-form-item>
        <el-form-item label="备注" prop="remark" style="margin-bottom: 0;">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="500"
            placeholder="选填：说明参数用途与可选值"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="crud.cancelCU">取消</el-button>
          <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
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
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="64" />
      <el-table-column :show-overflow-tooltip="true" prop="name" width="136" label="参数名称" />
      <el-table-column :show-overflow-tooltip="true" prop="configKey" width="225" label="参数键名">
        <template #default="scope">
          <span class="config-key-link" title="点击复制参数键名" @click.stop="copyConfigKey(scope.row.configKey)">
            {{ scope.row.configKey }}
          </span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="configValue" width="110" label="参数键值">
        <template #default="scope">
          {{ scope.row.configValue !== '' && scope.row.configValue != null ? scope.row.configValue : '-' }}
        </template>
      </el-table-column>
      <el-table-column prop="builtIn" width="90" label="系统内置">
        <template #default="scope">
          <el-tag :type="scope.row.builtIn ? 'primary' : 'info'" size="small" effect="plain">
            {{ scope.row.builtIn ? '是' : '否' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="configSort" width="68" align="center" label="排序" />
      <el-table-column :show-overflow-tooltip="true" prop="remark" min-width="180" label="备注">
        <template #default="scope">
          {{ scope.row.remark || '-' }}
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="createTime" width="168" label="创建日期" />
      <el-table-column
        v-if="checkPer(['config:edit', 'config:del'])"
        label="操作"
        width="135"
        align="center"
        fixed="right"
      >
        <template #default="scope">
          <udOperation
            :data="scope.row"
            :permission="permission"
            :disabled-dle="Boolean(scope.row.builtIn)"
          />
        </template>
      </el-table-column>
    </el-table>

    <!--分页组件-->
    <pagination />
  </div>
</template>

<script>
import crudConfig, { refreshCache } from '@/api/system/config'
import { useSettingsStore } from '@/store'
import DateRangePicker from '@/components/DateRangePicker'
import CRUD, { presenter, header, form } from '@crud/crud'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'
import rrOperation from '@crud/RR.operation'
import udOperation from '@crud/UD.operation'

const defaultForm = {
  id: null,
  name: null,
  configKey: null,
  configValue: '',
  builtIn: false,
  configSort: 99,
  remark: null
}

const KEY_PATTERN = /^[A-Za-z][A-Za-z0-9._-]{0,119}$/

export default {
  name: 'SysConfig',
  components: { DateRangePicker, crudOperation, pagination, rrOperation, udOperation },
  cruds() {
    return CRUD({
      title: '参数配置',
      url: 'api/config',
      sort: ['builtIn,desc', 'configSort,asc', 'id,asc'],
      crudMethod: { ...crudConfig }
    })
  },
  mixins: [presenter(), header(), form(defaultForm)],
  data() {
    const validateKey = (rule, value, callback) => {
      if (!value) {
        callback(new Error('请输入参数键名'))
      } else if (!KEY_PATTERN.test(value)) {
        callback(new Error('参数键名须以字母开头，可包含字母、数字、点、下划线和连字符'))
      } else {
        callback()
      }
    }
    return {
      refreshLoading: false,
      editingBuiltIn: false,
      rules: {
        name: [
          { required: true, message: '请输入参数名称', trigger: 'blur' }
        ],
        configKey: [
          { required: true, validator: validateKey, trigger: 'blur' }
        ]
      },
      permission: {
        add: ['config:add'],
        edit: ['config:edit'],
        del: ['config:del']
      }
    }
  },
  computed: {
    isBuiltInEditing() {
      return this.crud.status.edit > 0 && this.editingBuiltIn
    }
  },
  methods: {
    [CRUD.HOOK.beforeToAdd]() {
      this.editingBuiltIn = false
    },
    [CRUD.HOOK.beforeToEdit](crud, row) {
      this.editingBuiltIn = Boolean(row && row.builtIn)
    },
    [CRUD.HOOK.afterToCU]() {
      // 保持内置标记状态在弹窗关闭后由下次打开刷新
    },
    [CRUD.HOOK.afterSubmit]() {
      useSettingsStore().loadSiteConfig()
    },
    checkboxT(row) {
      return !row.builtIn
    },
    handleRefreshCache() {
      this.refreshLoading = true
      refreshCache().then(() => {
        this.refreshLoading = false
        useSettingsStore().loadSiteConfig()
        this.$notify({
          title: '',
          message: '系统参数缓存已更新',
          type: 'success',
          duration: 2500
        })
      }).catch(() => {
        this.refreshLoading = false
      })
    },
    copyConfigKey(key) {
      if (!key) {
        return
      }
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(key).then(() => {
          this.$message.success('已复制参数键名：' + key)
        }).catch(() => {
          this.fallbackCopyText(key)
        })
      } else {
        this.fallbackCopyText(key)
      }
    },
    fallbackCopyText(text) {
      const input = document.createElement('input')
      input.value = text
      document.body.appendChild(input)
      input.select()
      try {
        document.execCommand('copy')
        this.$message.success('已复制参数键名：' + text)
      } catch (e) {
        this.$message.warning('当前浏览器不支持自动复制，请手动复制')
      }
      document.body.removeChild(input)
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.config-form-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
}

.config-key-link {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 13px;
  line-height: 1;
  color: var(--theme-color, #1677ff);
  cursor: pointer;
  transition: opacity 0.15s ease;

  &:hover {
    opacity: 0.8;
    text-decoration: underline;
  }
}
</style>

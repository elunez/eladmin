<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <!-- 搜索 -->
        <el-input v-model="query.jobName" clearable size="small" placeholder="输入任务名称搜索" style="width: 200px;" class="filter-item" @keyup.enter="crud.toQuery" />
        <date-range-picker v-model="query.createTime" class="date-item" />
        <rrOperation />
      </div>
      <crudOperation :permission="permission">
        <!-- 任务日志 -->
        <template #right>
          <el-button
            class="filter-item"
            size="small"
            type="info"
            plain
            icon="Tickets"
            @click="doLog"
          >日志</el-button>
        </template>
      </crudOperation>
      <Log ref="log" />
    </div>
    <!--Form表单-->
    <el-dialog :close-on-click-modal="false" :before-close="crud.cancelCU" :model-value="crud.status.cu > 0" :title="crud.status.title" append-to-body width="730px">
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="100px">
        <el-row :gutter="16" style="display: flex; flex-wrap: wrap;">
          <el-col :span="12">
            <el-form-item label="任务名称" prop="jobName">
              <el-input v-model="form.jobName" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务描述" prop="description" label-width="82px">
              <el-input v-model="form.description" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="Bean名称" prop="beanName">
              <el-input v-model="form.beanName" placeholder="已注册的 Bean 名称" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="执行方法" prop="methodName" label-width="82px">
              <el-input v-model="form.methodName" placeholder="已注册的任务方法" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="Cron表达式" prop="cronExpression">
              <el-input v-model="form.cronExpression" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="子任务" label-width="82px">
              <el-select
                v-model="subTaskIds"
                multiple
                clearable
                filterable
                style="width: 100%"
                placeholder="可选，按选择顺序执行"
              >
                <el-option
                  v-for="item in subTaskOptions"
                  :key="item.id"
                  :label="item.jobName"
                  :value="String(item.id)"
                >
                  <span class="subtask-option-row">
                    <span class="subtask-option-name">{{ item.jobName }}</span>
                    <span class="subtask-option-meta">{{ item.beanName }}.{{ item.methodName }}</span>
                  </span>
                </el-option>
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务负责人" prop="personInCharge">
              <el-input v-model="form.personInCharge" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="告警邮箱" prop="email" label-width="82px">
              <el-input v-model="form.email" placeholder="多个邮箱用逗号隔开" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="失败后暂停">
              <el-radio-group v-model="form.pauseAfterFailure">
                <el-radio :value="true">是</el-radio>
                <el-radio :value="false">否</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="任务状态" label-width="82px">
              <el-radio-group v-model="form.isPause">
                <el-radio :value="false">启用</el-radio>
                <el-radio :value="true">暂停</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="参数内容" style="margin-bottom: 0;">
              <el-input v-model="form.params" :rows="4" type="textarea" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="crud.cancelCU">取消</el-button>
          <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
        </div>
      </template>
    </el-dialog>
    <!--表格渲染-->
    <el-table ref="table" v-loading="crud.loading" :data="crud.data" style="width: 100%;" @selection-change="crud.selectionChangeHandler">
      <el-table-column :selectable="checkboxT" type="selection" width="48" />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
      <el-table-column :show-overflow-tooltip="true" prop="jobName" min-width="110" label="任务名称" />
      <el-table-column :show-overflow-tooltip="true" prop="beanName" min-width="100" label="Bean名称" />
      <el-table-column :show-overflow-tooltip="true" prop="methodName" min-width="95" label="执行方法" />
      <el-table-column :show-overflow-tooltip="true" prop="params" min-width="80" label="参数" />
      <el-table-column :show-overflow-tooltip="true" prop="cronExpression" min-width="118" label="Cron表达式" />
      <el-table-column :show-overflow-tooltip="true" prop="isPause" width="84" align="center" label="状态">
        <template #default="scope">
          <el-tag size="small" :type="scope.row.isPause ? 'warning' : 'success'">{{ scope.row.isPause ? '已暂停' : '运行中' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="115" label="描述" />
      <el-table-column :show-overflow-tooltip="true" prop="createTime" width="165" label="创建日期" />
      <el-table-column v-if="checkPer(['timing:edit','timing:del'])" label="操作" width="204" align="center" fixed="right">
        <template #default="scope">
          <div class="table-action-group">
            <el-button v-permission="['timing:edit']" size="small" link type="primary" @click="crud.toEdit(scope.row)">编辑</el-button>
            <el-button v-permission="['timing:edit']" link type="primary" size="small" @click="execute(scope.row.id)">执行</el-button>
            <el-button v-permission="['timing:edit']" link type="primary" size="small" @click="updateStatus(scope.row.id, scope.row.isPause ? '恢复' : '暂停')">
              {{ scope.row.isPause ? '恢复' : '暂停' }}
            </el-button>
            <el-popover
              v-if="checkPer(permission.del)"
              :ref="el => setPopoverRef(scope.row.id, el)"
              placement="top"
              :width="200"
              trigger="click"
              popper-class="confirm-popover"
            >
              <div class="confirm-popover-body">
                <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
                <span class="confirm-popover-msg">确定停止并删除该任务吗？</span>
              </div>
              <div class="confirm-popover-actions">
                <el-button size="small" @click="closePopover(scope.row.id)">取消</el-button>
                <el-button :loading="delLoading" type="primary" size="small" @click="delMethod(scope.row.id)">确定</el-button>
              </div>
              <template #reference>
                <el-button link type="danger" size="small" style="color: #f53f3f;">删除</el-button>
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
import crudJob from '@/api/system/timing'
import Log from './log'
import CRUD, { presenter, header, form, crud } from '@crud/crud'
import rrOperation from '@crud/RR.operation'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'
import DateRangePicker from '@/components/DateRangePicker'

const defaultForm = { id: null, jobName: null, subTask: null, beanName: null, methodName: null, params: null, cronExpression: null, pauseAfterFailure: true, isPause: false, personInCharge: null, email: null, description: null }
export default {
  name: 'Timing',
  components: { Log, pagination, crudOperation, rrOperation, DateRangePicker },
  cruds() {
    return CRUD({ title: '定时任务', url: 'api/jobs', crudMethod: { ...crudJob }})
  },
  mixins: [presenter(), header(), form(defaultForm), crud()],
  data() {
    return {
      delLoading: false,
      allJobs: [],
      subTaskIds: [],
      permission: {
        add: ['timing:add'],
        edit: ['timing:edit'],
        del: ['timing:del']
      },
      rules: {
        jobName: [
          { required: true, message: '请输入任务名称', trigger: 'blur' }
        ],
        description: [
          { required: true, message: '请输入任务描述', trigger: 'blur' }
        ],
        beanName: [
          { required: true, message: '请输入Bean名称', trigger: 'blur' }
        ],
        methodName: [
          { required: true, message: '请输入方法名称', trigger: 'blur' }
        ],
        cronExpression: [
          { required: true, message: '请输入Cron表达式', trigger: 'blur' }
        ],
        personInCharge: [
          { required: true, message: '请输入负责人名称', trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    subTaskOptions() {
      const currentId = this.form && this.form.id != null ? String(this.form.id) : null
      return this.allJobs.filter(item => item && item.id != null && String(item.id) !== currentId)
    }
  },
  methods: {
    loadSubTaskOptions() {
      crudJob.getAll().then(res => {
        this.allJobs = (res && Array.isArray(res.content)) ? res.content : []
      }).catch(() => {
        this.allJobs = Array.isArray(this.crud.data) ? this.crud.data : []
      })
    },
    parseSubTaskIds(subTask, currentId) {
      if (!subTask) {
        return []
      }
      const selfId = currentId != null ? String(currentId) : null
      return String(subTask)
        .split(/[,，]/)
        .map(item => item.trim())
        .filter(item => item && item !== selfId)
    },
    [CRUD.HOOK.beforeToCU](crud, form) {
      this.subTaskIds = this.parseSubTaskIds(form.subTask, form.id)
      this.loadSubTaskOptions()
    },
    [CRUD.HOOK.beforeSubmit](crud) {
      crud.form.subTask = this.subTaskIds.length > 0 ? this.subTaskIds.join(',') : null
    },
    // 执行
    execute(id) {
      crudJob.execution(id).then(() => {
        this.crud.notify('执行成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
      }).catch(() => {})
    },
    // 改变状态
    updateStatus(id, status) {
      crudJob.updateIsPause(id).then(() => {
        this.crud.refresh()
        this.crud.notify(status + '成功', CRUD.NOTIFICATION_TYPE.SUCCESS)
      }).catch(() => {})
    },
    setPopoverRef(id, el) {
      if (!this._popoverRefs) this._popoverRefs = {}
      if (el) {
        this._popoverRefs[id] = el
      } else {
        delete this._popoverRefs[id]
      }
    },
    closePopover(id) {
      const pop = this._popoverRefs && this._popoverRefs[id]
      if (pop && typeof pop.hide === 'function') {
        pop.hide()
      }
    },
    delMethod(id) {
      this.delLoading = true
      crudJob.del([id]).then(() => {
        this.delLoading = false
        this.closePopover(id)
        this.crud.dleChangePage(1)
        this.crud.delSuccessNotify()
        this.crud.refresh()
      }).catch(() => {
        this.delLoading = false
        this.closePopover(id)
      })
    },
    // 显示日志
    doLog() {
      this.$refs.log.dialog = true
      this.$refs.log.doInit()
    },
    checkboxT(row, rowIndex) {
      return row.id !== 1
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.subtask-option-row {
  display: inline-flex;
  align-items: center;
  justify-content: space-between;
  width: 100%;
  gap: 12px;
  vertical-align: top;
}

.subtask-option-name {
  min-width: 0;
  overflow: hidden;
  text-overflow: ellipsis;
}

.subtask-option-meta {
  flex-shrink: 0;
  font-size: 12px;
  color: #94a3b8;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
}
</style>

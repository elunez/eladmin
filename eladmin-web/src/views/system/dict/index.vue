<template>
  <div class="app-container">
    <!--工具栏-->
    <div class="head-container">
      <div v-if="crud.props.searchToggle">
        <el-input
          v-model="query.blurry"
          clearable
          size="small"
          placeholder="输入字典编码或名称搜索"
          style="width: 220px;"
          class="filter-item"
          @keyup.enter="crud.toQuery"
        />
        <rrOperation />
      </div>
      <crudOperation :permission="permission" />
    </div>

    <!--新增/编辑字典弹窗-->
    <el-dialog
      append-to-body
      :close-on-click-modal="false"
      :before-close="crud.cancelCU"
      :model-value="crud.status.cu > 0"
      :title="crud.status.title"
      width="500px"
    >
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="80px">
        <el-form-item label="字典编码" prop="name">
          <el-input v-model.trim="form.name" placeholder="例如：user_status" />
          <div class="dict-form-hint">供业务代码引用，建议使用小写下划线命名</div>
        </el-form-item>
        <el-form-item label="字典名称" prop="description" style="margin-bottom: 0;">
          <el-input v-model.trim="form.description" placeholder="例如：用户状态" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="crud.cancelCU">取消</el-button>
          <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
        </div>
      </template>
    </el-dialog>

    <!--全宽字典列表-->
    <el-table
      ref="table"
      v-loading="crud.loading"
      :data="crud.data"
      style="width: 100%;"
      @selection-change="crud.selectionChangeHandler"
    >
      <el-table-column type="selection" width="48" />
      <el-table-column type="index" :index="crud.getRowIndex" label="序号" width="72" />
      <el-table-column :show-overflow-tooltip="true" prop="name" min-width="180" label="字典编码">
        <template #default="scope">
          <span class="dict-code-link" @click="openDetailDrawer(scope.row)">
            {{ scope.row.name }}
          </span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="160" label="字典名称">
        <template #default="scope">
          {{ scope.row.description || '-' }}
        </template>
      </el-table-column>
      <el-table-column min-width="110" label="字典项">
        <template #default="scope">
          <span
            :class="getDetailCount(scope.row) > 0 ? 'dict-count-link' : 'dict-count-empty'"
            @click="openDetailDrawer(scope.row)"
          >
            {{ getDetailCount(scope.row) }} 项
          </span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="createTime" min-width="190" label="创建日期" />
      <el-table-column
        v-if="checkPer(['dict:list','dict:add','dict:edit','dict:del'])"
        label="操作"
        width="200"
        align="center"
        fixed="right"
      >
        <template #default="scope">
          <div class="dict-row-actions">
            <el-button
              size="small"
              link
              type="primary"
              icon="CollectionTag"
              class="dict-action-btn"
              @click.stop="openDetailDrawer(scope.row)"
            >字典项</el-button>
            <udOperation
              :data="scope.row"
              :permission="permission"
            />
          </div>
        </template>
      </el-table-column>
    </el-table>

    <!--分页组件-->
    <pagination />

    <!--字典项管理抽屉-->
    <dictDetail
      v-model:visible="detailDrawerVisible"
      :dict="activeDict"
      :permission="permission"
      @changed="handleDetailChanged"
    />
  </div>
</template>

<script>
import dictDetail from './dictDetail'
import crudDict from '@/api/system/dict'
import CRUD, { presenter, header, form } from '@crud/crud'
import crudOperation from '@crud/CRUD.operation'
import pagination from '@crud/Pagination'
import rrOperation from '@crud/RR.operation'
import udOperation from '@crud/UD.operation'

const defaultForm = { id: null, name: null, description: null }

export default {
  name: 'Dict',
  components: { crudOperation, pagination, rrOperation, udOperation, dictDetail },
  cruds() {
    return [
      CRUD({ title: '字典', url: 'api/dict', crudMethod: { ...crudDict }})
    ]
  },
  mixins: [presenter(), header(), form(defaultForm)],
  data() {
    return {
      detailDrawerVisible: false,
      activeDict: null,
      rules: {
        name: [
          { required: true, message: '请输入字典编码', trigger: 'blur' }
        ]
      },
      permission: {
        add: ['dict:add'],
        edit: ['dict:edit'],
        del: ['dict:del']
      }
    }
  },
  methods: {
    getDetailCount(row) {
      if (row && row.detailCount != null) {
        return row.detailCount
      }
      return Array.isArray(row && row.dictDetails) ? row.dictDetails.length : 0
    },
    openDetailDrawer(row) {
      if (!row) {
        return
      }
      this.activeDict = {
        id: row.id,
        name: row.name,
        description: row.description
      }
      this.detailDrawerVisible = true
    },
    handleDetailChanged() {
      this.crud.refresh()
    },
    // 主表刷新后同步当前已打开抽屉的字典标题/编码
    [CRUD.HOOK.afterRefresh]() {
      if (this.detailDrawerVisible && this.activeDict) {
        const latest = this.crud.data.find(item => item.id === this.activeDict.id)
        if (latest) {
          this.activeDict = {
            id: latest.id,
            name: latest.name,
            description: latest.description
          }
        }
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.dict-form-hint {
  margin-top: 6px;
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
}

.dict-code-link {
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

.dict-count-link {
  cursor: pointer;
  color: var(--theme-color, #1677ff);
  border-bottom: 1px dashed currentColor;
  padding-bottom: 1px;
  transition: opacity 0.15s ease;

  &:hover {
    opacity: 0.8;
  }
}

.dict-count-empty {
  cursor: pointer;
  font-size: 12.5px;
  color: #94a3b8;
  transition: color 0.15s ease;

  &:hover {
    color: var(--theme-color, #1677ff);
  }
}

.dict-row-actions {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;

  .dict-action-btn {
    font-size: 13px;
    padding: 2px 3px;
    margin-left: 0;
  }
}
</style>

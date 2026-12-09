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
          @keyup.enter.native="crud.toQuery"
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
      :visible="crud.status.cu > 0"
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
      <div slot="footer" class="dialog-footer">
        <el-button type="text" @click="crud.cancelCU">取消</el-button>
        <el-button :loading="crud.status.cu === 2" type="primary" @click="crud.submitCU">确认</el-button>
      </div>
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
      <el-table-column :show-overflow-tooltip="true" prop="name" min-width="135" label="字典编码">
        <template slot-scope="scope">
          <span class="dict-code-link" @click="openDetailDrawer(scope.row)">
            {{ scope.row.name }}
          </span>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="description" min-width="110" label="字典名称">
        <template slot-scope="scope">
          {{ scope.row.description || '-' }}
        </template>
      </el-table-column>
      <el-table-column min-width="340" label="字典项预览">
        <template slot-scope="scope">
          <el-popover
            placement="top-start"
            width="340"
            trigger="hover"
            :open-delay="180"
            :disabled="getDetails(scope.row).length <= maxPreviewCount"
          >
            <div class="dict-popover-content">
              <div class="dict-popover-header">
                <span class="dict-popover-title">{{ scope.row.description || scope.row.name }}</span>
                <span class="dict-popover-count">共 {{ getDetails(scope.row).length }} 项</span>
              </div>
              <div class="dict-popover-tags">
                <el-tag
                  v-for="item in getDetails(scope.row)"
                  :key="item.id || item.value"
                  size="mini"
                  :type="resolveTagType(item.tagType)"
                  :effect="item.tagType ? 'light' : 'plain'"
                  :class="['dict-popover-tag', { 'is-disabled-tag': item.enabled === false }]"
                >
                  {{ item.label }}
                </el-tag>
              </div>
              <div class="dict-popover-tip">点击预览区可打开抽屉搜索与维护</div>
            </div>
            <div slot="reference" class="dict-preview-cell" @click="openDetailDrawer(scope.row)">
              <template v-if="getDetails(scope.row).length > 0">
                <el-tag
                  v-for="item in getPreviewDetails(scope.row)"
                  :key="item.id || item.value"
                  size="mini"
                  :type="resolveTagType(item.tagType)"
                  :effect="item.tagType ? 'light' : 'plain'"
                  :class="['dict-preview-tag', { 'is-disabled-tag': item.enabled === false }]"
                >
                  {{ item.label }}
                </el-tag>
                <span v-if="getDetails(scope.row).length > maxPreviewCount" class="dict-preview-more">
                  +{{ getDetails(scope.row).length - maxPreviewCount }}
                </span>
              </template>
              <span v-else class="dict-preview-empty">暂无字典项，点击配置</span>
            </div>
          </el-popover>
        </template>
      </el-table-column>
      <el-table-column :show-overflow-tooltip="true" prop="createTime" width="180" label="创建日期" />
      <el-table-column
        v-if="checkPer(['admin','dict:list','dict:add','dict:edit','dict:del'])"
        label="操作"
        width="210"
        align="center"
        fixed="right"
      >
        <template slot-scope="scope">
          <div class="dict-row-actions">
            <el-button
              size="mini"
              type="text"
              icon="el-icon-collection-tag"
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
      :visible.sync="detailDrawerVisible"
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

const defaultForm = { id: null, name: null, description: null, dictDetails: [] }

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
      maxPreviewCount: 3,
      detailDrawerVisible: false,
      activeDict: null,
      rules: {
        name: [
          { required: true, message: '请输入字典编码', trigger: 'blur' }
        ]
      },
      permission: {
        add: ['admin', 'dict:add'],
        edit: ['admin', 'dict:edit'],
        del: ['admin', 'dict:del']
      }
    }
  },
  methods: {
    getDetails(row) {
      return Array.isArray(row && row.dictDetails) ? row.dictDetails : []
    },
    getPreviewDetails(row) {
      return this.getDetails(row).slice(0, this.maxPreviewCount)
    },
    resolveTagType(tagType) {
      if (!tagType) {
        return 'info'
      }
      return tagType === 'primary' ? '' : tagType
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
    // 编辑前将字典明细临时清空，避免操作日志入库数据过长
    [CRUD.HOOK.beforeToEdit](crud, form) {
      form.dictDetails = null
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
  color: var(--theme-color, #1677ff);
  cursor: pointer;
  transition: opacity 0.15s ease;

  &:hover {
    opacity: 0.8;
    text-decoration: underline;
  }
}

.dict-preview-cell {
  display: inline-flex;
  align-items: center;
  flex-wrap: nowrap;
  gap: 6px;
  max-width: 100%;
  overflow: hidden;
  cursor: pointer;
  min-height: 24px;
  vertical-align: middle;
}

.dict-preview-tag {
  margin: 0;
  border-radius: 4px;
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex-shrink: 0;

  &.is-disabled-tag {
    opacity: 0.55;
    border-style: dashed;
    text-decoration: line-through;
  }
}

.dict-preview-more {
  font-size: 12px;
  color: var(--theme-color, #1677ff);
  background: var(--theme-color-light, #ecf5ff);
  border-radius: 4px;
  padding: 0 6px;
  line-height: 20px;
  flex-shrink: 0;
  white-space: nowrap;
}

.dict-popover-content {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dict-popover-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.dict-popover-title {
  font-size: 13px;
  font-weight: 600;
  color: #1f2937;
}

.dict-popover-count {
  font-size: 12px;
  color: #94a3b8;
}

.dict-popover-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  max-height: 180px;
  overflow-y: auto;
}

.dict-popover-tag {
  margin: 0;
  border-radius: 4px;

  &.is-disabled-tag {
    opacity: 0.55;
    border-style: dashed;
    text-decoration: line-through;
  }
}

.dict-popover-tip {
  font-size: 12px;
  color: #94a3b8;
  border-top: 1px solid #f0f2f5;
  padding-top: 8px;
}

.dict-preview-empty {
  font-size: 12.5px;
  color: #94a3b8;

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

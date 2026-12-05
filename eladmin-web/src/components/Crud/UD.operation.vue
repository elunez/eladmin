<template>
  <div class="ud-operation">
    <el-button
      v-permission="permission.edit"
      :loading="crud.status.cu === 2"
      :disabled="disabledEdit"
      size="mini"
      type="text"
      icon="el-icon-edit"
      @click.stop="crud.toEdit(data)"
    >修改</el-button>
    <el-popover
      v-model="pop"
      v-permission="permission.del"
      placement="top"
      width="200"
      trigger="manual"
      @show="onPopoverShow"
      @hide="onPopoverHide"
    >
      <p class="ud-pop-msg">{{ msg }}</p>
      <div class="ud-pop-actions">
        <el-button size="mini" type="text" @click="doCancel">取消</el-button>
        <el-button
          :loading="crud.dataStatus[crud.getDataId(data)].delete === 2"
          type="primary"
          size="mini"
          @click="crud.doDelete(data)"
        >确定</el-button>
      </div>
      <el-button
        slot="reference"
        :disabled="disabledDle"
        type="text"
        size="mini"
        icon="el-icon-delete"
        class="ud-btn-delete"
        @click.stop="toDelete"
      >删除</el-button>
    </el-popover>
  </div>
</template>
<script>
import CRUD, { crud } from '@crud/crud'
export default {
  mixins: [crud()],
  props: {
    data: {
      type: Object,
      required: true
    },
    permission: {
      type: Object,
      required: true
    },
    disabledEdit: {
      type: Boolean,
      default: false
    },
    disabledDle: {
      type: Boolean,
      default: false
    },
    msg: {
      type: String,
      default: '确定删除本条数据吗？'
    }
  },
  data() {
    return {
      pop: false
    }
  },
  methods: {
    doCancel() {
      this.pop = false
      this.crud.cancelDelete(this.data)
    },
    toDelete() {
      this.pop = true
    },
    [CRUD.HOOK.afterDelete](crud, data) {
      if (data === this.data) {
        this.pop = false
      }
    },
    onPopoverShow() {
      setTimeout(() => {
        document.addEventListener('click', this.handleDocumentClick)
      }, 0)
    },
    onPopoverHide() {
      document.removeEventListener('click', this.handleDocumentClick)
    },
    handleDocumentClick(event) {
      this.pop = false
    }
  }
}
</script>

<style lang="scss" scoped>
.ud-operation {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
  white-space: nowrap;

  .el-button--text {
    font-size: 13px;
    padding: 2px 3px;
    margin-left: 0;
  }

  .ud-btn-delete {
    color: #f53f3f;

    &:hover,
    &:focus {
      color: #dc2626;
    }

    &.is-disabled {
      color: #fca5a5;
    }
  }
}

.ud-pop-msg {
  margin: 0 0 10px;
  font-size: 13px;
  color: #374151;
  line-height: 1.5;
}

.ud-pop-actions {
  text-align: right;
  margin: 0;
}
</style>

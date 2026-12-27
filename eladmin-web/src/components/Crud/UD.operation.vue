<template>
  <div class="ud-operation">
    <slot name="left" />
    <el-button
      v-if="permission.edit"
      v-permission="permission.edit"
      :loading="crud.status.cu === 2"
      :disabled="disabledEdit"
      size="mini"
      type="text"
      icon="el-icon-edit"
      @click.stop="toEdit"
    >修改</el-button>
    <el-button
      v-if="canDelete && !popoverMounted"
      :disabled="disabledDle"
      type="text"
      size="mini"
      icon="el-icon-delete"
      class="ud-btn-delete"
      @click.stop="toDelete"
    >删除</el-button>
    <el-popover
      v-else-if="canDelete"
      ref="popover"
      v-model="pop"
      placement="top"
      trigger="manual"
      popper-class="confirm-popover"
      @show="onPopoverShow"
      @hide="onPopoverHide"
      @after-leave="onPopoverAfterLeave"
    >
      <div class="confirm-popover-body">
        <i class="el-icon-warning confirm-popover-icon" />
        <span class="confirm-popover-msg">{{ msg }}</span>
      </div>
      <div class="confirm-popover-actions">
        <el-button size="mini" @click="doCancel">取消</el-button>
        <el-button
          :loading="(crud.dataStatus[crud.getDataId(data)] || {}).delete === 2"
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

// 全局唯一激活中的删除确认弹层，保证表格多行之间互斥展示
let activePopoverInstance = null

/**
 * 表格行级操作列组件（编辑 + 二次确认删除弹层）
 */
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
      pop: false,
      popoverMounted: false,
      clickBindTimer: null
    }
  },
  computed: {
    canDelete() {
      return this.permission.del && this.checkPer(this.permission.del)
    }
  },
  beforeDestroy() {
    this.clearClickListener()
    if (activePopoverInstance === this) {
      activePopoverInstance = null
    }
  },
  methods: {
    toEdit() {
      if (activePopoverInstance) {
        activePopoverInstance.pop = false
        activePopoverInstance = null
      }
      this.crud.toEdit(this.data)
    },
    doCancel() {
      this.pop = false
      this.crud.cancelDelete(this.data)
    },
    toDelete() {
      if (activePopoverInstance && activePopoverInstance !== this) {
        activePopoverInstance.pop = false
      }
      if (!this.popoverMounted) {
        this.popoverMounted = true
        activePopoverInstance = this
        this.$nextTick(() => {
          if (activePopoverInstance === this) {
            this.pop = true
          }
        })
        return
      }
      this.pop = !this.pop
      activePopoverInstance = this.pop ? this : null
    },
    [CRUD.HOOK.afterDelete](crud, data) {
      if (data === this.data) {
        this.pop = false
      }
    },
    /** 弹层打开后延迟注册全局点击关闭监听，避免当前点击事件立即关闭弹层 */
    onPopoverShow() {
      this.clearClickListener()
      this.clickBindTimer = setTimeout(() => {
        this.clickBindTimer = null
        document.addEventListener('click', this.handleDocumentClick)
      }, 0)
    },
    onPopoverHide() {
      this.clearClickListener()
      if (activePopoverInstance === this) {
        activePopoverInstance = null
      }
    },
    onPopoverAfterLeave() {
      if (!this.pop) {
        this.popoverMounted = false
      }
    },
    clearClickListener() {
      if (this.clickBindTimer) {
        clearTimeout(this.clickBindTimer)
        this.clickBindTimer = null
      }
      document.removeEventListener('click', this.handleDocumentClick)
    },
    handleDocumentClick(event) {
      const popper = this.$refs.popover && this.$refs.popover.popperElm
      if ((popper && popper.contains(event.target)) || (this.$el && this.$el.contains(event.target))) {
        return
      }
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
</style>

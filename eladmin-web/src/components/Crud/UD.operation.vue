<template>
  <div class="ud-operation">
    <slot name="left" />
    <el-button
      v-if="permission.edit"
      v-permission="permission.edit"
      :loading="crud.status.cu === 2"
      :disabled="disabledEdit"
      size="small"
      link
      type="primary"
      icon="Edit"
      @click.stop="toEdit"
    >修改</el-button>
    <el-button
      v-if="canDelete && !popoverMounted"
      :disabled="disabledDle"
      link
      type="danger"
      size="small"
      icon="Delete"
      class="ud-btn-delete"
      @click.stop="toDelete"
    >删除</el-button>
    <el-popover
      v-else-if="canDelete"
      ref="popover"
      :visible="pop"
      :persistent="false"
      placement="top"
      :width="224"
      popper-class="confirm-popover"
      @show="onPopoverShow"
      @hide="onPopoverHide"
    >
      <div class="confirm-popover-body">
        <el-icon class="confirm-popover-icon"><WarningFilled /></el-icon>
        <span class="confirm-popover-msg">{{ msg }}</span>
      </div>
      <div class="confirm-popover-actions">
        <el-button size="small" @click="doCancel">取消</el-button>
        <el-button
          :loading="(crud.dataStatus[crud.getDataId(data)] || {}).delete === 2"
          type="primary"
          size="small"
          @click="crud.doDelete(data)"
        >确定</el-button>
      </div>
      <template #reference>
        <el-button
          :disabled="disabledDle"
          link
          type="danger"
          size="small"
          icon="Delete"
          class="ud-btn-delete"
          @click.stop="toDelete"
        >删除</el-button>
      </template>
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
  beforeUnmount() {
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
      if (this.disabledDle) return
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
    clearClickListener() {
      if (this.clickBindTimer) {
        clearTimeout(this.clickBindTimer)
        this.clickBindTimer = null
      }
      document.removeEventListener('click', this.handleDocumentClick)
    },
    handleDocumentClick(event) {
      const popperRef = this.$refs.popover && this.$refs.popover.popperRef
      const popper = popperRef && popperRef.contentRef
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

  :deep(.el-button.is-link) {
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

    &.is-disabled,
    &.is-disabled:hover,
    &.is-disabled:focus {
      color: #c0c4cc !important;
    }
  }
}
</style>

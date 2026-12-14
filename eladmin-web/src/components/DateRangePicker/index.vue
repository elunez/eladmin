<template>
  <el-date-picker
    v-bind="$attrs"
    :model-value="modelValue"
    :type="type"
    :value-format="valueFormat"
    :default-time="defaultTime"
    :shortcuts="shortcuts"
    :size="size"
    :range-separator="rangeSeparator"
    :start-placeholder="startPlaceholder"
    :end-placeholder="endPlaceholder"
    @update:model-value="$emit('update:modelValue', $event)"
  />
</template>

<script>
import { calendarShortcuts } from '@/utils/shortcuts'

const DEFAULT_RANGE_TIME = [
  new Date(2000, 1, 1, 0, 0, 0),
  new Date(2000, 1, 1, 23, 59, 59)
]

export default {
  name: 'DateRangePicker',
  inheritAttrs: false,
  props: {
    modelValue: {
      type: [Array, String, Date],
      default: null
    },
    type: {
      type: String,
      default: 'daterange'
    },
    valueFormat: {
      type: String,
      default: 'YYYY-MM-DD HH:mm:ss'
    },
    defaultTime: {
      type: Array,
      default: () => DEFAULT_RANGE_TIME
    },
    shortcuts: {
      type: Array,
      default: () => calendarShortcuts
    },
    size: {
      type: String,
      default: 'small'
    },
    rangeSeparator: {
      type: String,
      default: ':'
    },
    startPlaceholder: {
      type: String,
      default: '开始日期'
    },
    endPlaceholder: {
      type: String,
      default: '结束日期'
    }
  },
  emits: ['update:modelValue']
}
</script>

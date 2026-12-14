<template>
  <div class="json-editor">
    <textarea ref="textarea" />
  </div>
</template>

<script>
import { markRaw } from 'vue'
import CodeMirror from 'codemirror'
import 'codemirror/lib/codemirror.css'
import 'codemirror/theme/idea.css'
import 'codemirror/mode/yaml/yaml'

/**
 * YAML 在线编辑与高亮组件（基于 CodeMirror）
 */
export default {
  props: {
    modelValue: {
      type: String,
      default: undefined
    },
    value: {
      type: String,
      default: ''
    },
    height: {
      type: String,
      required: true
    }
  },
  emits: ['update:modelValue', 'changed'],
  data() {
    return {
      editor: null
    }
  },
  computed: {
    codeText() {
      return this.modelValue !== undefined ? this.modelValue : this.value
    }
  },
  watch: {
    codeText(val) {
      if (!this.editor) return
      if (val !== this.editor.getValue()) {
        this.editor.setValue(val || '')
      }
    },
    height() {
      if (this.editor) {
        this.editor.setSize('auto', this.height)
      }
    }
  },
  mounted() {
    this.editor = markRaw(CodeMirror.fromTextArea(this.$refs.textarea, {
      mode: 'text/x-yaml',
      lineNumbers: true,
      lint: true,
      lineWrapping: true,
      tabSize: 2,
      cursorHeight: 0.9,
      theme: 'idea'
    }))
    this.editor.setSize('auto', this.height)
    this.editor.setValue(this.codeText || '')
    this.editor.on('change', this.handleChange)
  },
  beforeUnmount() {
    if (this.editor) {
      this.editor.off('change', this.handleChange)
      this.editor.toTextArea()
      this.editor = null
    }
  },
  methods: {
    handleChange(cm) {
      const val = cm.getValue()
      this.$emit('changed', val)
      this.$emit('update:modelValue', val)
    },
    getValue() {
      return this.editor ? this.editor.getValue() : ''
    }
  }
}
</script>

<style scoped>
  .json-editor {
    height: 100%;
    margin-bottom: 10px;
    border: 1px solid #e5e7eb;
    border-radius: 6px;
    overflow: hidden;
  }
  .json-editor :deep(.CodeMirror) {
    font-size: 13px;
    overflow-y: auto;
    font-weight: normal;
  }
</style>

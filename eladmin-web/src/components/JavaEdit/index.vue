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
import 'codemirror/mode/clike/clike'
import 'codemirror/mode/xml/xml'
import 'codemirror/mode/javascript/javascript'
import 'codemirror/mode/css/css'
import 'codemirror/mode/htmlmixed/htmlmixed'
import 'codemirror/mode/vue/vue'
import 'codemirror/mode/sql/sql'

/**
 * 只读多语言代码高亮预览组件（基于 CodeMirror）
 */
export default {
  props: {
    value: {
      type: String,
      default: ''
    },
    modelValue: {
      type: String,
      default: undefined
    },
    height: {
      type: String,
      required: true
    },
    mode: {
      type: String,
      default: 'text/x-java'
    }
  },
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
    },
    mode(newMode) {
      if (this.editor && newMode) {
        this.editor.setOption('mode', newMode)
      }
    }
  },
  mounted() {
    this.editor = markRaw(CodeMirror.fromTextArea(this.$refs.textarea, {
      mode: this.mode || 'text/x-java',
      lineNumbers: true,
      lint: true,
      lineWrapping: true,
      tabSize: 2,
      cursorHeight: 0.9,
      theme: 'idea',
      readOnly: true
    }))
    this.editor.setSize('auto', this.height)
    this.editor.setValue(this.codeText || '')
  },
  beforeUnmount() {
    if (this.editor) {
      this.editor.toTextArea()
      this.editor = null
    }
  },
  methods: {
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
  }
  .json-editor :deep(.CodeMirror) {
    font-size: 13px;
    line-height: 1.55;
    font-weight: normal;
    font-family: 'JetBrains Mono', Menlo, Monaco, Consolas, 'Courier New', monospace;
  }
</style>

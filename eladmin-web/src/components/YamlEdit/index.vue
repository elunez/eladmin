<template>
  <div class="json-editor">
    <textarea ref="textarea" />
  </div>
</template>

<script>
import CodeMirror from 'codemirror'
import 'codemirror/lib/codemirror.css'
// 替换主题这里需修改名称
import 'codemirror/theme/idea.css'
import 'codemirror/mode/yaml/yaml'

/**
 * YAML 在线编辑与高亮组件（基于 CodeMirror）
 */
export default {
  props: {
    value: {
      type: String,
      required: true
    },
    height: {
      type: String,
      required: true
    }
  },
  data() {
    return {
      editor: null
    }
  },
  watch: {
    value(value) {
      if (!this.editor) {
        return
      }
      const editorValue = this.editor.getValue()
      if (value !== editorValue) {
        this.editor.setValue(this.value)
      }
    },
    height() {
      if (this.editor) {
        this.editor.setSize('auto', this.height)
      }
    }
  },
  mounted() {
    this.editor = CodeMirror.fromTextArea(this.$refs.textarea, {
      mode: 'text/x-yaml',
      lineNumbers: true,
      lint: true,
      lineWrapping: true,
      tabSize: 2,
      cursorHeight: 0.9,
      // 替换主题这里需修改名称
      theme: 'idea'
    })
    this.editor.setSize('auto', this.height)
    this.editor.setValue(this.value)
    this.editor.on('change', this.handleChange)
  },
  beforeDestroy() {
    if (this.editor) {
      this.editor.off('change', this.handleChange)
      this.editor.toTextArea()
      this.editor = null
    }
  },
  methods: {
    handleChange(cm) {
      this.$emit('changed', cm.getValue())
      this.$emit('input', cm.getValue())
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
  }
  .json-editor >>> .CodeMirror {
    font-size: 13px;
    overflow-y: auto;
    font-weight: normal;
  }
</style>

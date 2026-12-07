<template>
  <div ref="editor" style="border: 1px solid #ccc;">
    <Toolbar
      style="border-bottom: 1px solid #ccc"
      :editor="editor"
      :default-config="toolbarConfig"
      :mode="editMode"
    />
    <Editor
      v-model="editValue"
      :style="{'height': editorHeight + 'px', 'overflow-y': 'hidden'}"
      :default-config="editorConfig"
      :mode="editMode"
      @onCreated="onCreated"
    />
  </div>
</template>

<script>
import { upload } from '@/utils/upload'
import { Toolbar, Editor } from '@wangeditor/editor-for-vue'
import { mapGetters } from 'vuex'

/**
 * 富文本编辑器组件（基于 WangEditor v5，支持 v-model 双向同步与本地图片上传）
 */
export default {
  name: 'WangEditor',
  components: { Toolbar, Editor },
  props: {
    /** 富文本 HTML 内容（v-model） */
    value: {
      type: String,
      required: false,
      default: ''
    },
    /** 编辑器编辑区高度（px） */
    editorHeight: {
      type: Number,
      required: false,
      default: 420
    }
  },
  data() {
    const _this = this
    return {
      toolbarConfig: {},
      editorConfig: {
        placeholder: '请输入内容...',
        MENU_CONF: {
          uploadImage: {
            // 选择文件时的类型限制，默认为 ['image/*']
            allowedFileTypes: ['image/*'],
            // 自定义图片上传
            async customUpload(file, insertFn) {
              try {
                const res = await upload(_this.imagesUploadApi, file)
                const data = res.data
                const url = _this.baseApi + '/file/' + data.type + '/' + data.realName
                insertFn(url, '', '')
              } catch (err) {
                const msg = (err && err.response && err.response.data && err.response.data.message) || '图片上传失败'
                _this.$notify({
                  title: msg,
                  type: 'error',
                  duration: 2500
                })
              }
            }
          }
        }
      },
      editMode: 'simple',
      editor: null,
      editValue: this.value || ''
    }
  },
  computed: {
    ...mapGetters([
      'imagesUploadApi',
      'baseApi'
    ])
  },
  watch: {
    value(newVal) {
      if (newVal !== this.editValue) {
        this.editValue = newVal || ''
      }
    },
    editValue(newVal) {
      this.$emit('input', newVal)
    }
  },
  beforeDestroy() {
    if (this.editor) {
      this.editor.destroy()
      this.editor = null
    }
  },
  methods: {
    onCreated(editor) {
      this.editor = Object.seal(editor)
      this.editValue = this.value || ''
    }
  }
}
</script>
<style src="@wangeditor/editor/dist/css/style.css"></style>

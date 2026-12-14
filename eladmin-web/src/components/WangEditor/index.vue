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
      :style="{ height: editorHeight + 'px', 'overflow-y': 'hidden' }"
      :default-config="editorConfig"
      :mode="editMode"
      @on-created="onCreated"
    />
  </div>
</template>

<script>
import { markRaw } from 'vue'
import { Toolbar, Editor } from '@wangeditor-next/editor-for-vue'
import '@wangeditor-next/editor/dist/css/style.css'
import { upload } from '@/utils/upload'
import { useApiStore } from '@/store'

/**
 * 富文本编辑器组件（基于 WangEditor Next Vue 3 封装，支持 v-model 双向同步与本地图片上传）
 */
export default {
  name: 'WangEditor',
  components: { Toolbar, Editor },
  props: {
    modelValue: {
      type: String,
      default: ''
    },
    editorHeight: {
      type: Number,
      default: 420
    }
  },
  emits: ['update:modelValue'],
  data() {
    const _this = this
    return {
      toolbarConfig: {},
      editorConfig: {
        placeholder: '请输入内容...',
        MENU_CONF: {
          uploadImage: {
            allowedFileTypes: ['image/*'],
            async customUpload(file, insertFn) {
              try {
                const res = await upload(_this.imagesUploadApi, file)
                const data = res.data
                const url = _this.baseApi + data.url
                insertFn(url, '', '')
              } catch (err) {
                const msg = (err && err.response && err.response.data && err.response.data.message) || '图片上传失败'
                _this.$notify({
                  title: '',
                  message: msg,
                  type: 'error',
                  duration: 5000
                })
              }
            }
          }
        }
      },
      editMode: 'simple',
      editor: null,
      editValue: this.modelValue || ''
    }
  },
  computed: {
    imagesUploadApi() {
      return useApiStore().imagesUploadApi
    },
    baseApi() {
      return useApiStore().baseApi
    }
  },
  watch: {
    modelValue(newVal) {
      if (newVal !== this.editValue) {
        this.editValue = newVal || ''
      }
    },
    editValue(newVal) {
      this.$emit('update:modelValue', newVal)
    }
  },
  beforeUnmount() {
    if (this.editor) {
      this.editor.destroy()
      this.editor = null
    }
  },
  methods: {
    onCreated(editor) {
      this.editor = markRaw(Object.seal(editor))
      this.editValue = this.modelValue || ''
    }
  }
}
</script>

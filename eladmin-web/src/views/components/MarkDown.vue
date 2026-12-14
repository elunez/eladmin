<template>
  <div class="app-container">
    <p class="warn-content">
      Markdown 基于
      <el-link type="primary" href="https://github.com/imzbf/md-editor-v3" target="_blank">md-editor-v3</el-link>
    </p>
    <MdEditor
      v-model="content"
      :style="{ height }"
      @on-upload-img="onUploadImg"
    />
  </div>
</template>

<script>
import { MdEditor } from 'md-editor-v3'
import 'md-editor-v3/lib/style.css'
import { upload } from '@/utils/upload'
import { useApiStore } from '@/store'

export default {
  name: 'Markdown',
  components: {
    MdEditor
  },
  data() {
    return {
      content: '',
      height: document.documentElement.clientHeight - 200 + 'px'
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
  mounted() {
    window.addEventListener('resize', this.handleResize)
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.handleResize)
  },
  methods: {
    handleResize() {
      this.height = document.documentElement.clientHeight - 200 + 'px'
    },
    async onUploadImg(files, callback) {
      const urls = await Promise.all(
        files.map(file =>
          upload(this.imagesUploadApi, file).then(res => this.baseApi + res.data.url)
        )
      )
      callback(urls)
    }
  }
}
</script>

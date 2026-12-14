<template>
  <div class="app-container">
    <p class="warn-content">
      富文本基于
      <el-link type="primary" href="https://www.wangeditor.com/v5/getting-started.html" target="_blank">wangEditor</el-link>
    </p>
    <el-row :gutter="10">
      <wang-editor v-model="editorContent" style="width: 100%; height: 500px; overflow-y: hidden;" />
    </el-row>
  </div>
</template>

<script>
import WangEditor from '@/components/WangEditor/index.vue'

export default {
  name: 'Editor',
  components: { WangEditor },
  data() {
    return {
      editorContent: '更多帮助请查看官方文档'
    }
  }
}
</script>

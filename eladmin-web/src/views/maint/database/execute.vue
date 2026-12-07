<template>
  <el-dialog append-to-body :close-on-click-modal="false" :visible.sync="dialog" title="执行脚本" width="400px">
    <el-form ref="form" :rules="rules" size="small">
      <el-upload
        :action="databaseUploadApi"
        :data="{ id: databaseInfo.id }"
        :headers="headers"
        :on-success="handleSuccess"
        :on-error="handleError"
        class="upload-demo"
        drag
      >
        <i class="el-icon-upload" />
        <div class="el-upload__text">
          将文件拖到此处，或
          <em>点击上传</em>
        </div>
        <div slot="tip" class="el-upload__tip">上传后，系统会自动执行SQL脚本</div>
      </el-upload>
    </el-form>
    <div slot="footer" class="dialog-footer">
      <el-button type="primary" @click="cancel">关闭</el-button>
    </div>
  </el-dialog>
</template>

<script>
import { mapGetters } from 'vuex'
import { getToken } from '@/utils/auth'
export default {
  props: {
    databaseInfo: {
      type: Object,
      default() {
        return {}
      }
    }
  },
  data() {
    return {
      loading: false,
      dialog: false,
      rules: {}
    }
  },
  computed: {
    ...mapGetters(['databaseUploadApi']),
    headers() {
      return {
        Authorization: getToken()
      }
    }
  },
  methods: {
    cancel() {
      this.dialog = false
    },
    handleSuccess(response) {
      if (response === 'success') {
        this.$notify({
          title: '执行成功',
          type: 'success',
          duration: 2500
        })
        return
      }
      this.notifyFailure(typeof response === 'string' ? response : response && response.message)
    },
    handleError(error) {
      let message
      try {
        const response = JSON.parse(error.message)
        message = response && response.message
      } catch {
        message = error && error.status === 403 ? '没有执行 SQL 脚本的权限' : ''
      }
      this.notifyFailure(message)
    },
    notifyFailure(message) {
      this.$notify({
        title: typeof message === 'string' && message ? message : 'SQL 脚本执行失败，请核对执行结果',
        type: 'error',
        duration: 0
      })
    }
  }
}
</script>

<style scoped>
</style>

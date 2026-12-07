<template>
  <el-dialog append-to-body :close-on-click-modal="false" :visible.sync="dialog" title="应用部署" width="400px">
    <el-form ref="form" size="small">
      <el-upload
        :action="deployUploadApi"
        :data="deployInfo"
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
        <div slot="tip" class="el-upload__tip">多个应用上传文件名称为all.zip,数据库更新脚本扩展名为.sql,上传成功后系统自动部署系统。</div>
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

/**
 * 部署包上传弹窗及部署实时状态 WebSocket 通知组件
 */
export default {
  data() {
    return {
      dialog: false,
      deployInfo: {},
      websock: null
    }
  },
  computed: {
    ...mapGetters(['deployUploadApi']),
    headers() {
      return {
        Authorization: getToken()
      }
    }
  },
  created() {
    this.initWebSocket()
  },
  beforeDestroy() {
    this.closeWebSocket()
  },
  methods: {
    cancel() {
      this.dialog = false
    },
    handleSuccess() {
      this.cancel()
    },
    // 监听上传失败
    handleError(e) {
      let title = '上传失败'
      try {
        const msg = JSON.parse(e.message)
        if (msg && msg.message) {
          title = msg.message
        }
      } catch (err) {
        if (e && e.message) {
          title = e.message
        }
      }
      this.$notify({
        title,
        type: 'error',
        duration: 2500
      })
    },
    buildWebSocketUri() {
      const configured = process.env.VUE_APP_WS_API
      let base
      if (!configured || configured === '/') {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
        base = `${protocol}//${window.location.host}/`
      } else {
        base = configured.endsWith('/') ? configured : `${configured}/`
      }
      const token = getToken() || ''
      return `${base}webSocket/deploy?token=${encodeURIComponent(token)}`
    },
    initWebSocket() {
      this.closeWebSocket()
      this.websock = new WebSocket(this.buildWebSocketUri())
      this.websock.onerror = this.webSocketOnError
      this.websock.onmessage = this.webSocketOnMessage
    },
    closeWebSocket() {
      if (this.websock) {
        this.websock.onerror = null
        this.websock.onmessage = null
        this.websock.close()
        this.websock = null
      }
    },
    webSocketOnError() {
      this.$notify({
        title: 'WebSocket连接发生错误',
        type: 'error',
        duration: 0
      })
    },
    webSocketOnMessage(e) {
      let data
      try {
        data = JSON.parse(e.data)
      } catch (err) {
        return
      }
      // 将服务端换行标记转为纯文本换行，关闭 dangerouslyUseHTMLString 防 XSS
      const textMessage = String(data.msg || '').replace(/<br\s*\/?>/gi, '\n')
      if (data.msgType === 'INFO') {
        this.$notify({
          title: '部署通知',
          message: textMessage,
          type: 'success',
          duration: 5500
        })
      } else if (data.msgType === 'ERROR') {
        this.$notify({
          title: '部署异常',
          message: textMessage,
          type: 'error',
          duration: 0
        })
      }
    }
  }
}
</script>

<style scoped>
</style>

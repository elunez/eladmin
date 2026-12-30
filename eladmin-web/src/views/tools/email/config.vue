<template>
  <el-form ref="form" :model="form" :rules="rules" style="margin-top: 6px;" size="small" label-width="110px">
    <el-form-item label="发件人邮箱" prop="fromUser">
      <el-input v-model="form.fromUser" placeholder="例如：example@qq.com" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">用于发送邮件的发件人邮箱地址</span>
    </el-form-item>
    <el-form-item label="发件人名称" prop="user">
      <el-input v-model="form.user" placeholder="请输入发件人显示名称" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">收件人看到的发件人显示名称</span>
    </el-form-item>
    <el-form-item label="SMTP 账号" prop="authUser">
      <el-input v-model="form.authUser" placeholder="留空默认使用完整发件人邮箱登录" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">AWS SES 等需要独立登录名时填写</span>
    </el-form-item>
    <el-form-item label="SMTP 密码" prop="pass" :required="passRequired">
      <el-input
        v-model="form.pass"
        type="password"
        autocomplete="new-password"
        :placeholder="passPlaceholder"
        style="width: 420px; max-width: 100%;"
      />
      <span :style="{ color: smtpTargetChanged ? '#e6a23c' : '#9ca3af', marginLeft: '10px' }">{{ passTip }}</span>
    </el-form-item>
    <el-form-item label="SMTP 地址" prop="host">
      <el-input v-model="form.host" placeholder="例如：smtp.qq.com" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">邮件服务器 SMTP 主机地址</span>
    </el-form-item>
    <el-form-item label="加密方式" prop="securityType">
      <el-radio-group v-model="form.securityType" @change="handleSecurityChange">
        <el-radio-button label="SSL">SSL（常用 465）</el-radio-button>
        <el-radio-button label="STARTTLS">STARTTLS（常用 587）</el-radio-button>
        <el-radio-button label="NONE">不加密（常用 25）</el-radio-button>
      </el-radio-group>
    </el-form-item>
    <el-form-item label="SMTP 端口" prop="port">
      <el-input v-model="form.port" placeholder="例如：465" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">须为 1~65535 整数（与上方加密方式匹配）</span>
    </el-form-item>
    <el-form-item label="">
      <el-button :loading="loading" size="small" type="primary" @click="doSubmit">保存配置</el-button>
    </el-form-item>
  </el-form>
</template>

<script>
import { get, update } from '@/api/tools/email'

const DEFAULT_PORTS = {
  SSL: '465',
  STARTTLS: '587',
  NONE: '25'
}

export default {
  name: 'Config',
  data() {
    const validatePass = (rule, value, callback) => {
      const trimmed = value === undefined || value === null ? '' : String(value).trim()
      if (!trimmed && !this.passConfigured) {
        callback(new Error('请输入 SMTP 密码或授权码'))
      } else if (!trimmed && this.smtpTargetChanged) {
        callback(new Error('修改 SMTP 地址、端口、加密方式或登录账号时，请重新输入 SMTP 密码'))
      } else {
        callback()
      }
    }
    const validatePort = (rule, value, callback) => {
      const text = value === undefined || value === null ? '' : String(value).trim()
      if (!/^[1-9]\d*$/.test(text)) {
        callback(new Error('SMTP 端口须为 1~65535 之间的整数'))
        return
      }
      const num = Number(text)
      if (num < 1 || num > 65535) {
        callback(new Error('SMTP 端口须为 1~65535 之间的整数'))
        return
      }
      callback()
    }
    return {
      loading: false,
      passConfigured: false,
      initialTarget: null,
      form: {
        fromUser: '',
        user: '',
        authUser: '',
        pass: '',
        host: '',
        securityType: 'SSL',
        port: '465'
      },
      rules: {
        fromUser: [
          { required: true, message: '请输入发件人邮箱', trigger: 'blur' },
          { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
        ],
        user: [
          { required: true, message: '请输入发件人名称', trigger: 'blur' }
        ],
        pass: [
          { validator: validatePass, trigger: 'blur' }
        ],
        host: [
          { required: true, message: 'SMTP地址不能为空', trigger: 'blur' }
        ],
        port: [
          { required: true, message: 'SMTP端口不能为空', trigger: 'blur' },
          { validator: validatePort, trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    smtpTargetChanged() {
      if (!this.passConfigured || !this.initialTarget) {
        return false
      }
      const current = this.buildTargetSnapshot(this.form)
      return (
        current.host !== this.initialTarget.host ||
        current.port !== this.initialTarget.port ||
        current.securityType !== this.initialTarget.securityType ||
        current.loginUser !== this.initialTarget.loginUser
      )
    },
    passRequired() {
      return !this.passConfigured || this.smtpTargetChanged
    },
    passPlaceholder() {
      if (!this.passConfigured) {
        return '请输入 SMTP 密码或授权码'
      }
      return this.smtpTargetChanged
        ? '连接目标已变更，请重新输入 SMTP 密码或授权码'
        : '已配置，留空则沿用已保存密码'
    },
    passTip() {
      if (!this.passConfigured) {
        return '首次配置请填写 SMTP 密码或授权码'
      }
      return this.smtpTargetChanged
        ? '修改 SMTP 地址、端口、加密方式或登录账号时，须重新输入 SMTP 密码'
        : '已配置凭据，仅修改发件人名称时可留空保持不变'
    }
  },
  watch: {
    smtpTargetChanged(changed) {
      if (!changed && this.$refs['form']) {
        this.$refs['form'].clearValidate('pass')
      }
    }
  },
  created() {
    this.init()
  },
  methods: {
    buildTargetSnapshot(source) {
      const host = String(source.host || '').trim().toLowerCase()
      const rawPort = String(source.port || '').trim()
      const port = /^\d+$/.test(rawPort) ? String(Number(rawPort)) : rawPort
      const securityType = String(source.securityType || 'SSL').trim().toUpperCase()
      const authUser = String(source.authUser || '').trim()
      const fromUser = String(source.fromUser || '').trim()
      return {
        host,
        port,
        securityType,
        loginUser: authUser || fromUser
      }
    },
    init() {
      get().then(res => {
        const data = res || {}
        this.passConfigured = Boolean(data.passConfigured)
        this.form = Object.assign(
          {
            fromUser: '',
            user: '',
            authUser: '',
            pass: '',
            host: '',
            securityType: 'SSL',
            port: '465'
          },
          data,
          {
            pass: '',
            securityType: data.securityType || 'SSL',
            port: data.port || '465'
          }
        )
        this.initialTarget = this.passConfigured ? this.buildTargetSnapshot(this.form) : null
      })
    },
    handleSecurityChange(mode) {
      const currentPort = String(this.form.port || '').trim()
      if (!currentPort || Object.values(DEFAULT_PORTS).includes(currentPort)) {
        this.form.port = DEFAULT_PORTS[mode] || '465'
      }
    },
    doSubmit() {
      this.$refs['form'].validate((valid) => {
        if (valid) {
          this.loading = true
          update(this.form).then(() => {
            this.$notify({
              title: '修改成功',
              type: 'success',
              duration: 2500
            })
            this.loading = false
            this.init()
          }).catch(() => {
            this.loading = false
          })
        } else {
          return false
        }
      })
    }
  }
}
</script>

<style scoped>
</style>

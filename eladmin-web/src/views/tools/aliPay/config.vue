<template>
  <el-form ref="form" :model="form" :rules="rules" style="margin-top: 6px;" size="small" label-width="110px">
    <el-form-item label="应用 APPID" prop="appId">
      <el-input v-model="form.appId" placeholder="请输入支付宝开放平台应用 APPID" style="width: 460px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">开放平台创建的应用 APPID</span>
    </el-form-item>
    <el-form-item label="网关地址" prop="gatewayUrl">
      <el-input
        v-model="form.gatewayUrl"
        placeholder="https://openapi-sandbox.dl.alipaydev.com/gateway.do"
        style="width: 460px; max-width: 100%;"
      />
      <span style="color: #9ca3af; margin-left: 10px;">默认沙箱网关，正式上线请改为正式网关（详见使用说明）</span>
    </el-form-item>
    <el-form-item label="应用私钥" prop="privateKey" :required="!privateKeyConfigured">
      <el-input
        v-model="form.privateKey"
        type="password"
        autocomplete="new-password"
        :placeholder="privateKeyConfigured ? '已加密配置，留空则保持原私钥不变' : '请输入 PKCS8 格式 RSA2 应用私钥'"
        style="width: 460px; max-width: 100%;"
      />
      <span style="color: #9ca3af; margin-left: 10px;">{{ privateKeyConfigured ? '已加密存储，留空则沿用原私钥' : '后台自动去除 PEM 头尾与换行并加密入库' }}</span>
    </el-form-item>
    <el-form-item label="支付宝公钥" prop="publicKey">
      <el-input
        v-model="form.publicKey"
        type="textarea"
        :rows="3"
        placeholder="请粘贴支付宝开放平台返回的“支付宝公钥”（非应用公钥）"
        style="width: 460px; max-width: 100%;"
      />
    </el-form-item>
    <el-form-item label="同步回调" prop="returnUrl">
      <el-input v-model="form.returnUrl" placeholder="例如：https://example.com/api/aliPay/return" style="width: 460px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">买家支付完成后页面跳转地址</span>
    </el-form-item>
    <el-form-item label="异步通知" prop="notifyUrl">
      <el-input v-model="form.notifyUrl" placeholder="例如：https://example.com/api/aliPay/notify" style="width: 460px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">支付宝服务器异步通知接口（须公网可达）</span>
    </el-form-item>
    <el-form-item label="服务商 PID" prop="sysServiceProviderId">
      <el-input v-model="form.sysServiceProviderId" placeholder="普通商户留空即可" style="width: 460px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">仅 ISV 服务商返佣接入时填写</span>
    </el-form-item>
    <el-form-item label="">
      <el-button :loading="loading" size="small" type="primary" @click="doSubmit">保存配置</el-button>
    </el-form-item>
  </el-form>
</template>

<script>
import { get, update } from '@/api/tools/alipay'

const SANDBOX_GATEWAY = 'https://openapi-sandbox.dl.alipaydev.com/gateway.do'

export default {
  name: 'Config',
  data() {
    const validatePrivateKey = (rule, value, callback) => {
      if (!value && !this.privateKeyConfigured) {
        callback(new Error('请输入应用私钥'))
      } else {
        callback()
      }
    }
    const validateGatewayUrl = (rule, value, callback) => {
      const text = value === undefined || value === null ? '' : String(value).trim()
      if (!/^https:\/\/\S+/i.test(text)) {
        callback(new Error('网关地址须以 https:// 开头'))
        return
      }
      callback()
    }
    const validateHttpUrl = (label) => (rule, value, callback) => {
      const text = value === undefined || value === null ? '' : String(value).trim()
      if (!/^https?:\/\/\S+/i.test(text)) {
        callback(new Error(label + '须以 http:// 或 https:// 开头'))
        return
      }
      callback()
    }
    return {
      loading: false,
      privateKeyConfigured: false,
      form: {
        appId: '',
        gatewayUrl: SANDBOX_GATEWAY,
        privateKey: '',
        publicKey: '',
        returnUrl: '',
        notifyUrl: '',
        sysServiceProviderId: '',
        signType: 'RSA2',
        charset: 'UTF-8',
        format: 'JSON'
      },
      rules: {
        appId: [
          { required: true, message: '请输入应用 APPID', trigger: 'blur' }
        ],
        gatewayUrl: [
          { required: true, message: '网关地址不能为空', trigger: 'blur' },
          { validator: validateGatewayUrl, trigger: 'blur' }
        ],
        privateKey: [
          { validator: validatePrivateKey, trigger: 'blur' }
        ],
        publicKey: [
          { required: true, message: '支付宝公钥不能为空', trigger: 'blur' }
        ],
        returnUrl: [
          { required: true, message: '同步回调地址不能为空', trigger: 'blur' },
          { validator: validateHttpUrl('同步回调地址'), trigger: 'blur' }
        ],
        notifyUrl: [
          { required: true, message: '异步通知地址不能为空', trigger: 'blur' },
          { validator: validateHttpUrl('异步通知地址'), trigger: 'blur' }
        ]
      }
    }
  },
  created() {
    this.init()
  },
  methods: {
    init() {
      get().then(res => {
        const data = res || {}
        const gateway = data.gatewayUrl || SANDBOX_GATEWAY
        this.privateKeyConfigured = Boolean(data.privateKeyConfigured)
        this.form = Object.assign(
          {
            appId: '',
            gatewayUrl: SANDBOX_GATEWAY,
            privateKey: '',
            publicKey: '',
            returnUrl: '',
            notifyUrl: '',
            sysServiceProviderId: '',
            signType: 'RSA2',
            charset: 'UTF-8',
            format: 'JSON'
          },
          data,
          { privateKey: '', gatewayUrl: gateway }
        )
      })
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

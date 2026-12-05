<template>
  <el-form ref="form" :model="form" :rules="rules" style="margin-top: 6px;" size="small" label-width="100px">
    <el-form-item label="发件人邮箱" prop="fromUser">
      <el-input v-model="form.fromUser" placeholder="例如：example@qq.com" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">用于发送邮件的发件人邮箱地址</span>
    </el-form-item>
    <el-form-item label="发件用户名" prop="user">
      <el-input v-model="form.user" placeholder="请输入发件人显示名称" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">收件人看到的发件人名称</span>
    </el-form-item>
    <el-form-item label="SMTP 密码" prop="pass">
      <el-input v-model="form.pass" type="password" autocomplete="new-password" placeholder="请输入 SMTP 密码或授权码" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">首次配置或修改时填写，留空则沿用已保存密码</span>
    </el-form-item>
    <el-form-item label="SMTP 地址" prop="host">
      <el-input v-model="form.host" placeholder="例如：smtp.qq.com" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">邮件服务器 SMTP 主机地址</span>
    </el-form-item>
    <el-form-item label="SMTP 端口" prop="port">
      <el-input v-model="form.port" placeholder="例如：465" style="width: 420px; max-width: 100%;" />
      <span style="color: #9ca3af; margin-left: 10px;">SMTP 服务端口（SSL 通常为 465）</span>
    </el-form-item>
    <el-form-item label="">
      <el-button :loading="loading" size="small" type="primary" @click="doSubmit">保存配置</el-button>
    </el-form-item>
  </el-form>
</template>

<script>
import { get, update } from '@/api/tools/email'
export default {
  name: 'Config',
  data() {
    return {
      loading: false, form: { fromUser: '', user: '', pass: '', host: '', port: '' },
      rules: {
        fromUser: [
          { required: true, message: '请输入发件人邮箱', trigger: 'blur' },
          { type: 'email', message: '请输入正确的邮箱地址', trigger: 'blur' }
        ],
        user: [
          { required: true, message: '请输入发件用户名', trigger: 'blur' }
        ],
        host: [
          { required: true, message: 'SMTP地址不能为空', trigger: 'blur' }
        ],
        port: [
          { required: true, message: 'SMTP端口不能为空', trigger: 'blur' }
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
        this.form = { ...this.form, ...res, pass: '' }
      })
    },
    doSubmit() {
      this.$refs['form'].validate((valid) => {
        if (valid) {
          this.loading = true
          update(this.form).then(() => {
            this.form.pass = ''
            this.$notify({
              title: '修改成功',
              type: 'success',
              duration: 2500
            })
            this.loading = false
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

<template>
  <div style="display: inline-block;">
    <el-dialog v-model="dialog" :close-on-click-modal="false" :before-close="cancel" :title="title" append-to-body width="460px">
      <el-form ref="form" :model="form" :rules="rules" size="small" label-width="84px">
        <el-form-item label="新邮箱" prop="email">
          <div class="email-code-row">
            <el-input v-model="form.email" autocomplete="email" placeholder="请输入新邮箱地址" />
            <el-button :loading="codeLoading" :disabled="isDisabled" size="small" class="code-btn" @click="sendCode">{{ buttonName }}</el-button>
          </div>
        </el-form-item>
        <el-form-item label="验证码" prop="code">
          <el-input v-model="form.code" placeholder="请输入邮箱验证码" style="width: 100%;" />
        </el-form-item>
        <el-form-item label="当前密码" prop="pass">
          <el-input v-model="form.pass" type="password" show-password autocomplete="current-password" placeholder="请输入当前登录密码" style="width: 100%;" />
        </el-form-item>
      </el-form>
      <template #footer>
        <div class="dialog-footer">
          <el-button link @click="cancel">取消</el-button>
          <el-button :loading="loading" type="primary" @click="doSubmit">确认</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { useUserStore } from '@/store'
import { validEmail } from '@/utils/validate'
import { updateEmail } from '@/api/system/user'
import { resetEmail } from '@/api/system/code'
export default {
  props: {
    email: {
      type: String,
      default: ''
    }
  },
  data() {
    const validMail = (rule, value, callback) => {
      if (value === '' || value === null) {
        callback(new Error('新邮箱不能为空'))
      } else if (value === this.email) {
        callback(new Error('新邮箱不能与旧邮箱相同'))
      } else if (validEmail(value)) {
        callback()
      } else {
        callback(new Error('邮箱格式错误'))
      }
    }
    return {
      loading: false,
      dialog: false,
      title: '修改邮箱',
      form: { pass: '', email: '', code: '' },
      codeLoading: false,
      buttonName: '获取验证码',
      isDisabled: false,
      time: 60,
      timer: null,
      rules: {
        pass: [
          { required: true, message: '当前密码不能为空', trigger: 'blur' }
        ],
        email: [
          { required: true, validator: validMail, trigger: 'blur' }
        ],
        code: [
          { required: true, message: '验证码不能为空', trigger: 'blur' }
        ]
      }
    }
  },
  beforeUnmount() {
    this.clearTimer()
  },
  methods: {
    cancel() {
      this.resetForm()
    },
    clearTimer() {
      if (this.timer) {
        window.clearInterval(this.timer)
        this.timer = null
      }
    },
    sendCode() {
      if (!this.$refs['form'] || this.codeLoading || this.isDisabled) {
        return
      }
      this.$refs['form'].validateField('email', valid => {
        if (!valid) {
          return
        }
        this.codeLoading = true
        this.buttonName = '验证码发送中'
        resetEmail(this.form.email).then(() => {
          this.$message({
            showClose: true,
            message: '发送成功，验证码有效期5分钟',
            type: 'success'
          })
          this.codeLoading = false
          this.isDisabled = true
          this.clearTimer()
          this.buttonName = this.time-- + '秒后重新发送'
          this.timer = window.setInterval(() => {
            this.buttonName = this.time + '秒后重新发送'
            --this.time
            if (this.time < 0) {
              this.buttonName = '重新发送'
              this.time = 60
              this.isDisabled = false
              this.clearTimer()
            }
          }, 1000)
        }).catch(() => {
          this.codeLoading = false
          this.buttonName = '获取验证码'
        })
      })
    },
    doSubmit() {
      this.$refs['form'].validate((valid) => {
        if (valid) {
          this.loading = true
          updateEmail(this.form).then(() => {
            this.loading = false
            this.resetForm()
            this.$notify({
              title: '邮箱修改成功',
              type: 'success',
              duration: 1500
            })
            useUserStore().GetInfo().then(() => {})
          }).catch(() => {
            this.loading = false
          })
        } else {
          return false
        }
      })
    },
    resetForm() {
      this.loading = false
      this.codeLoading = false
      this.dialog = false
      if (this.$refs['form']) {
        this.$refs['form'].resetFields()
      }
      this.clearTimer()
      this.time = 60
      this.buttonName = '获取验证码'
      this.isDisabled = false
      this.form = { pass: '', email: '', code: '' }
    }
  }
}
</script>

<style scoped>
.email-code-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
}

.code-btn {
  flex-shrink: 0;
}
</style>

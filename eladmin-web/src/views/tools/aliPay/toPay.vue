<template>
  <div>
    <el-form ref="form" :model="form" :rules="rules" style="margin-top: 6px;" size="small" label-width="100px">
      <el-form-item label="商品名称" prop="subject">
        <el-input v-model="form.subject" placeholder="例如：测试订单" style="width: 420px; max-width: 100%;" />
      </el-form-item>
      <el-form-item label="商品价格" prop="totalAmount">
        <el-input v-model="form.totalAmount" placeholder="例如：0.01" style="width: 420px; max-width: 100%;" />
        <span style="color: #9ca3af; margin-left: 10px;">测试允许区间 (0, 5000]，最多两位小数</span>
      </el-form-item>
      <el-form-item label="商品描述" prop="body">
        <el-input v-model="form.body" placeholder="请输入商品描述" style="width: 420px; max-width: 100%;" :rows="6" type="textarea" />
      </el-form-item>
      <el-form-item label="">
        <el-button :loading="loading" size="small" type="primary" @click="doSubmit">去支付</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script>
import { toAliPay } from '@/api/tools/alipay'

export default {
  name: 'ToPay',
  data() {
    const validateAmount = (rule, value, callback) => {
      const text = value === undefined || value === null ? '' : String(value).trim()
      if (!/^\d+(\.\d{1,2})?$/.test(text)) {
        callback(new Error('请输入合法金额，最多保留两位小数'))
        return
      }
      const num = Number(text)
      if (!Number.isFinite(num) || num <= 0 || num > 5000) {
        callback(new Error('测试金额需大于 0 且不超过 5000'))
        return
      }
      callback()
    }
    return {
      newWin: null,
      loading: false,
      form: { subject: '', totalAmount: '', body: '' },
      rules: {
        subject: [
          { required: true, message: '商品名称不能为空', trigger: 'blur' }
        ],
        totalAmount: [
          { required: true, message: '商品价格不能为空', trigger: 'blur' },
          { validator: validateAmount, trigger: 'blur' }
        ],
        body: [
          { required: true, message: '商品描述不能为空', trigger: 'blur' }
        ]
      }
    }
  },
  methods: {
    closePendingWindow() {
      if (this.newWin && !this.newWin.closed) {
        this.newWin.close()
      }
      this.newWin = null
    },
    doSubmit() {
      this.$refs['form'].validate((valid) => {
        if (valid) {
          this.loading = true
          // 在用户点击事件同步栈中预开窗口，避免异步返回后被浏览器拦截
          this.newWin = window.open()
          const isMobile = /(Android|iPhone|iPad|iPod|iOS)/i.test(navigator.userAgent)
          const url = isMobile ? 'aliPay/toPayAsWeb' : 'aliPay/toPayAsPC'
          toAliPay(url, {
            subject: this.form.subject.trim(),
            totalAmount: String(this.form.totalAmount).trim(),
            body: this.form.body.trim()
          }).then(res => {
            this.loading = false
            if (res && this.newWin && !this.newWin.closed) {
              this.newWin.location.href = res
              this.newWin = null
            } else if (res) {
              this.newWin = null
              this.$message.warning('新窗口被浏览器拦截，正在当前页面跳转支付')
              window.location.href = res
            } else {
              this.closePendingWindow()
            }
          }).catch(() => {
            this.loading = false
            this.closePendingWindow()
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

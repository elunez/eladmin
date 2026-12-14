<template>
  <el-tabs v-model="activeName" style="padding: 8px 20px 16px;">
    <el-tab-pane label="参数配置" name="first">
      <Config />
    </el-tab-pane>
    <el-tab-pane label="支付测试" name="second">
      <ToPay />
    </el-tab-pane>
    <el-tab-pane label="使用说明" name="third">
      <div class="alipay-guide">
        <el-alert
          type="info"
          title="启用前请先配置私钥加密密钥"
          :closable="false"
          show-icon
          class="guide-alert"
        >
          <template #default>
            <span class="guide-alert-text">
              后端进程须配置 16 字节 Base64 密钥
              <code class="guide-code">ALIPAY_CREDENTIAL_KEY</code>
              （未单独设置时默认复用 <code class="guide-code">SMTP_CREDENTIAL_KEY</code>）。保存后应用私钥经 AES-GCM 加密存储，修改其他字段时留空私钥即可沿用原凭据。
            </span>
          </template>
        </el-alert>

        <div class="guide-section">
          <div class="guide-title">网关地址与环境说明</div>
          <el-table :data="gatewayRows" size="small" border class="guide-table">
            <el-table-column label="环境" width="150">
              <template #default="{ row }">
                <el-tag :type="row.tagType" size="small">{{ row.label }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="网关地址" min-width="310">
              <template #default="{ row }">
                <code class="guide-code">{{ row.gateway }}</code>
              </template>
            </el-table-column>
            <el-table-column prop="remark" label="说明" min-width="250" />
          </el-table>
        </div>

        <div class="guide-section">
          <div class="guide-title">接入与联调要点</div>
          <div class="guide-card">
            <ul class="guide-list">
              <li>
                <span class="guide-label">沙箱申请入口：</span>
                <span>
                  请前往
                  <a class="guide-link" href="https://open.alipay.com/develop/sandbox/app" target="_blank" rel="noopener noreferrer">支付宝开放平台沙箱控制台</a>
                  获取沙箱 <code class="guide-code">APPID</code>、密钥以及沙箱买家账号与沙箱版支付宝 App。
                </span>
              </li>
              <li>
                <span class="guide-label">密钥区分：</span>
                <span>
                  「支付宝公钥」须粘贴平台签发的<strong>支付宝公钥</strong>（非自己生成的“应用公钥”）；「应用私钥」须为对应的 PKCS8 格式 RSA2 私钥，系统会自动清洗 PEM 头尾与换行。
                </span>
              </li>
              <li>
                <span class="guide-label">服务商 PID：</span>
                <span>
                  <code class="guide-code">sysServiceProviderId</code> 为选填参数，仅 ISV 服务商代开发返佣场景需要填写；普通自研商户留空即可。
                </span>
              </li>
              <li>
                <span class="guide-label">接口与回调：</span>
                <span>
                  电脑端与移动端分别调用
                  <code class="guide-code">POST /api/aliPay/toPayAsPC</code>
                  与
                  <code class="guide-code">POST /api/aliPay/toPayAsWeb</code>
                  ；异步通知接口
                  <code class="guide-code">POST /api/aliPay/notify</code>
                  须公网可达，业务落地时应在验签与 <code class="guide-code">app_id</code> 校验后按订单号幂等核对金额与支付状态。
                </span>
              </li>
            </ul>
          </div>
        </div>
      </div>
    </el-tab-pane>
  </el-tabs>
</template>

<script>
import Config from './config'
import ToPay from './toPay'

export default {
  name: 'AliPay',
  components: { Config, ToPay },
  data() {
    return {
      activeName: 'second',
      gatewayRows: [
        {
          label: '沙箱环境（联调）',
          tagType: 'success',
          gateway: 'https://openapi-sandbox.dl.alipaydev.com/gateway.do',
          remark: '联调测试请使用开放平台沙箱控制台分配的凭据'
        },
        {
          label: '正式环境',
          tagType: 'primary',
          gateway: 'https://openapi.alipay.com/gateway.do',
          remark: '仅用于已完成签约上线的正式生产应用'
        }
      ]
    }
  }
}
</script>

<style scoped>
.alipay-guide {
  max-width: 960px;
  padding: 8px 4px 16px;
}

.guide-alert {
  margin-bottom: 18px;
}

.guide-alert-text {
  font-size: 13px;
  line-height: 1.65;
  color: #334155;
}

.guide-section {
  margin-bottom: 18px;
}

.guide-section:last-child {
  margin-bottom: 0;
}

.guide-title {
  position: relative;
  padding-left: 10px;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
  line-height: 20px;
}

.guide-title::before {
  content: '';
  position: absolute;
  left: 0;
  top: 3px;
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background-color: #1677ff;
}

.guide-table {
  width: 100%;
}

.guide-card {
  background-color: #f8fafc;
  border: 1px solid #e5e7eb;
  border-radius: 6px;
  padding: 14px 18px;
}

.guide-list {
  margin: 0;
  padding-left: 18px;
  color: #475569;
  font-size: 13px;
  line-height: 1.8;
}

.guide-list li + li {
  margin-top: 6px;
}

.guide-label {
  font-weight: 600;
  color: #1f2937;
}

.guide-link {
  color: #1677ff;
  text-decoration: underline;
}

.guide-code {
  display: inline-block;
  padding: 1px 6px;
  margin: 0 2px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
  line-height: 1.4;
  color: #0f172a;
  background-color: #f1f5f9;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
}
</style>

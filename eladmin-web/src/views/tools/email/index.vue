<template>
  <el-tabs v-model="activeName" style="padding: 8px 20px 16px;">
    <el-tab-pane label="邮箱配置" name="first">
      <Config />
    </el-tab-pane>
    <el-tab-pane label="发送邮件" name="second">
      <Send />
    </el-tab-pane>
    <el-tab-pane label="使用说明" name="third">
      <div class="email-guide">
        <el-alert
          type="info"
          title="启用前请先配置加密密钥"
          :closable="false"
          show-icon
          class="guide-alert"
        >
          <template #default>
            <span class="guide-alert-text">
              后端进程环境变量须注入 16 字节 Base64 密钥
              <code class="guide-code">SMTP_CREDENTIAL_KEY</code>
              。保存后 SMTP 密码 / 授权码将通过 AES-GCM 加密入库，后续修改其他配置时留空密码即可沿用原凭据。
            </span>
          </template>
        </el-alert>

        <div class="guide-section">
          <div class="guide-title">常见加密方式与端口速查</div>
          <el-table :data="protocolRows" size="small" border class="guide-table">
            <el-table-column label="加密方式" width="130">
              <template #default="{ row }">
                <el-tag :type="row.tagType" size="small">{{ row.label }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="常用端口" width="100" align="center">
              <template #default="{ row }">
                <code class="guide-code">{{ row.port }}</code>
              </template>
            </el-table-column>
            <el-table-column prop="providers" label="常见服务商" min-width="240" />
            <el-table-column prop="remark" label="说明" min-width="230" />
          </el-table>
        </div>

        <div class="guide-section">
          <div class="guide-title">配置与发信要点</div>
          <div class="guide-card">
            <ul class="guide-list">
              <li>
                <span class="guide-label">发件人头部：</span>
                <span>
                  「发件人名称」与「发件人邮箱」将自动组合为
                  <code class="guide-code">名称&lt;邮箱&gt;</code>
                  作为邮件 <code class="guide-code">From</code> 头部。
                </span>
              </li>
              <li>
                <span class="guide-label">SMTP 账号：</span>
                <span>
                  默认留空即可，系统会自动使用<strong>完整发件人邮箱</strong>认证；仅在使用 AWS SES、SendGrid 等独立账号服务时单独填写。
                </span>
              </li>
              <li>
                <span class="guide-label">第三方授权码：</span>
                <span>
                  QQ、163 等邮箱需先在邮箱设置中开启 SMTP 服务，并在「SMTP 密码」中填写生成的<strong>授权码</strong>，而非邮箱网页登录密码。
                </span>
              </li>
              <li>
                <span class="guide-label">多收件人格式：</span>
                <span>
                  发信时多个收件地址支持使用英文/中文逗号或分号分隔，系统会自动去重校验（单次最多 50 个收件人）。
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
import Send from './send'

export default {
  name: 'Email',
  components: { Config, Send },
  data() {
    return {
      activeName: 'second',
      protocolRows: [
        {
          label: 'SSL（推荐）',
          tagType: 'success',
          port: '465',
          providers: 'QQ 邮箱、163 邮箱、阿里云企业邮、腾讯云企业邮',
          remark: '隐式 SSL/TLS 连接，国内主流邮箱首选'
        },
        {
          label: 'STARTTLS',
          tagType: 'primary',
          port: '587',
          providers: 'Gmail、Outlook / Microsoft 365、SendGrid、AWS SES',
          remark: '明文握手后强制升级 TLS 1.2 / 1.3'
        },
        {
          label: '不加密',
          tagType: 'info',
          port: '25',
          providers: '内网自建 SMTP 中继',
          remark: '仅限可信内网环境，公网不建议使用'
        }
      ]
    }
  }
}
</script>

<style scoped>
.email-guide {
  max-width: 920px;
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

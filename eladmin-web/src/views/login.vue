<template>
  <div class="login-page">
    <!-- 左侧品牌与微缩控制台展示区 -->
    <div class="login-brand">
      <div class="brand-grid" />
      <div class="brand-content">
        <div class="brand-hero">
          <div class="brand-logo">
            <img :src="logo" :alt="siteTitle" class="brand-logo-img">
            <span class="brand-logo-text">{{ siteTitle }}</span>
          </div>
          <h1 class="brand-heading">企业级后台管理系统</h1>
          <p class="brand-desc">开箱即用的权限治理、组织架构与研发运维平台，让团队专注核心业务交付。</p>

          <!-- 微缩 ELADMIN 控制台矢量示意图 -->
          <div class="console-preview" aria-hidden="true">
            <svg viewBox="0 0 380 226" fill="none" xmlns="http://www.w3.org/2000/svg" class="console-svg">
              <defs>
                <linearGradient id="consoleFrameBorder" x1="0" y1="0" x2="380" y2="226" gradientUnits="userSpaceOnUse">
                  <stop offset="0%" stop-color="#ffffff" stop-opacity="0.22" />
                  <stop offset="100%" stop-color="#ffffff" stop-opacity="0.05" />
                </linearGradient>
                <linearGradient id="consoleAreaFill" x1="0" y1="108" x2="0" y2="196" gradientUnits="userSpaceOnUse">
                  <stop offset="0%" stop-color="#3b82f6" stop-opacity="0.34" />
                  <stop offset="100%" stop-color="#3b82f6" stop-opacity="0" />
                </linearGradient>
              </defs>

              <!-- 外框 -->
              <rect x="0.75" y="0.75" width="378.5" height="224.5" rx="11.25" fill="#0d1320" stroke="url(#consoleFrameBorder)" stroke-width="1.5" />

              <!-- 顶部栏 -->
              <path d="M1 12C1 5.92487 5.92487 1 12 1H368C374.075 1 379 5.92487 379 12V28H1V12Z" fill="#131b2c" />
              <line x1="1" y1="28" x2="379" y2="28" stroke="#ffffff" stroke-opacity="0.07" />
              <circle cx="16" cy="14.5" r="3.2" fill="#f87171" fill-opacity="0.75" />
              <circle cx="27" cy="14.5" r="3.2" fill="#fbbf24" fill-opacity="0.75" />
              <circle cx="38" cy="14.5" r="3.2" fill="#34d399" fill-opacity="0.75" />
              <rect x="92" y="10.5" width="128" height="8" rx="4" fill="#ffffff" fill-opacity="0.06" />
              <circle cx="358" cy="14.5" r="5" fill="#38bdf8" fill-opacity="0.35" />
              <circle cx="342" cy="14.5" r="3.2" fill="#ffffff" fill-opacity="0.18" />

              <!-- 迷你深色侧栏 -->
              <path d="M1 28H78V225H12C5.92487 225 1 220.075 1 214V28Z" fill="#111827" />
              <line x1="78" y1="28" x2="78" y2="225" stroke="#ffffff" stroke-opacity="0.06" />
              <rect x="10" y="40" width="58" height="18" rx="5" class="svg-accent-bg" />
              <circle cx="20" cy="49" r="3" class="svg-accent-fill" />
              <rect x="28" y="46.5" width="30" height="5" rx="2.5" fill="#ffffff" fill-opacity="0.88" />
              <circle cx="20" cy="72" r="2.5" fill="#64748b" />
              <rect x="28" y="69.5" width="34" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.4" />
              <circle cx="20" cy="92" r="2.5" fill="#64748b" />
              <rect x="28" y="89.5" width="28" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.34" />
              <circle cx="20" cy="112" r="2.5" fill="#64748b" />
              <rect x="28" y="109.5" width="36" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.3" />
              <circle cx="20" cy="132" r="2.5" fill="#64748b" />
              <rect x="28" y="129.5" width="24" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.25" />

              <!-- 顶部三张统计小卡 -->
              <rect x="90" y="40" width="86" height="40" rx="7" fill="#151f32" stroke="#ffffff" stroke-opacity="0.07" />
              <rect x="99" y="49" width="18" height="18" rx="5" fill="#3b82f6" fill-opacity="0.2" />
              <circle cx="108" cy="58" r="4" fill="#60a5fa" />
              <rect x="124" y="50" width="38" height="6" rx="3" fill="#ffffff" fill-opacity="0.82" />
              <rect x="124" y="61" width="26" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.45" />

              <rect x="186" y="40" width="86" height="40" rx="7" fill="#151f32" stroke="#ffffff" stroke-opacity="0.07" />
              <rect x="195" y="49" width="18" height="18" rx="5" fill="#10b981" fill-opacity="0.2" />
              <circle cx="204" cy="58" r="4" fill="#34d399" />
              <rect x="220" y="50" width="34" height="6" rx="3" fill="#ffffff" fill-opacity="0.82" />
              <rect x="220" y="61" width="40" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.45" />

              <rect x="282" y="40" width="86" height="40" rx="7" fill="#151f32" stroke="#ffffff" stroke-opacity="0.07" />
              <rect x="291" y="49" width="18" height="18" rx="5" fill="#0ea5e9" fill-opacity="0.2" />
              <circle cx="300" cy="58" r="4" fill="#38bdf8" />
              <rect x="316" y="50" width="36" height="6" rx="3" fill="#ffffff" fill-opacity="0.82" />
              <rect x="316" y="61" width="28" height="4.5" rx="2.25" fill="#94a3b8" fill-opacity="0.45" />

              <!-- 左侧趋势折线卡 -->
              <rect x="90" y="90" width="182" height="122" rx="8" fill="#151f32" stroke="#ffffff" stroke-opacity="0.07" />
              <rect x="102" y="102" width="52" height="5.5" rx="2.75" fill="#ffffff" fill-opacity="0.78" />
              <rect x="232" y="102" width="28" height="5.5" rx="2.75" fill="#60a5fa" fill-opacity="0.35" />
              <line x1="102" y1="126" x2="260" y2="126" stroke="#ffffff" stroke-opacity="0.05" />
              <line x1="102" y1="150" x2="260" y2="150" stroke="#ffffff" stroke-opacity="0.05" />
              <line x1="102" y1="174" x2="260" y2="174" stroke="#ffffff" stroke-opacity="0.05" />
              <line x1="102" y1="196" x2="260" y2="196" stroke="#ffffff" stroke-opacity="0.08" />
              <path d="M102 182C122 178 134 146 154 148C174 150 184 128 206 132C226 136 240 116 260 120V196H102V182Z" fill="url(#consoleAreaFill)" />
              <path d="M102 182C122 178 134 146 154 148C174 150 184 128 206 132C226 136 240 116 260 120" class="svg-accent-stroke" stroke-width="2.2" stroke-linecap="round" />
              <path d="M102 190C124 186 142 168 164 170C186 172 204 154 226 156C240 157 250 144 260 146" stroke="#38bdf8" stroke-opacity="0.65" stroke-width="1.6" stroke-dasharray="3 3" stroke-linecap="round" />
              <circle cx="206" cy="132" r="6" fill="#3b82f6" fill-opacity="0.25" />
              <circle cx="206" cy="132" r="3" fill="#ffffff" class="svg-accent-stroke" stroke-width="1.6" />

              <!-- 右侧系统监控环形与权限列表卡 -->
              <rect x="282" y="90" width="86" height="122" rx="8" fill="#151f32" stroke="#ffffff" stroke-opacity="0.07" />
              <circle cx="325" cy="128" r="20" stroke="#ffffff" stroke-opacity="0.08" stroke-width="5" />
              <circle cx="325" cy="128" r="20" class="svg-accent-stroke" stroke-width="5" stroke-dasharray="88 38" stroke-linecap="round" transform="rotate(-90 325 128)" />
              <rect x="315" y="125" width="20" height="5.5" rx="2.75" fill="#ffffff" fill-opacity="0.82" />
              <circle cx="297" cy="166" r="2.8" fill="#34d399" />
              <rect x="305" y="163.5" width="46" height="4.5" rx="2.25" fill="#cbd5e1" fill-opacity="0.55" />
              <circle cx="297" cy="181" r="2.8" fill="#60a5fa" />
              <rect x="305" y="178.5" width="38" height="4.5" rx="2.25" fill="#cbd5e1" fill-opacity="0.45" />
              <circle cx="297" cy="196" r="2.8" fill="#38bdf8" />
              <rect x="305" y="193.5" width="44" height="4.5" rx="2.25" fill="#cbd5e1" fill-opacity="0.38" />
            </svg>
          </div>

          <!-- 等宽三列能力卡片 -->
          <div class="brand-tags">
            <span class="brand-tag">
              <el-icon><Lock /></el-icon>
              <span>RBAC 权限</span>
            </span>
            <span class="brand-tag">
              <el-icon><Cpu /></el-icon>
              <span>代码生成</span>
            </span>
            <span class="brand-tag">
              <el-icon><Monitor /></el-icon>
              <span>服务监控</span>
            </span>
          </div>
        </div>
      </div>
    </div>

    <!-- 右侧认证表单区 -->
    <div class="login-panel">
      <div class="login-card">
        <div class="mobile-brand">
          <img :src="logo" alt="ELADMIN" class="mobile-logo-img">
          <span>ELADMIN</span>
        </div>
        <div class="login-header">
          <h2 class="login-title">欢迎登录</h2>
          <p class="login-subtitle">请输入账号与验证码以进入管理控制台</p>
        </div>

        <el-form
          ref="loginForm"
          :model="loginForm"
          :rules="loginRules"
          label-position="top"
          hide-required-asterisk
          class="login-form"
        >
          <el-form-item label="账号" prop="username">
            <el-input
              v-model="loginForm.username"
              type="text"
              autocomplete="username"
              placeholder="请输入账号"
            >
              <template #prefix>
                <svg-icon icon-class="user" class="el-input__icon input-icon" />
              </template>
            </el-input>
          </el-form-item>

          <el-form-item label="密码" prop="password">
            <el-input
              v-model="loginForm.password"
              type="password"
              show-password
              autocomplete="current-password"
              placeholder="请输入密码"
              @keyup.enter="handleLogin"
            >
              <template #prefix>
                <svg-icon icon-class="password" class="el-input__icon input-icon" />
              </template>
            </el-input>
          </el-form-item>

          <el-form-item v-if="captchaEnabled" label="验证码" prop="code">
            <div class="captcha-row">
              <el-input
                ref="codeInput"
                v-model="loginForm.code"
                autocomplete="off"
                placeholder="请输入验证码"
                class="captcha-input"
                @keyup.enter="handleLogin"
              >
                <template #prefix>
                  <svg-icon icon-class="validCode" class="el-input__icon input-icon" />
                </template>
              </el-input>
              <div
                class="login-code"
                role="button"
                tabindex="0"
                title="点击刷新验证码"
                @click="getCode"
                @keydown.enter.prevent="getCode"
              >
                <img v-if="codeUrl" :src="codeUrl" alt="验证码">
                <span v-else-if="codeLoading" class="code-placeholder">
                  <el-icon class="is-loading"><Loading /></el-icon>
                </span>
                <span v-else class="code-placeholder">
                  <el-icon><Refresh /></el-icon>
                  <span>重试</span>
                </span>
                <span v-if="codeUrl" class="code-refresh-hint">
                  <el-icon><Refresh /></el-icon>
                  <span>换一张</span>
                </span>
              </div>
            </div>
          </el-form-item>

          <div class="login-extra">
            <el-checkbox v-model="loginForm.rememberMe" size="default">记住我</el-checkbox>
          </div>

          <el-form-item class="submit-item">
            <el-button
              :loading="loading"
              type="primary"
              class="login-submit-btn"
              @click.prevent="handleLogin"
            >
              <span v-if="!loading">登 录</span>
              <span v-else>登 录 中...</span>
            </el-button>
          </el-form-item>
        </el-form>
      </div>

      <div v-if="settingsStore.showFooter" class="login-footer">
        <span v-html="settingsStore.footerTxt" />
        <template v-if="settingsStore.caseNumber">
          <span> · </span>
          <a href="https://beian.miit.gov.cn/#/Integrated/index" target="_blank">{{ settingsStore.caseNumber }}</a>
        </template>
      </div>
    </div>
  </div>
</template>

<script>
import { encrypt } from '@/utils/rsaEncrypt'
import Config from '@/settings'
import { getCodeImg } from '@/api/login'
import { useSettingsStore, useUserStore } from '@/store'
import Cookies from 'js-cookie'
import Logo from '@/assets/images/logo.png'
export default {
  name: 'Login',
  data() {
    return {
      logo: Logo,
      captchaEnabled: true,
      codeUrl: '',
      codeLoading: false,
      cookiePass: '',
      loginForm: {
        username: 'admin',
        password: '123456',
        rememberMe: false,
        code: '',
        uuid: ''
      },
      loading: false,
      redirect: undefined
    }
  },
  computed: {
    settingsStore() {
      return useSettingsStore()
    },
    siteTitle() {
      return this.settingsStore.title || Config.title
    },
    loginRules() {
      const rules = {
        username: [{ required: true, trigger: 'blur', message: '用户名不能为空' }],
        password: [{ required: true, trigger: 'blur', message: '密码不能为空' }]
      }
      if (this.captchaEnabled) {
        rules.code = [{ required: true, trigger: 'blur', message: '验证码不能为空' }]
      }
      return rules
    }
  },
  watch: {
    '$route.query.redirect': {
      handler(redirect) {
        this.redirect = typeof redirect === 'string' ? redirect : undefined
      },
      immediate: true
    }
  },
  created() {
    // 获取验证码
    this.getCode()
    // 获取用户名密码等Cookie
    this.getCookie()
    // token 过期提示
    this.point()
  },
  methods: {
    getCode() {
      if (this.codeLoading) {
        return Promise.resolve()
      }
      this.codeLoading = true
      return getCodeImg().then(res => {
        const enabled = res.captchaEnabled !== false
        this.captchaEnabled = enabled
        if (enabled) {
          this.codeUrl = res.img
          this.loginForm.uuid = res.uuid
        } else {
          this.codeUrl = ''
          this.loginForm.code = ''
          this.loginForm.uuid = ''
          if (this.$refs.loginForm) {
            this.$refs.loginForm.clearValidate('code')
          }
        }
        this.codeLoading = false
      }).catch(() => {
        this.codeUrl = ''
        this.codeLoading = false
      })
    },
    getCookie() {
      const username = Cookies.get('username')
      let password = Cookies.get('password')
      const rememberMe = Cookies.get('rememberMe')
      // 保存cookie里面的加密后的密码
      this.cookiePass = password === undefined ? '' : password
      password = password === undefined ? this.loginForm.password : password
      this.loginForm = {
        username: username === undefined ? this.loginForm.username : username,
        password: password,
        rememberMe: rememberMe === 'true',
        code: '',
        uuid: this.loginForm.uuid
      }
    },
    handleLogin() {
      if (this.loading || (this.captchaEnabled && this.codeLoading)) {
        return
      }
      this.loading = true
      this.$refs.loginForm.validate(valid => {
        if (!valid) {
          this.loading = false
          return
        }
        const user = {
          username: this.loginForm.username,
          password: this.loginForm.password,
          rememberMe: this.loginForm.rememberMe,
          code: this.loginForm.code,
          uuid: this.loginForm.uuid
        }
        if (user.password !== this.cookiePass) {
          user.password = encrypt(user.password)
        }
        if (user.rememberMe) {
          Cookies.set('username', user.username, { expires: Config.passCookieExpires })
          Cookies.set('password', user.password, { expires: Config.passCookieExpires })
          Cookies.set('rememberMe', user.rememberMe, { expires: Config.passCookieExpires })
        } else {
          Cookies.remove('username')
          Cookies.remove('password')
          Cookies.remove('rememberMe')
        }
        useUserStore().Login(user).then(() => {
          const nav = this.$router.push(this.redirect || '/')
          if (nav && typeof nav.finally === 'function') {
            nav.catch(() => {}).finally(() => {
              if (this.$route && this.$route.path === '/login') {
                this.loading = false
              }
            })
          }
        }).catch(() => {
          this.loading = false
          // 管理员可能在登录页打开后切换验证码，失败时重新获取开关状态。
          this.loginForm.code = ''
          this.getCode().then(() => {
            if (this.captchaEnabled) {
              this.$nextTick(() => {
                if (this.$refs.loginForm) {
                  this.$refs.loginForm.clearValidate('code')
                }
                if (this.$refs.codeInput) {
                  this.$refs.codeInput.focus()
                }
              })
            }
          })
        })
      })
    },
    point() {
      const point = Cookies.get('point') !== undefined
      if (point) {
        this.$notify({
          title: '',
          message: '当前登录状态已过期，请重新登录！',
          type: 'warning',
          duration: 5000
        })
        Cookies.remove('point')
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  width: 100%;
  background: #ffffff;
}

.login-brand {
  position: relative;
  flex: 1;
  min-width: 0;
  background: linear-gradient(155deg, #111622 0%, #161b26 55%, #111827 100%);
  color: #f8fafc;
  overflow: hidden;
  display: flex;
  flex-direction: column;

  &::before {
    content: '';
    position: absolute;
    width: 460px;
    height: 460px;
    border-radius: 50%;
    background: radial-gradient(
      circle,
      var(--theme-color-dark-bg, rgba(22, 119, 255, 0.24)) 0%,
      rgba(22, 119, 255, 0) 70%
    );
    top: -150px;
    right: -130px;
    pointer-events: none;
  }

  &::after {
    content: '';
    position: absolute;
    width: 340px;
    height: 340px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(56, 189, 248, 0.12) 0%, rgba(56, 189, 248, 0) 70%);
    bottom: -110px;
    left: -90px;
    pointer-events: none;
  }

  .brand-grid {
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(rgba(255, 255, 255, 0.03) 1px, transparent 1px),
      linear-gradient(90deg, rgba(255, 255, 255, 0.03) 1px, transparent 1px);
    background-size: 36px 36px;
    pointer-events: none;
  }

  .brand-content {
    position: relative;
    z-index: 1;
    display: flex;
    flex-direction: column;
    justify-content: center;
    align-items: center;
    height: 100%;
    padding: 48px 44px 68px;
  }

  .brand-hero {
    width: 100%;
    max-width: 488px;
    text-align: left;
  }

  .brand-logo {
    display: flex;
    align-items: center;
    gap: 10px;
    margin-bottom: 16px;

    .brand-logo-img {
      width: 28px;
      height: 28px;
      border-radius: 7px;
      object-fit: contain;
      flex-shrink: 0;
    }

    .brand-logo-text {
      font-size: 16px;
      font-weight: 600;
      letter-spacing: 0.8px;
      color: #ffffff;
    }
  }

  .brand-heading {
    margin: 0 0 10px;
    font-size: 26px;
    font-weight: 600;
    line-height: 1.32;
    color: #ffffff;
    letter-spacing: 0.3px;
  }

  .brand-desc {
    margin: 0 0 22px;
    font-size: 13.5px;
    line-height: 1.65;
    color: #94a3b8;
  }

  .console-preview {
    width: 100%;
    margin: 0;
    border-radius: 12px;
    box-shadow: 0 22px 44px -18px rgba(0, 0, 0, 0.65);

    .console-svg {
      display: block;
      width: 100%;
      height: auto;

      .svg-accent-bg {
        fill: var(--theme-color-dark-bg, rgba(22, 119, 255, 0.26));
        stroke: var(--theme-color-dark-border, rgba(22, 119, 255, 0.42));
      }

      .svg-accent-fill {
        fill: var(--theme-color-dark-text, #60a5fa);
      }

      .svg-accent-stroke {
        stroke: var(--theme-color, #3b82f6);
      }
    }
  }

  .brand-tags {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 10px;
    margin-top: 16px;

    .brand-tag {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      gap: 6px;
      padding: 9px 10px;
      border-radius: 8px;
      font-size: 12.5px;
      color: #cbd5e1;
      background: rgba(255, 255, 255, 0.05);
      border: 1px solid rgba(255, 255, 255, 0.08);

      .el-icon {
        font-size: 13px;
        color: var(--theme-color-dark-text, #60a5fa);
      }
    }
  }
}

.login-panel {
  width: 40%;
  min-width: 460px;
  max-width: 560px;
  flex-shrink: 0;
  position: relative;
  z-index: 2;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px 28px 68px;
  background: #ffffff;
  box-shadow: -12px 0 36px rgba(15, 23, 42, 0.12);
}

.login-card {
  width: 100%;
  max-width: 368px;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 22px;
  font-size: 17px;
  font-weight: 600;
  color: #0f172a;

  .mobile-logo-img {
    width: 30px;
    height: 30px;
    border-radius: 7px;
  }
}

.login-header {
  margin-bottom: 24px;

  .login-title {
    margin: 0 0 6px;
    font-size: 24px;
    font-weight: 600;
    line-height: 1.3;
    color: #0f172a;
  }

  .login-subtitle {
    margin: 0;
    font-size: 13.5px;
    line-height: 1.5;
    color: #64748b;
  }
}

.login-form {
  :deep(.el-form-item) {
    margin-bottom: 16px;
  }

  :deep(.el-form-item__label) {
    height: auto;
    margin-bottom: 0;
    padding: 0 0 6px;
    line-height: 1.4;
    font-size: 13px;
    font-weight: 500;
    color: #334155;
  }

  :deep(.el-input) {
    &:focus-within .input-icon {
      color: var(--theme-color, #1677ff);
    }
  }

  :deep(.el-input__wrapper) {
    height: 42px;
    border-radius: 8px;
    padding: 0 12px;
    background-color: #f8fafc;
    box-shadow: 0 0 0 1px #dbe2ea inset;
    transition: background-color 0.2s ease, box-shadow 0.2s ease;

    &:hover {
      box-shadow: 0 0 0 1px #cbd5e1 inset;
    }

    &.is-focus {
      background-color: #ffffff;
      box-shadow: 0 0 0 1px var(--theme-color, #1677ff) inset, 0 0 0 3px var(--theme-color-light, #e8f3ff);
    }
  }

  :deep(.el-input__inner) {
    height: 40px;
    line-height: 40px;
    font-size: 14px;
    color: #0f172a;
  }

  .input-icon {
    width: 15px;
    height: 15px;
    color: #94a3b8;
    transition: color 0.2s ease;
  }

  .captcha-row {
    width: 100%;
    display: flex;
    align-items: center;
    gap: 10px;

    .captcha-input {
      flex: 1;
      min-width: 0;
    }

    .login-code {
      position: relative;
      width: 124px;
      height: 42px;
      padding: 3px 6px;
      flex-shrink: 0;
      border-radius: 8px;
      border: 1px solid #dbe2ea;
      background: #ffffff;
      overflow: hidden;
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: border-color 0.2s ease, box-shadow 0.2s ease;

      &:hover,
      &:focus-visible {
        outline: none;
        border-color: var(--theme-color, #1677ff);
        box-shadow: 0 0 0 3px var(--theme-color-light, #e8f3ff);

        .code-refresh-hint {
          opacity: 1;
        }
      }

      img {
        display: block;
        width: 100%;
        height: 100%;
        object-fit: contain;
      }

      .code-placeholder {
        display: inline-flex;
        align-items: center;
        gap: 4px;
        font-size: 12.5px;
        color: #64748b;
      }

      .code-refresh-hint {
        position: absolute;
        inset: 0;
        display: flex;
        align-items: center;
        justify-content: center;
        gap: 4px;
        font-size: 12.5px;
        font-weight: 500;
        color: var(--theme-color, #1677ff);
        background: rgba(255, 255, 255, 0.9);
        opacity: 0;
        transition: opacity 0.18s ease;
      }
    }
  }

  .login-extra {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin: 4px 0 20px;

    :deep(.el-checkbox) {
      height: auto;
      line-height: 19px;
    }

    :deep(.el-checkbox__label) {
      font-size: 13.5px;
      color: #475569;
    }
  }

  .submit-item {
    margin-bottom: 0;
  }

  .login-submit-btn {
    width: 100%;
    height: 43px;
    border-radius: 8px;
    font-size: 15px;
    font-weight: 500;
    letter-spacing: 2px;
    box-shadow: 0 6px 16px -6px var(--theme-color, #1677ff);
    transition: transform 0.15s ease, box-shadow 0.2s ease;

    &:hover:not(.is-loading) {
      transform: translateY(-1px);
      box-shadow: 0 8px 20px -6px var(--theme-color, #1677ff);
    }

    &:active:not(.is-loading) {
      transform: translateY(0);
    }
  }
}

.login-footer {
  position: absolute;
  bottom: 24px;
  left: 0;
  right: 0;
  text-align: center;
  font-size: 12.5px;
  line-height: 1.5;
  color: #94a3b8;

  :deep(a) {
    color: #94a3b8;
    transition: color 0.2s ease;

    &:hover {
      color: var(--theme-color, #1677ff);
      text-decoration: underline;
      text-underline-offset: 3px;
    }
  }
}

/* 移动端响应 */
@media (max-width: 900px) {
  .login-brand {
    display: none;
  }

  .login-panel {
    width: 100%;
    min-width: 0;
    max-width: none;
    box-shadow: none;
    padding: 40px 20px 64px;
  }

  .mobile-brand {
    display: flex;
  }
}
</style>

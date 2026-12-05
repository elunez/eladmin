<template>
  <div class="login-page">
    <!-- 左侧品牌视觉区 -->
    <div class="login-brand">
      <div class="brand-grid" />
      <div class="brand-content">
        <div class="brand-logo">
          <img :src="logo" alt="ELADMIN" class="brand-logo-img">
          <span class="brand-logo-text">ELADMIN</span>
        </div>
        <div class="brand-hero">
          <h1 class="brand-heading">企业级后台管理系统</h1>
          <p class="brand-desc">
            开箱即用的权限治理、组织架构与研发运维平台，让团队把精力聚焦在核心业务交付。
          </p>
          <ul class="brand-features">
            <li>
              <i class="el-icon-lock" />
              <span>细粒度 RBAC 权限控制与多维数据隔离</span>
            </li>
            <li>
              <i class="el-icon-menu" />
              <span>动态菜单路由、数据字典与在线代码生成</span>
            </li>
            <li>
              <i class="el-icon-monitor" />
              <span>服务监控、操作日志与定时任务统一治理</span>
            </li>
          </ul>
        </div>
        <div class="brand-meta">
          <span>Spring Boot + Vue</span>
          <span class="meta-sep">/</span>
          <span>Apache License 2.0</span>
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
          label-position="left"
          label-width="0px"
          class="login-form"
        >
          <el-form-item prop="username">
            <el-input
              v-model="loginForm.username"
              type="text"
              auto-complete="off"
              placeholder="请输入账号"
            >
              <svg-icon slot="prefix" icon-class="user" class="el-input__icon input-icon" />
            </el-input>
          </el-form-item>
          <el-form-item prop="password">
            <el-input
              v-model="loginForm.password"
              type="password"
              show-password
              auto-complete="off"
              placeholder="请输入密码"
              @keyup.enter.native="handleLogin"
            >
              <svg-icon slot="prefix" icon-class="password" class="el-input__icon input-icon" />
            </el-input>
          </el-form-item>
          <el-form-item prop="code">
            <div class="captcha-row">
              <el-input
                v-model="loginForm.code"
                auto-complete="off"
                placeholder="请输入验证码"
                class="captcha-input"
                @keyup.enter.native="handleLogin"
              >
                <svg-icon slot="prefix" icon-class="validCode" class="el-input__icon input-icon" />
              </el-input>
              <div class="login-code" title="点击刷新验证码" @click="getCode">
                <img v-if="codeUrl" :src="codeUrl" alt="验证码">
              </div>
            </div>
          </el-form-item>

          <div class="login-extra">
            <el-checkbox v-model="loginForm.rememberMe">记住我</el-checkbox>
          </div>

          <el-form-item class="submit-item">
            <el-button
              :loading="loading"
              type="primary"
              class="login-submit-btn"
              @click.native.prevent="handleLogin"
            >
              <span v-if="!loading">登 录</span>
              <span v-else>登 录 中...</span>
            </el-button>
          </el-form-item>
        </el-form>
      </div>

      <div v-if="$store.state.settings.showFooter" class="login-footer">
        <span v-html="$store.state.settings.footerTxt" />
        <span v-if="$store.state.settings.caseNumber"> · </span>
        <a href="https://beian.miit.gov.cn/#/Integrated/index" target="_blank">{{ $store.state.settings.caseNumber }}</a>
      </div>
    </div>
  </div>
</template>

<script>
import { encrypt } from '@/utils/rsaEncrypt'
import Config from '@/settings'
import { getCodeImg } from '@/api/login'
import Cookies from 'js-cookie'
import Logo from '@/assets/images/logo.png'
export default {
  name: 'Login',
  data() {
    return {
      logo: Logo,
      codeUrl: '',
      cookiePass: '',
      loginForm: {
        username: 'admin',
        password: '123456',
        rememberMe: false,
        code: '',
        uuid: ''
      },
      loginRules: {
        username: [{ required: true, trigger: 'blur', message: '用户名不能为空' }],
        password: [{ required: true, trigger: 'blur', message: '密码不能为空' }],
        code: [{ required: true, trigger: 'change', message: '验证码不能为空' }]
      },
      loading: false,
      redirect: undefined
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
      getCodeImg().then(res => {
        this.codeUrl = res.img
        this.loginForm.uuid = res.uuid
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
        rememberMe: rememberMe === undefined ? false : Boolean(rememberMe),
        code: ''
      }
    },
    handleLogin() {
      this.$refs.loginForm.validate(valid => {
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
        if (valid) {
          this.loading = true
          if (user.rememberMe) {
            Cookies.set('username', user.username, { expires: Config.passCookieExpires })
            Cookies.set('password', user.password, { expires: Config.passCookieExpires })
            Cookies.set('rememberMe', user.rememberMe, { expires: Config.passCookieExpires })
          } else {
            Cookies.remove('username')
            Cookies.remove('password')
            Cookies.remove('rememberMe')
          }
          this.$store.dispatch('Login', user).then(() => {
            this.loading = false
            this.$router.push({ path: this.redirect || '/' })
          }).catch(() => {
            this.loading = false
            this.getCode()
          })
        } else {
          console.log('error submit!!')
          return false
        }
      })
    },
    point() {
      const point = Cookies.get('point') !== undefined
      if (point) {
        this.$notify({
          title: '提示',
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
  width: 46%;
  min-width: 420px;
  background: linear-gradient(155deg, #131b2c 0%, #1b263b 55%, #162134 100%);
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
    background: radial-gradient(circle, rgba(22, 119, 255, 0.22) 0%, rgba(22, 119, 255, 0) 70%);
    top: -120px;
    right: -120px;
    pointer-events: none;
  }

  &::after {
    content: '';
    position: absolute;
    width: 380px;
    height: 380px;
    border-radius: 50%;
    background: radial-gradient(circle, rgba(14, 165, 233, 0.14) 0%, rgba(14, 165, 233, 0) 70%);
    bottom: -100px;
    left: -80px;
    pointer-events: none;
  }

  .brand-grid {
    position: absolute;
    inset: 0;
    background-image:
      linear-gradient(rgba(255, 255, 255, 0.03) 1px, transparent 1px),
      linear-gradient(90deg, rgba(255, 255, 255, 0.03) 1px, transparent 1px);
    background-size: 40px 40px;
    pointer-events: none;
  }

  .brand-content {
    position: relative;
    z-index: 1;
    display: flex;
    flex-direction: column;
    justify-content: space-between;
    height: 100%;
    padding: 40px 48px;
  }

  .brand-logo {
    display: flex;
    align-items: center;
    gap: 12px;

    .brand-logo-img {
      width: 32px;
      height: 32px;
      border-radius: 8px;
      object-fit: contain;
    }

    .brand-logo-text {
      font-size: 18px;
      font-weight: 600;
      letter-spacing: 1px;
      color: #ffffff;
    }
  }

  .brand-hero {
    max-width: 420px;

    .brand-heading {
      margin: 0 0 16px;
      font-size: 32px;
      font-weight: 600;
      line-height: 1.3;
      color: #ffffff;
      letter-spacing: 0.5px;
    }

    .brand-desc {
      margin: 0 0 32px;
      font-size: 14.5px;
      line-height: 1.75;
      color: #94a3b8;
    }

    .brand-features {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: 16px;

      li {
        display: flex;
        align-items: center;
        gap: 12px;
        font-size: 14px;
        color: #cbd5e1;

        i {
          width: 28px;
          height: 28px;
          border-radius: 6px;
          background: rgba(255, 255, 255, 0.07);
          border: 1px solid rgba(255, 255, 255, 0.08);
          display: inline-flex;
          align-items: center;
          justify-content: center;
          color: #60a5fa;
          font-size: 14px;
          flex-shrink: 0;
        }
      }
    }
  }

  .brand-meta {
    font-size: 12.5px;
    color: #64748b;
    display: flex;
    align-items: center;
    gap: 8px;

    .meta-sep {
      opacity: 0.5;
    }
  }
}

.login-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  padding: 40px 24px 64px;
  position: relative;
  background: #ffffff;
}

.login-card {
  width: 100%;
  max-width: 380px;
}

.mobile-brand {
  display: none;
  align-items: center;
  gap: 10px;
  margin-bottom: 24px;
  font-size: 18px;
  font-weight: 600;
  color: #1f2937;

  .mobile-logo-img {
    width: 30px;
    height: 30px;
    border-radius: 6px;
  }
}

.login-header {
  margin-bottom: 30px;

  .login-title {
    margin: 0 0 8px;
    font-size: 26px;
    font-weight: 600;
    color: #111827;
  }

  .login-subtitle {
    margin: 0;
    font-size: 14px;
    color: #6b7280;
  }
}

.login-form {
  ::v-deep .el-form-item {
    margin-bottom: 20px;
  }

  ::v-deep .el-input__inner {
    height: 42px;
    line-height: 42px;
    border-radius: 8px;
    padding-left: 36px;
    font-size: 14px;
    border-color: #e2e8f0;
    background-color: #f8fafc;

    &:focus {
      background-color: #ffffff;
      border-color: var(--theme-color, #1677ff);
    }
  }

  ::v-deep .el-input__prefix {
    left: 10px;
    display: inline-flex;
    align-items: center;
  }

  .input-icon {
    width: 15px;
    height: 15px;
    color: #94a3b8;
  }

  .captcha-row {
    display: flex;
    align-items: center;
    gap: 12px;

    .captcha-input {
      flex: 1;
    }

    .login-code {
      width: 124px;
      height: 42px;
      flex-shrink: 0;
      border-radius: 8px;
      border: 1px solid #e2e8f0;
      background: #f8fafc;
      overflow: hidden;
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: center;
      transition: border-color 0.2s ease;

      &:hover {
        border-color: var(--theme-color, #1677ff);
      }

      img {
        width: 100%;
        height: 100%;
        object-fit: contain;
      }
    }
  }

  .login-extra {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 24px;
  }

  .submit-item {
    margin-bottom: 0;
  }

  .login-submit-btn {
    width: 100%;
    height: 42px;
    border-radius: 8px;
    font-size: 15px;
    font-weight: 500;
    letter-spacing: 2px;
  }
}

.login-footer {
  position: absolute;
  bottom: 20px;
  left: 0;
  right: 0;
  text-align: center;
  font-size: 12px;
  color: #94a3b8;

  ::v-deep a {
    color: #64748b;

    &:hover {
      color: var(--theme-color, #1677ff);
    }
  }
}

@media (max-width: 900px) {
  .login-brand {
    display: none;
  }

  .mobile-brand {
    display: flex;
  }
}
</style>

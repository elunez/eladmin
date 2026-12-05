<template>
  <div class="error-page">
    <main class="error-content">
      <div class="error-visual" aria-hidden="true">
        <svg viewBox="0 0 260 200" fill="none" xmlns="http://www.w3.org/2000/svg" class="error-svg">
          <rect x="20" y="24" width="220" height="148" rx="12" fill="#ffffff" stroke="#e2e8f0" stroke-width="1.5" />
          <path d="M20 36C20 29.3726 25.3726 24 32 24H228C234.627 24 240 29.3726 240 36V52H20V36Z" fill="#f8fafc" />
          <line x1="20" y1="52" x2="240" y2="52" stroke="#e2e8f0" stroke-width="1.5" />
          <circle cx="38" cy="38" r="3.5" fill="#cbd5e1" />
          <circle cx="50" cy="38" r="3.5" fill="#cbd5e1" />
          <circle cx="62" cy="38" r="3.5" fill="#cbd5e1" />
          <rect x="82" y="32" width="136" height="12" rx="6" fill="#eef2f6" />
          <rect x="40" y="72" width="54" height="10" rx="5" fill="#e2e8f0" />
          <rect x="40" y="92" width="84" height="8" rx="4" fill="#f1f5f9" />
          <rect x="40" y="108" width="68" height="8" rx="4" fill="#f1f5f9" />
          <path d="M132 106C146 106 154 96 164 96" stroke="#cbd5e1" stroke-width="1.5" stroke-dasharray="4 4" stroke-linecap="round" />
          <circle cx="188" cy="108" r="30" class="accent-soft-fill" />
          <circle cx="188" cy="108" r="21" fill="#ffffff" class="accent-stroke" stroke-width="2" />
          <path d="M181 101L195 115M195 101L181 115" class="accent-stroke" stroke-width="2.2" stroke-linecap="round" />
          <path d="M204 124L216 136" class="accent-stroke" stroke-width="2.6" stroke-linecap="round" />
          <rect x="40" y="138" width="44" height="14" rx="4" fill="#f1f5f9" />
          <rect x="92" y="138" width="52" height="14" rx="4" fill="#f1f5f9" />
        </svg>
      </div>
      <div class="error-body">
        <div class="error-code">404</div>
        <h1 class="error-title">找不到这个页面</h1>
        <p class="error-desc">当前访问的地址不存在，可能已被移除、调整路径，或链接拼写有误。</p>
        <div class="error-actions">
          <el-button type="primary" size="small" icon="el-icon-s-home" @click="goHome">返回首页</el-button>
          <el-button size="small" icon="el-icon-back" @click="goBack">返回上一页</el-button>
        </div>
      </div>
    </main>
  </div>
</template>

<script>
export default {
  name: 'Page404',
  methods: {
    goHome() {
      this.$router.push({ path: '/dashboard' })
    },
    goBack() {
      if (window.history.length > 1) {
        this.$router.go(-1)
      } else {
        this.$router.push({ path: '/dashboard' })
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.error-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 32px 24px;
  background-color: #f8fafc;
  background-image: radial-gradient(#e2e8f0 1px, transparent 1px);
  background-size: 24px 24px;
}

.error-content {
  width: 100%;
  max-width: 720px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 56px;
}

.error-visual {
  flex: 0 0 260px;
}

.error-svg {
  display: block;
  width: 100%;
  height: auto;

  .accent-soft-fill {
    fill: var(--theme-color-light, #e8f3ff);
  }

  .accent-stroke {
    stroke: var(--theme-color, #1677ff);
  }
}

.error-body {
  flex: 1;
  min-width: 0;
  text-align: left;
}

.error-code {
  font-size: 76px;
  font-weight: 700;
  line-height: 1;
  letter-spacing: -0.04em;
  font-variant-numeric: tabular-nums;
  color: #0f172a;
  margin-bottom: 14px;
}

.error-title {
  margin: 0 0 10px;
  font-size: 21px;
  font-weight: 600;
  line-height: 1.4;
  color: #0f172a;
}

.error-desc {
  margin: 0 0 26px;
  font-size: 14px;
  line-height: 1.65;
  color: #64748b;
  max-width: 360px;
}

.error-actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;

  ::v-deep .el-button + .el-button {
    margin-left: 0;
  }
}

@media (max-width: 680px) {
  .error-content {
    flex-direction: column;
    gap: 28px;
    text-align: center;
  }

  .error-visual {
    flex: none;
    width: 220px;
  }

  .error-body {
    text-align: center;
  }

  .error-code {
    font-size: 64px;
  }

  .error-desc {
    margin-left: auto;
    margin-right: auto;
  }

  .error-actions {
    justify-content: center;
  }
}
</style>

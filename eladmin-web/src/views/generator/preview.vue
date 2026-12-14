<template>
  <div class="app-container generator-preview-page">
    <el-card v-loading="loading" class="box-card preview-card" shadow="never">
      <template #header>
        <div class="preview-header-bar">
          <div class="preview-header-title">
            <el-icon class="title-icon"><DocumentCopy /></el-icon>
            <span class="title-text">代码预览</span>
            <el-tag size="small" effect="plain" class="table-name-tag">{{ tableName }}</el-tag>
            <span v-if="files.length" class="file-count">共 {{ files.length }} 个文件</span>
          </div>
          <div class="preview-header-actions">
            <el-button
              :disabled="!currentFile"
              icon="DocumentCopy"
              size="small"
              type="primary"
              plain
              @click="copyCurrent($event)"
            >复制当前代码</el-button>
            <el-button
              :loading="downloadLoading"
              icon="Download"
              size="small"
              type="warning"
              plain
              @click="toDownload"
            >打包下载</el-button>
            <router-link :to="'/sys-tools/generator/config/' + encodeURIComponent(tableName)" class="action-link">
              <el-button icon="Setting" size="small">编辑配置</el-button>
            </router-link>
            <el-button icon="Back" size="small" @click="goBack">返回</el-button>
          </div>
        </div>
      </template>

      <el-tabs v-if="files.length" v-model="activeName" type="card" class="preview-tabs">
        <el-tab-pane v-for="item in files" :key="item.name" :lazy="true" :label="item.name" :name="item.name">
          <div class="file-meta-bar">
            <span class="file-path">
              <el-icon><FolderOpened /></el-icon>
              <code>{{ item.path }}</code>
            </span>
            <el-tag size="small" effect="plain" type="info">{{ (item.language || 'text').toUpperCase() }}</el-tag>
          </div>
          <Java :value="item.content" :mode="resolveMode(item.language)" :height="height" />
        </el-tab-pane>
      </el-tabs>
      <el-empty v-else-if="!loading" description="暂无预览内容" />
    </el-card>
  </div>
</template>

<script>
import Java from '@/components/JavaEdit/index.vue'
import { download, preview } from '@/api/generator/generator'
import { downloadFile } from '@/utils/index'
import clip from '@/utils/clipboard'

const MODE_MAP = {
  java: 'text/x-java',
  xml: 'application/xml',
  javascript: 'text/javascript',
  vue: 'text/x-vue',
  sql: 'text/x-mysql'
}

export default {
  name: 'Preview',
  components: { Java },
  data() {
    return {
      tableName: '',
      files: [],
      height: '520px',
      activeName: 'Entity',
      loading: false,
      downloadLoading: false
    }
  },
  computed: {
    currentFile() {
      return this.files.find(item => item.name === this.activeName) || null
    }
  },
  watch: {
    '$route.params.tableName'(val) {
      if (val && val !== this.tableName) {
        this.tableName = val
        this.loadPreview()
      }
    }
  },
  created() {
    this.updateHeight()
    this.tableName = this.$route.params.tableName
    this.loadPreview()
  },
  mounted() {
    window.addEventListener('resize', this.updateHeight)
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.updateHeight)
  },
  methods: {
    updateHeight() {
      this.height = Math.max(360, document.documentElement.clientHeight - 280) + 'px'
    },
    resolveMode(language) {
      return MODE_MAP[language] || 'text/x-java'
    },
    loadPreview() {
      if (!this.tableName) {
        return
      }
      this.loading = true
      preview(this.tableName).then(data => {
        this.files = Array.isArray(data) ? data : []
        if (this.files.length && !this.files.some(item => item.name === this.activeName)) {
          this.activeName = this.files[0].name
        }
      }).catch(() => {
        this.files = []
      }).finally(() => {
        this.loading = false
      })
    },
    copyCurrent(event) {
      if (!this.currentFile) {
        return
      }
      clip(this.currentFile.content || '', event)
    },
    toDownload() {
      this.downloadLoading = true
      download(this.tableName).then(data => {
        downloadFile(data, this.tableName, 'zip')
      }).catch(() => {
        // 下载错误由响应拦截器提示。
      }).finally(() => {
        this.downloadLoading = false
      })
    },
    goBack() {
      if (window.history.length > 1) {
        this.$router.go(-1)
      } else {
        this.$router.push('/sys-tools/generator')
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.preview-card {
  :deep(.el-card__body) {
    padding-top: 12px;
  }
}

.preview-header-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.preview-header-title {
  display: inline-flex;
  align-items: center;
  gap: 8px;

  .title-icon {
    color: var(--theme-color, #1677ff);
    font-size: 16px;
  }

  .title-text {
    font-size: 15px;
    font-weight: 600;
    color: #1f2937;
  }

  .table-name-tag {
    font-weight: 500;
    border-radius: 4px;
  }

  .file-count {
    font-size: 12px;
    color: #94a3b8;
  }
}

.preview-header-actions {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;

  :deep(.el-button) {
    margin-left: 0;
  }

  .action-link {
    display: inline-flex;
  }
}

.preview-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 10px;
  }
}

.file-meta-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 6px 12px;
  margin-bottom: 8px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  font-size: 12.5px;
  color: #475569;

  .file-path {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;

    code {
      font-family: 'JetBrains Mono', Menlo, Monaco, Consolas, monospace;
      color: #334155;
    }
  }
}
</style>

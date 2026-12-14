<template>
  <div class="app-container generator-config-page">
    <el-card class="box-card config-card" shadow="never">
      <template #header>
        <div class="card-header-bar">
          <div class="card-header-title">
            <el-icon class="title-icon"><Grid /></el-icon>
            <span class="title-text">代码生成配置</span>
            <el-tag size="small" effect="plain" class="table-name-tag">{{ tableName }}</el-tag>
          </div>
          <div class="card-header-actions">
            <el-tooltip effect="dark" content="数据库中表字段变动时同步" placement="top">
              <el-button
                :loading="syncLoading"
                icon="Refresh"
                size="small"
                type="info"
                plain
                @click="sync"
              >同步字段</el-button>
            </el-tooltip>
            <router-link :to="'/sys-tools/generator/preview/' + encodeURIComponent(tableName)" class="action-link">
              <el-button icon="View" size="small">预览</el-button>
            </router-link>
            <el-button
              :loading="downloadLoading"
              icon="Download"
              size="small"
              type="warning"
              plain
              @click="toDownload"
            >打包下载</el-button>
            <el-button
              :loading="activeName === 'column' ? columnLoading : configLoading"
              icon="Check"
              size="small"
              type="primary"
              plain
              @click="handleSaveCurrent"
            >{{ activeName === 'column' ? '保存字段' : '保存配置' }}</el-button>
            <el-tooltip
              v-if="!generatorEnabled"
              content="当前环境禁止直接生成到本地源码目录，请使用预览或打包下载"
              placement="top"
            >
              <span class="disabled-btn-wrap">
                <el-button icon="Promotion" size="small" type="primary" disabled>保存并生成</el-button>
              </span>
            </el-tooltip>
            <el-button
              v-else
              :loading="genLoading"
              icon="Promotion"
              size="small"
              type="primary"
              @click="toGen"
            >保存并生成</el-button>
          </div>
        </div>
      </template>

      <el-tabs v-model="activeName" class="config-tabs">
        <!-- Tab 1: 字段配置 -->
        <el-tab-pane name="column">
          <template #label>
            <span class="tab-label">
              <el-icon><Tickets /></el-icon>
              <span>字段配置</span>
              <span class="tab-count">({{ columns.length }})</span>
            </span>
          </template>
          <el-form size="small">
            <el-table v-loading="loading" :data="columns" :max-height="tableHeight" size="small" style="width: 100%;">
              <el-table-column type="index" label="序号" width="66" />
              <el-table-column :show-overflow-tooltip="true" prop="columnName" min-width="140" label="字段名称">
                <template #default="scope">
                  <span class="column-name-cell">
                    <span>{{ scope.row.columnName }}</span>
                    <el-tag v-if="scope.row.keyType === 'PRI'" size="small" type="warning" effect="plain" class="pk-tag">PK</el-tag>
                  </span>
                </template>
              </el-table-column>
              <el-table-column :show-overflow-tooltip="true" prop="columnType" width="110" label="字段类型" />
              <el-table-column prop="remark" min-width="140" label="字段描述">
                <template #default="scope">
                  <el-input v-model="scope.row.remark" size="small" placeholder="输入字段描述" />
                </template>
              </el-table-column>
              <el-table-column align="center" width="76">
                <template #header>
                  <el-checkbox
                    :model-value="isAllChecked('notNull')"
                    :indeterminate="isIndeterminate('notNull')"
                    @change="toggleAll('notNull', $event)"
                  >必填</el-checkbox>
                </template>
                <template #default="scope">
                  <el-checkbox v-model="scope.row.notNull" />
                </template>
              </el-table-column>
              <el-table-column align="center" width="76">
                <template #header>
                  <el-checkbox
                    :model-value="isAllChecked('listShow')"
                    :indeterminate="isIndeterminate('listShow')"
                    @change="toggleAll('listShow', $event)"
                  >列表</el-checkbox>
                </template>
                <template #default="scope">
                  <el-checkbox v-model="scope.row.listShow" />
                </template>
              </el-table-column>
              <el-table-column align="center" width="76">
                <template #header>
                  <el-checkbox
                    :model-value="isAllChecked('formShow')"
                    :indeterminate="isIndeterminate('formShow')"
                    @change="toggleAll('formShow', $event)"
                  >表单</el-checkbox>
                </template>
                <template #default="scope">
                  <el-checkbox v-model="scope.row.formShow" />
                </template>
              </el-table-column>
              <el-table-column min-width="115" label="表单类型">
                <template #default="scope">
                  <el-select v-model="scope.row.formType" filterable clearable size="small" style="width: 100%;" placeholder="请选择">
                    <el-option label="文本框" value="Input" />
                    <el-option label="文本域" value="Textarea" />
                    <el-option label="单选框" value="Radio" />
                    <el-option label="下拉框" value="Select" />
                    <el-option label="日期框" value="Date" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column min-width="115" label="查询方式">
                <template #default="scope">
                  <el-select v-model="scope.row.queryType" filterable clearable size="small" style="width: 100%;" placeholder="请选择">
                    <el-option label="=" value="=" />
                    <el-option label="!=" value="!=" />
                    <el-option label=">=" value=">=" />
                    <el-option label="<=" value="<=" />
                    <el-option label="Like" value="Like" />
                    <el-option label="NotNull" value="NotNull" />
                    <el-option label="BetWeen" value="BetWeen" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column min-width="135" label="日期注解">
                <template #default="scope">
                  <el-select v-model="scope.row.dateAnnotation" filterable clearable size="small" style="width: 100%;" placeholder="请选择">
                    <el-option label="自动创建时间" value="CreationTimestamp" />
                    <el-option label="自动更新时间" value="UpdateTimestamp" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column min-width="125" label="关联字典">
                <template #default="scope">
                  <el-select v-model="scope.row.dictName" filterable clearable size="small" style="width: 100%;" placeholder="请选择">
                    <el-option v-for="item in dicts" :key="item.id" :label="item.remark === '' ? item.name : item.remark" :value="item.name" />
                  </el-select>
                </template>
              </el-table-column>
            </el-table>
          </el-form>
        </el-tab-pane>

        <!-- Tab 2: 生成配置 -->
        <el-tab-pane name="config">
          <template #label>
            <span class="tab-label">
              <el-icon><Setting /></el-icon>
              <span>生成配置</span>
              <el-tag v-if="hasMissingGenConfig" size="small" type="warning" effect="plain" class="tab-badge">待完善</el-tag>
            </span>
          </template>
          <el-form ref="form" :model="form" :rules="rules" size="small" label-width="82px" class="gen-config-form">
            <el-row :gutter="28">
              <el-col :xs="24" :md="12">
                <el-form-item label="作者名称" prop="author">
                  <el-input v-model="form.author" placeholder="请输入作者名称" />
                  <div class="config-hint">类注释上的作者名称</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="模块名称" prop="moduleName">
                  <el-select
                    v-model="form.moduleName"
                    filterable
                    allow-create
                    default-first-option
                    placeholder="选择或输入已存在的后端模块名"
                    style="width: 100%;"
                  >
                    <el-option v-for="item in moduleOptions" :key="item" :label="item" :value="item" />
                  </el-select>
                  <div class="config-hint">模块的名称，例如 eladmin-system 或 eladmin-modules/eladmin-biz</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="项目包名" prop="pack">
                  <el-input v-model="form.pack" placeholder="例如：vip.eladmin.system" />
                  <div class="config-hint">项目包的名称，如：vip.eladmin</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="接口名称" prop="apiAlias">
                  <el-input v-model="form.apiAlias" placeholder="请输入接口名称" />
                  <div class="config-hint">用于控制器、接口文档与菜单名称</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="前端路径" prop="path">
                  <el-input v-model="form.path" placeholder="例如：system/report" />
                  <div class="config-hint">输入 src/views 下的相对目录，例如 system/report</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="去表前缀" prop="prefix">
                  <el-input v-model="form.prefix" placeholder="默认不去除表前缀" />
                  <div class="config-hint">默认不去除表前缀，可自定义</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="是否覆盖" prop="cover">
                  <div class="cover-row">
                    <el-radio-group v-model="form.cover" size="small">
                      <el-radio-button :value="true">是</el-radio-button>
                      <el-radio-button :value="false">否</el-radio-button>
                    </el-radio-group>
                    <span class="cover-hint">谨防误操作，请慎重选择</span>
                  </div>
                </el-form-item>
              </el-col>
            </el-row>

            <div class="output-preview-box">
              <div class="preview-box-title">
                <el-icon><FolderOpened /></el-icon>
                <span>目标输出路径预览</span>
              </div>
              <div class="preview-path-grid">
                <div class="preview-path-item">
                  <span class="path-label">后端源码</span>
                  <code>{{ outputPreview.javaDir }}</code>
                </div>
                <div class="preview-path-item">
                  <span class="path-label">前端页面</span>
                  <code>{{ outputPreview.viewFile }}</code>
                </div>
                <div class="preview-path-item">
                  <span class="path-label">前端接口</span>
                  <code>{{ outputPreview.apiFile }}</code>
                </div>
                <div class="preview-path-item">
                  <span class="path-label">菜单脚本</span>
                  <code>{{ outputPreview.menuSql }}（仅预览与下载包内包含）</code>
                </div>
              </div>
            </div>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script>
import { get, update } from '@/api/generator/genConfig'
import { download, generate, getColumns, getMeta, save, sync } from '@/api/generator/generator'
import { getDicts } from '@/api/system/dict'
import { downloadFile } from '@/utils/index'

function toCamel(str) {
  return (str || '').replace(/_([a-zA-Z0-9])/g, (_, ch) => ch.toUpperCase())
}

export default {
  name: 'GeneratorConfig',
  data() {
    return {
      activeName: 'column',
      tableName: '',
      tableHeight: 500,
      loading: false,
      columnLoading: false,
      configLoading: false,
      syncLoading: false,
      downloadLoading: false,
      genLoading: false,
      generatorEnabled: true,
      moduleOptions: [],
      columns: [],
      dicts: [],
      form: {
        id: null,
        tableName: '',
        author: '',
        pack: '',
        path: '',
        moduleName: '',
        cover: false,
        apiPath: '',
        prefix: '',
        apiAlias: ''
      },
      rules: {
        author: [{ required: true, message: '作者不能为空', trigger: 'blur' }],
        pack: [{ required: true, message: '包路径不能为空', trigger: 'blur' }],
        moduleName: [{ required: true, message: '模块名称不能为空', trigger: 'change' }],
        path: [{ required: true, message: '前端路径不能为空', trigger: 'blur' }],
        apiAlias: [{ required: true, message: '接口名称不能为空', trigger: 'blur' }]
      }
    }
  },
  computed: {
    hasMissingGenConfig() {
      const f = this.form || {}
      return !f.author || !f.moduleName || !f.pack || !f.apiAlias || !f.path
    },
    outputPreview() {
      const moduleName = (this.form.moduleName || 'eladmin-system').trim()
      const packPath = (this.form.pack || 'vip.eladmin.generated').trim().replace(/\./g, '/')
      const prefix = this.form.prefix || ''
      const baseName = prefix && this.tableName.startsWith(prefix)
        ? this.tableName.slice(prefix.length)
        : this.tableName
      const rawCamel = toCamel(baseName)
      const apiName = rawCamel ? rawCamel.charAt(0).toLowerCase() + rawCamel.slice(1) : 'example'
      let viewPath = (this.form.path || ('generated/' + this.tableName)).trim().replace(/\\/g, '/')
      viewPath = viewPath.replace(/^.*\/src\/views\//, '').replace(/^(eladmin-web\/)?src\/views\//, '').replace(/^views\//, '').replace(/\/+$/, '')
      return {
        javaDir: `${moduleName}/src/main/java/${packPath}/{controller,service,repository,model,convert}/`,
        viewFile: `eladmin-web/src/views/${viewPath || 'generated'}/index.vue`,
        apiFile: `eladmin-web/src/api/${apiName}.js`,
        menuSql: `sql/${apiName}_menu.sql`
      }
    }
  },
  watch: {
    '$route.params.tableName'(val) {
      if (val && val !== this.tableName) {
        this.tableName = val
        this.loadAll()
      }
    }
  },
  created() {
    this.updateTableHeight()
    this.tableName = this.$route.params.tableName
    this.loadMeta()
    this.loadDicts()
    this.loadAll()
  },
  mounted() {
    window.addEventListener('resize', this.updateTableHeight)
  },
  beforeUnmount() {
    window.removeEventListener('resize', this.updateTableHeight)
  },
  methods: {
    updateTableHeight() {
      this.tableHeight = Math.max(320, document.documentElement.clientHeight - 280)
    },
    loadMeta() {
      getMeta().then(data => {
        if (data) {
          if (typeof data.generatorEnabled === 'boolean') {
            this.generatorEnabled = data.generatorEnabled
          }
          if (Array.isArray(data.modules)) {
            this.moduleOptions = data.modules
          }
        }
      }).catch(() => {})
    },
    loadDicts() {
      getDicts().then(data => {
        this.dicts = Array.isArray(data) ? data : []
      }).catch(() => {})
    },
    loadAll() {
      if (!this.tableName) {
        return
      }
      this.loadColumns()
      this.loadConfig()
    },
    loadColumns() {
      this.loading = true
      getColumns(this.tableName).then(data => {
        this.columns = data && Array.isArray(data.content) ? data.content : []
      }).catch(() => {
        this.columns = []
      }).finally(() => {
        this.loading = false
      })
    },
    loadConfig() {
      get(this.tableName).then(data => {
        if (data) {
          this.form = { ...data, cover: Boolean(data.cover) }
        }
      }).catch(() => {})
    },
    isAllChecked(field) {
      return this.columns.length > 0 && this.columns.every(col => Boolean(col[field]))
    },
    isIndeterminate(field) {
      const checkedCount = this.columns.filter(col => Boolean(col[field])).length
      return checkedCount > 0 && checkedCount < this.columns.length
    },
    toggleAll(field, checked) {
      this.columns.forEach(col => {
        col[field] = checked
      })
    },
    handleSaveCurrent() {
      if (this.activeName === 'column') {
        this.saveColumnConfig()
      } else {
        this.doSubmit()
      }
    },
    saveColumnConfig() {
      this.columnLoading = true
      save(this.columns).then(() => {
        this.$notify({ title: '字段配置保存成功', type: 'success', duration: 2500 })
      }).catch(() => {
        // 错误由响应拦截器提示
      }).finally(() => {
        this.columnLoading = false
      })
    },
    doSubmit() {
      this.$refs.form.validate(valid => {
        if (!valid) {
          return
        }
        this.configLoading = true
        update(this.form).then(res => {
          this.$notify({ title: '生成配置保存成功', type: 'success', duration: 2500 })
          this.form = { ...res, cover: Boolean(res.cover) }
        }).catch(() => {
          // 错误由响应拦截器提示
        }).finally(() => {
          this.configLoading = false
        })
      })
    },
    sync() {
      this.syncLoading = true
      sync([this.tableName]).then(() => {
        this.loadColumns()
        this.$notify({ title: '同步成功', type: 'success', duration: 2500 })
      }).catch(() => {
        // 错误由响应拦截器提示
      }).finally(() => {
        this.syncLoading = false
      })
    },
    toDownload() {
      this.downloadLoading = true
      download(this.tableName).then(data => {
        downloadFile(data, this.tableName, 'zip')
      }).catch(() => {
        // 错误由响应拦截器提示
      }).finally(() => {
        this.downloadLoading = false
      })
    },
    validateConfigForm() {
      return new Promise(resolve => {
        if (!this.$refs.form) {
          resolve(true)
          return
        }
        this.$refs.form.validate(valid => {
          resolve(valid)
        })
      })
    },
    async toGen() {
      const valid = await this.validateConfigForm()
      if (!valid) {
        this.activeName = 'config'
        this.$message.warning('请先完善「生成配置」中的必填项')
        return
      }
      if (this.form.cover) {
        try {
          await this.$confirm(
            '当前已开启「覆盖同名文件」，保存并生成将覆盖已存在的后端与前端代码，是否继续？',
            '覆盖确认',
            { confirmButtonText: '确定生成', cancelButtonText: '取消', type: 'warning' }
          )
        } catch (e) {
          return
        }
      }
      this.genLoading = true
      try {
        const savedConfig = await update(this.form)
        this.form = { ...savedConfig, cover: Boolean(savedConfig.cover) }
        await save(this.columns)
        await generate(this.tableName)
        this.$notify({ title: '保存并生成成功', type: 'success', duration: 2500 })
      } catch (e) {
        // 错误由响应拦截器提示
      } finally {
        this.genLoading = false
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.config-card {
  :deep(.el-card__body) {
    padding-top: 8px;
  }
}

.card-header-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}

.card-header-title {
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
}

.card-header-actions {
  display: inline-flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;

  :deep(.el-button) {
    margin-left: 0;
  }

  .action-link,
  .disabled-btn-wrap {
    display: inline-flex;
  }
}

.column-name-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;

  .pk-tag {
    height: 18px;
    line-height: 16px;
    padding: 0 4px;
    font-size: 10px;
  }
}

.config-tabs {
  margin-bottom: 0;

  :deep(.el-tabs__header) {
    margin-bottom: 16px;
  }

  .tab-label {
    display: inline-flex;
    align-items: center;
    gap: 5px;
  }

  .tab-count {
    font-size: 12px;
    color: #94a3b8;
    font-weight: 400;
  }

  .tab-badge {
    height: 18px;
    line-height: 16px;
    padding: 0 5px;
    font-size: 11px;
    margin-left: 2px;
  }
}

.gen-config-form {
  max-width: 980px;
  padding: 6px 4px 4px;
}

.config-hint {
  font-size: 12px;
  color: #94a3b8;
  line-height: 1.4;
  margin-top: 4px;
}

.cover-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.cover-hint {
  font-size: 12.5px;
  color: #94a3b8;
}

.output-preview-box {
  margin-top: 8px;
  padding: 12px 16px;
  background-color: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 6px;

  .preview-box-title {
    display: flex;
    align-items: center;
    gap: 6px;
    font-size: 13px;
    font-weight: 600;
    color: #334155;
    margin-bottom: 10px;
  }

  .preview-path-grid {
    display: flex;
    flex-direction: column;
    gap: 6px;
  }

  .preview-path-item {
    display: flex;
    align-items: baseline;
    gap: 10px;
    font-size: 12.5px;
    line-height: 1.5;

    .path-label {
      flex-shrink: 0;
      width: 78px;
      color: #64748b;
    }

    code {
      font-family: 'JetBrains Mono', Menlo, Monaco, Consolas, monospace;
      color: #1e293b;
      word-break: break-all;
    }
  }
}
</style>

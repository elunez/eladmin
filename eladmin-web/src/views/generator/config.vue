<template>
  <div class="app-container generator-config-page">
    <el-card class="box-card config-card" shadow="never">
      <div slot="header" class="card-header-bar">
        <div class="card-header-title">
          <i class="el-icon-s-grid title-icon" />
          <span class="title-text">代码生成配置</span>
          <el-tag size="small" effect="plain" class="table-name-tag">{{ tableName }}</el-tag>
        </div>
        <div class="card-header-actions">
          <el-tooltip effect="dark" content="数据库中表字段变动时同步" placement="top">
            <el-button
              :loading="syncLoading"
              icon="el-icon-refresh"
              size="small"
              type="info"
              plain
              @click="sync"
            >同步字段</el-button>
          </el-tooltip>
          <el-button
            :loading="activeName === 'column' ? columnLoading : configLoading"
            icon="el-icon-check"
            size="small"
            type="primary"
            plain
            @click="handleSaveCurrent"
          >{{ activeName === 'column' ? '保存字段' : '保存配置' }}</el-button>
          <el-button
            :loading="genLoading"
            icon="el-icon-s-promotion"
            size="small"
            type="primary"
            @click="toGen"
          >保存并生成</el-button>
        </div>
      </div>

      <el-tabs v-model="activeName" class="config-tabs">
        <!-- Tab 1: 字段配置 -->
        <el-tab-pane name="column">
          <span slot="label" class="tab-label">
            <i class="el-icon-tickets" />
            <span>字段配置</span>
            <span class="tab-count">({{ data.length }})</span>
          </span>
          <el-form size="small">
            <el-table v-loading="loading" :data="data" :max-height="tableHeight" size="small" style="width: 100%;">
              <el-table-column type="index" label="序号" width="72" />
              <el-table-column :show-overflow-tooltip="true" prop="columnName" min-width="120" label="字段名称" />
              <el-table-column :show-overflow-tooltip="true" prop="columnType" width="115" label="字段类型" />
              <el-table-column prop="remark" min-width="140" label="字段描述">
                <template slot-scope="scope">
                  <el-input v-model="data[scope.$index].remark" size="mini" placeholder="输入字段描述" />
                </template>
              </el-table-column>
              <el-table-column align="center" label="必填" width="60">
                <template slot-scope="scope">
                  <el-checkbox v-model="data[scope.$index].notNull" />
                </template>
              </el-table-column>
              <el-table-column align="center" label="列表" width="60">
                <template slot-scope="scope">
                  <el-checkbox v-model="data[scope.$index].listShow" />
                </template>
              </el-table-column>
              <el-table-column align="center" label="表单" width="60">
                <template slot-scope="scope">
                  <el-checkbox v-model="data[scope.$index].formShow" />
                </template>
              </el-table-column>
              <el-table-column min-width="120" label="表单类型">
                <template slot-scope="scope">
                  <el-select v-model="data[scope.$index].formType" filterable clearable size="mini" style="width: 100%;" placeholder="请选择">
                    <el-option label="文本框" value="Input" />
                    <el-option label="文本域" value="Textarea" />
                    <el-option label="单选框" value="Radio" />
                    <el-option label="下拉框" value="Select" />
                    <el-option label="日期框" value="Date" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column min-width="120" label="查询方式">
                <template slot-scope="scope">
                  <el-select v-model="data[scope.$index].queryType" filterable clearable size="mini" style="width: 100%;" placeholder="请选择">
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
                <template slot-scope="scope">
                  <el-select v-model="data[scope.$index].dateAnnotation" filterable clearable size="mini" style="width: 100%;" placeholder="请选择">
                    <el-option label="自动创建时间" value="CreationTimestamp" />
                    <el-option label="自动更新时间" value="UpdateTimestamp" />
                  </el-select>
                </template>
              </el-table-column>
              <el-table-column min-width="130" label="关联字典">
                <template slot-scope="scope">
                  <el-select v-model="data[scope.$index].dictName" filterable clearable size="mini" style="width: 100%;" placeholder="请选择">
                    <el-option v-for="item in dicts" :key="item.id" :label="item.remark === '' ? item.name : item.remark" :value="item.name" />
                  </el-select>
                </template>
              </el-table-column>
            </el-table>
          </el-form>
        </el-tab-pane>

        <!-- Tab 2: 生成配置 -->
        <el-tab-pane name="config">
          <span slot="label" class="tab-label">
            <i class="el-icon-setting" />
            <span>生成配置</span>
            <el-tag v-if="hasMissingGenConfig" size="mini" type="warning" effect="plain" class="tab-badge">待完善</el-tag>
          </span>
          <el-form ref="form" :model="form" :rules="rules" size="small" label-width="100px" class="gen-config-form">
            <el-row :gutter="28">
              <el-col :xs="24" :md="12">
                <el-form-item label="作者名称" prop="author">
                  <el-input v-model="form.author" placeholder="请输入作者名称" />
                  <div class="config-hint">类注释上的作者名称</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="模块名称" prop="moduleName">
                  <el-input v-model="form.moduleName" placeholder="请输入已存在的后端模块名" />
                  <div class="config-hint">模块的名称，请选择项目中已存在的模块</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="项目包名" prop="pack">
                  <el-input v-model="form.pack" placeholder="例如：vip.eladmin.modules.system" />
                  <div class="config-hint">项目包的名称，如：vip.eladmin</div>
                </el-form-item>
              </el-col>
              <el-col :xs="24" :md="12">
                <el-form-item label="接口名称" prop="apiAlias">
                  <el-input v-model="form.apiAlias" placeholder="请输入接口名称" />
                  <div class="config-hint">用于控制器与接口文档中的模块名称</div>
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
                      <el-radio-button label="true">是</el-radio-button>
                      <el-radio-button label="false">否</el-radio-button>
                    </el-radio-group>
                    <span class="cover-hint">谨防误操作，请慎重选择</span>
                  </div>
                </el-form-item>
              </el-col>
            </el-row>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script>
import crud from '@/mixins/crud'
import { update, get } from '@/api/generator/genConfig'
import { save, sync, generator } from '@/api/generator/generator'
import { getDicts } from '@/api/system/dict'
export default {
  name: 'GeneratorConfig',
  components: {},
  mixins: [crud],
  data() {
    return {
      activeName: 'column', tableName: '', tableHeight: 500, columnLoading: false, configLoading: false, dicts: [], syncLoading: false, genLoading: false,
      form: { id: null, tableName: '', author: '', pack: '', path: '', moduleName: '', cover: 'false', apiPath: '', prefix: '', apiAlias: null },
      rules: {
        author: [
          { required: true, message: '作者不能为空', trigger: 'blur' }
        ],
        pack: [
          { required: true, message: '包路径不能为空', trigger: 'blur' }
        ],
        moduleName: [
          { required: true, message: '模块名称不能为空', trigger: 'blur' }
        ],
        path: [
          { required: true, message: '前端路径不能为空', trigger: 'blur' }
        ],
        apiAlias: [
          { required: true, message: '接口名称不能为空', trigger: 'blur' }
        ],
        cover: [
          { required: true, message: '不能为空', trigger: 'blur' }
        ]
      }
    }
  },
  computed: {
    hasMissingGenConfig() {
      const f = this.form || {}
      return !f.author || !f.moduleName || !f.pack || !f.apiAlias || !f.path
    }
  },
  created() {
    this.updateTableHeight()
    this.tableName = this.$route.params.tableName
    this.$nextTick(() => {
      this.init()
      get(this.tableName).then(data => {
        this.form = data
        this.form.cover = this.form.cover.toString()
      })
      getDicts().then(data => {
        this.dicts = data
      })
    })
  },
  mounted() {
    window.addEventListener('resize', this.updateTableHeight)
  },
  beforeDestroy() {
    window.removeEventListener('resize', this.updateTableHeight)
  },
  methods: {
    updateTableHeight() {
      this.tableHeight = Math.max(320, document.documentElement.clientHeight - 280)
    },
    handleSaveCurrent() {
      if (this.activeName === 'column') {
        this.saveColumnConfig()
      } else {
        this.doSubmit()
      }
    },
    beforeInit() {
      this.url = 'api/generator/columns'
      const tableName = this.tableName
      this.params = { tableName }
      return true
    },
    saveColumnConfig() {
      this.columnLoading = true
      save(this.data).then(res => {
        this.notify('保存成功', 'success')
        this.columnLoading = false
      }).catch(err => {
        this.columnLoading = false
        console.log(err.response.data.message)
      })
    },
    doSubmit() {
      this.$refs['form'].validate((valid) => {
        if (valid) {
          this.configLoading = true
          update(this.form).then(res => {
            this.notify('保存成功', 'success')
            this.form = res
            this.form.cover = this.form.cover.toString()
            this.configLoading = false
          }).catch(err => {
            this.configLoading = false
            console.log(err.response.data.message)
          })
        }
      })
    },
    sync() {
      this.syncLoading = true
      sync([this.tableName]).then(() => {
        this.init()
        this.notify('同步成功', 'success')
        this.syncLoading = false
      }).then(() => {
        this.syncLoading = false
      })
    },
    toGen() {
      this.genLoading = true
      save(this.data).then(res => {
        this.notify('保存成功', 'success')
        // 生成代码
        generator(this.tableName, 0).then(data => {
          this.genLoading = false
          this.notify('生成成功', 'success')
        }).catch(err => {
          this.genLoading = false
          console.log(err.response.data.message)
        })
      }).catch(err => {
        this.genLoading = false
        console.log(err.response.data.message)
      })
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.config-card {
  ::v-deep .el-card__body {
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
  gap: 8px;
}

.config-tabs {
  margin-bottom: 0;

  ::v-deep .el-tabs__header {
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

::v-deep .input-with-select .el-input-group__prepend {
  background-color: #fff;
}
</style>

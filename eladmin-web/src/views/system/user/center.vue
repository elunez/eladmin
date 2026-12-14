<template>
  <div class="app-container center-container">
    <el-row :gutter="20">
      <el-col :xs="24" :sm="24" :md="9" :lg="7" :xl="6" style="margin-bottom: 12px">
        <el-card class="profile-card" shadow="never" :body-style="{ padding: '0' }">
          <div class="profile-hero">
            <div class="avatar-wrap" title="点击上传头像" @click="toggleShow">
              <img :src="user.avatarName ? baseApi + '/avatar/' + user.avatarName : Avatar" alt="用户头像" class="avatar">
              <div class="avatar-mask">
                <el-icon><Camera /></el-icon>
              </div>
            </div>
            <div class="profile-name">{{ user.nickName || user.username || '-' }}</div>
            <div class="profile-sub">
              <span>@{{ user.username || '-' }}</span>
              <el-tag v-if="user.dept && user.dept.name" size="small" effect="plain">{{ user.dept.name }}</el-tag>
            </div>
          </div>

          <ul class="user-info">
            <li>
              <span class="user-label"><svg-icon icon-class="login" /> 登录账号</span>
              <span class="user-right" :title="user.username || '-'">{{ user.username || '-' }}</span>
            </li>
            <li>
              <span class="user-label"><svg-icon icon-class="phone" /> 手机号码</span>
              <span class="user-right" :title="user.phone || '-'">{{ user.phone || '-' }}</span>
            </li>
            <li>
              <span class="user-label"><svg-icon icon-class="email" /> 绑定邮箱</span>
              <span class="user-right" :title="user.email || '-'">{{ user.email || '-' }}</span>
            </li>
            <li class="align-top-item">
              <span class="user-label"><el-icon class="info-icon"><Clock /></el-icon> 最近登录</span>
              <div class="user-right-stack" :title="latestLoginTitle">
                <div class="user-right">{{ latestLogin ? (latestLogin.createTime || '-') : '-' }}</div>
                <div v-if="latestLoginLocation" class="user-right-sub">{{ latestLoginLocation }}</div>
              </div>
            </li>
          </ul>
        </el-card>
      </el-col>

      <el-col :xs="24" :sm="24" :md="15" :lg="17" :xl="18">
        <el-card class="content-card" shadow="never">
          <el-tabs v-model="activeName" @tab-click="handleClick">
            <!-- 基本资料 -->
            <el-tab-pane label="基本资料" name="first">
              <div class="section-heading">
                <span class="section-bar" />
                <span class="section-title">基本资料</span>
              </div>

              <el-form
                ref="form"
                :model="form"
                :rules="rules"
                size="small"
                label-width="72px"
                class="profile-form"
              >
                <el-form-item label="昵称" prop="nickName">
                  <div class="form-field-row">
                    <el-input v-model="form.nickName" class="field-input" />
                    <span class="field-tip">用于系统内展示，不作为登录账号</span>
                  </div>
                </el-form-item>
                <el-form-item label="手机号" prop="phone">
                  <div class="form-field-row">
                    <el-input v-model="form.phone" class="field-input" />
                    <span class="field-tip">用于账号识别，不可与其他账号重复</span>
                  </div>
                </el-form-item>
                <el-form-item label="性别">
                  <el-radio-group v-model="form.gender">
                    <el-radio value="男">男</el-radio>
                    <el-radio value="女">女</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item>
                  <el-button :loading="saveLoading" size="small" type="primary" @click="doSubmit">保存资料</el-button>
                </el-form-item>
              </el-form>

              <div class="section-divider" />

              <div class="section-heading">
                <span class="section-bar" />
                <span class="section-title">账号安全</span>
              </div>

              <div class="security-list">
                <div class="security-item">
                  <div class="security-left">
                    <div class="security-icon">
                      <svg-icon icon-class="anq" />
                    </div>
                    <div class="security-info">
                      <div class="security-title">登录密码</div>
                      <div class="security-desc">
                        {{ pwdResetDate ? '上次修改：' + pwdResetDate + '，建议定期更换高强度密码' : '建议定期更换高强度密码，保障账号安全' }}
                      </div>
                    </div>
                  </div>
                  <el-button size="small" plain @click="$refs.pass.dialog = true">修改密码</el-button>
                </div>

                <div class="security-item">
                  <div class="security-left">
                    <div class="security-icon">
                      <svg-icon icon-class="email" />
                    </div>
                    <div class="security-info">
                      <div class="security-title">绑定邮箱</div>
                      <div class="security-desc">
                        {{ user.email ? '当前已绑定：' + user.email : '尚未绑定邮箱，建议绑定以便安全验证' }}
                      </div>
                    </div>
                  </div>
                  <el-button size="small" plain @click="$refs.email.dialog = true">修改邮箱</el-button>
                </div>
              </div>
            </el-tab-pane>

            <!-- 操作日志 -->
            <el-tab-pane label="操作日志" name="second">
              <el-table v-loading="loading" :data="data" size="small" style="width: 100%;">
                <el-table-column type="index" :index="getRowIndex" label="序号" width="60" align="center" />
                <el-table-column :show-overflow-tooltip="true" prop="description" min-width="120" label="行为" />
                <el-table-column :show-overflow-tooltip="true" prop="requestIp" width="130" label="IP" />
                <el-table-column :show-overflow-tooltip="true" prop="address" min-width="110" label="IP来源">
                  <template #default="scope">
                    {{ scope.row.address || '-' }}
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="120" label="浏览器" />
                <el-table-column prop="time" width="100" label="请求耗时" align="center">
                  <template #default="scope">
                    <el-tag v-if="scope.row.time <= 300" size="small">{{ scope.row.time }}ms</el-tag>
                    <el-tag v-else-if="scope.row.time <= 1000" size="small" type="warning">{{ scope.row.time }}ms</el-tag>
                    <el-tag v-else size="small" type="danger">{{ scope.row.time }}ms</el-tag>
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" width="166">
                  <template #header>
                    <div class="refresh-header" title="刷新操作日志" @click="init">
                      <span>创建日期</span>
                      <el-icon><Refresh /></el-icon>
                    </div>
                  </template>
                  <template #default="scope">
                    <span>{{ scope.row.createTime }}</span>
                  </template>
                </el-table-column>
              </el-table>
              <div class="pagination-wrap">
                <el-pagination
                  background
                  :total="total"
                  :current-page="page + 1"
                  :page-size="size"
                  :page-sizes="[10, 20, 50]"
                  layout="total, sizes, prev, pager, next"
                  @size-change="sizeChange"
                  @current-change="pageChange"
                />
              </div>
            </el-tab-pane>

            <!-- 登录日志 -->
            <el-tab-pane label="登录日志" name="third">
              <el-table v-loading="loginLogLoading" :data="loginLogList" size="small" style="width: 100%;">
                <el-table-column type="index" :index="getLoginLogRowIndex" label="序号" width="60" align="center" />
                <el-table-column prop="status" width="84" label="登录状态" align="center">
                  <template #default="scope">
                    <el-tag :type="scope.row.status ? 'success' : 'danger'" size="small" effect="plain">
                      {{ scope.row.status ? '成功' : '失败' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" prop="requestIp" width="128" label="登录IP" />
                <el-table-column :show-overflow-tooltip="true" prop="address" min-width="110" label="登录地点">
                  <template #default="scope">
                    {{ scope.row.address || '-' }}
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="115" label="浏览器" />
                <el-table-column :show-overflow-tooltip="true" prop="os" min-width="100" label="操作系统" />
                <el-table-column :show-overflow-tooltip="true" prop="msg" min-width="130" label="提示消息">
                  <template #default="scope">
                    {{ scope.row.msg || '-' }}
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" width="166">
                  <template #header>
                    <div class="refresh-header" title="刷新登录日志" @click="loadLoginLogs">
                      <span>登录时间</span>
                      <el-icon><Refresh /></el-icon>
                    </div>
                  </template>
                  <template #default="scope">
                    <span>{{ scope.row.createTime }}</span>
                  </template>
                </el-table-column>
              </el-table>
              <div class="pagination-wrap">
                <el-pagination
                  background
                  :total="loginLogTotal"
                  :current-page="loginLogPage + 1"
                  :page-size="loginLogSize"
                  :page-sizes="[10, 20, 50]"
                  layout="total, sizes, prev, pager, next"
                  @size-change="handleLoginLogSizeChange"
                  @current-change="handleLoginLogPageChange"
                />
              </div>
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </el-col>
    </el-row>

    <AvatarCropper
      v-model="show"
      :headers="headers"
      :url="updateAvatarApi"
      @crop-upload-success="cropUploadSuccess"
    />
    <updateEmail ref="email" :email="user.email" />
    <updatePass ref="pass" />
  </div>
</template>

<script>
import AvatarCropper from '@/components/AvatarCropper/index.vue'
import { useUserStore, useApiStore } from '@/store'
import updatePass from './center/updatePass.vue'
import updateEmail from './center/updateEmail.vue'
import { getToken } from '@/utils/auth'
import { isvalidPhone } from '@/utils/validate'
import { parseTime } from '@/utils/index'
import crud from '@/mixins/crud'
import { editUser } from '@/api/system/user'
import { getUserLoginLogs } from '@/api/monitor/loginLog'
import Avatar from '@/assets/images/avatar.png'

export default {
  name: 'Center',
  components: { updatePass, updateEmail, AvatarCropper },
  mixins: [crud],
  data() {
    const validPhone = (rule, value, callback) => {
      if (!value) {
        callback(new Error('请输入电话号码'))
      } else if (!isvalidPhone(value)) {
        callback(new Error('请输入正确的11位手机号码'))
      } else {
        callback()
      }
    }
    return {
      Avatar: Avatar,
      show: false,
      activeName: 'first',
      size: 10,
      loading: false,
      saveLoading: false,
      latestLogin: null,
      loginLogList: [],
      loginLogTotal: 0,
      loginLogPage: 0,
      loginLogSize: 10,
      loginLogLoading: false,
      headers: {
        'Authorization': getToken()
      },
      form: {
        id: '',
        nickName: '',
        gender: '',
        phone: ''
      },
      rules: {
        nickName: [
          { required: true, message: '请输入用户昵称', trigger: 'blur' },
          { min: 2, max: 20, message: '长度在 2 到 20 个字符', trigger: 'blur' }
        ],
        phone: [
          { required: true, trigger: 'blur', validator: validPhone }
        ]
      }
    }
  },
  computed: {
    user() {
      return useUserStore().user
    },
    updateAvatarApi() {
      return useApiStore().updateAvatarApi
    },
    baseApi() {
      return useApiStore().baseApi
    },
    latestLoginLocation() {
      if (!this.latestLogin) {
        return ''
      }
      return [this.latestLogin.requestIp, this.latestLogin.address].filter(Boolean).join(' · ')
    },
    latestLoginTitle() {
      if (!this.latestLogin) {
        return '-'
      }
      return [this.latestLogin.createTime, this.latestLoginLocation].filter(Boolean).join(' | ') || '-'
    },
    pwdResetDate() {
      const raw = this.user && this.user.pwdResetTime
      if (!raw) {
        return ''
      }
      if (typeof raw === 'string') {
        const match = raw.match(/^(\d{4}-\d{2}-\d{2})/)
        if (match) {
          return match[1]
        }
      }
      const formatted = parseTime(raw, '{y}-{m}-{d}')
      return formatted && formatted.indexOf('NaN') === -1 ? formatted : ''
    }
  },
  created() {
    this.syncFormFromUser(this.user)
    useUserStore().GetInfo().then(() => {
      this.syncFormFromUser(this.user)
    }).catch(() => {})
    this.loadLatestLogin()
  },
  methods: {
    syncFormFromUser(user) {
      if (!user) {
        return
      }
      this.form = {
        id: user.id || '',
        nickName: user.nickName || '',
        gender: user.gender || '',
        phone: user.phone || ''
      }
    },
    toggleShow() {
      this.show = !this.show
    },
    handleClick(tab) {
      const name = tab.paneName || tab.name
      if (name === 'second') {
        this.init()
      } else if (name === 'third') {
        this.loadLoginLogs()
      }
    },
    beforeInit() {
      this.url = 'api/logs/user'
      return true
    },
    loadLatestLogin() {
      getUserLoginLogs({ page: 0, size: 1, sort: 'id,desc' }).then(res => {
        const list = res.content || []
        this.latestLogin = list.length ? list[0] : null
      }).catch(() => {})
    },
    loadLoginLogs() {
      this.loginLogLoading = true
      getUserLoginLogs({
        page: this.loginLogPage,
        size: this.loginLogSize,
        sort: 'id,desc'
      }).then(res => {
        this.loginLogList = res.content || []
        this.loginLogTotal = res.totalElements || 0
        if (this.loginLogPage === 0 && this.loginLogList.length) {
          this.latestLogin = this.loginLogList[0]
        }
        this.loginLogLoading = false
      }).catch(() => {
        this.loginLogLoading = false
      })
    },
    handleLoginLogPageChange(val) {
      this.loginLogPage = val - 1
      this.loadLoginLogs()
    },
    handleLoginLogSizeChange(val) {
      this.loginLogSize = val
      this.loginLogPage = 0
      this.loadLoginLogs()
    },
    getLoginLogRowIndex(index) {
      return this.loginLogPage * this.loginLogSize + index + 1
    },
    cropUploadSuccess() {
      useUserStore().GetInfo().then(() => {
        this.syncFormFromUser(this.user)
      }).catch(() => {})
    },
    doSubmit() {
      if (this.$refs['form']) {
        this.$refs['form'].validate((valid) => {
          if (valid) {
            this.saveLoading = true
            editUser(this.form).then(() => {
              this.editSuccessNotify()
              useUserStore().GetInfo().then(() => {
                this.syncFormFromUser(this.user)
              }).catch(() => {})
              this.saveLoading = false
            }).catch(() => {
              this.saveLoading = false
            })
          }
        })
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.profile-card,
.content-card {
  border-radius: 8px;
}

.profile-hero {
  background: #f8fafc;
  padding: 30px 20px 22px;
  text-align: center;
  border-bottom: 1px solid #eef2f6;
}

.avatar-wrap {
  position: relative;
  width: 104px;
  height: 104px;
  margin: 0 auto 14px;
  border-radius: 50%;
  overflow: hidden;
  cursor: pointer;
  border: 3px solid #ffffff;
  box-shadow: 0 2px 10px rgba(15, 23, 42, 0.08);
  background-color: #f5f7fa;

  &:hover .avatar-mask {
    opacity: 1;
  }
}

.avatar {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-mask {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(15, 23, 42, 0.45);
  color: #ffffff;
  font-size: 22px;
  opacity: 0;
  transition: opacity 0.2s ease;
}

.profile-name {
  font-size: 17px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 1.4;
}

.profile-sub {
  margin-top: 6px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
  font-size: 13px;
  color: #6b7280;
}

.user-info {
  list-style: none;
  margin: 0;
  padding: 6px 20px 14px;
  font-size: 13px;

  li {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 12px;
    padding: 13px 0;
    border-bottom: 1px solid #f0f2f5;

    &:last-child {
      border-bottom: none;
    }
  }
}

.user-label {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  line-height: 20px;
  color: #909399;
  flex-shrink: 0;

  .info-icon {
    font-size: 14px;
  }
}

.align-top-item {
  align-items: flex-start !important;
}

.user-right-stack {
  min-width: 0;
  text-align: right;
}

.user-right {
  min-width: 0;
  line-height: 20px;
  color: #303133;
  text-align: right;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-right-sub {
  margin-top: 3px;
  font-size: 12px;
  color: #909399;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.section-heading {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 4px 0 18px;
}

.section-bar {
  width: 3px;
  height: 14px;
  border-radius: 2px;
  background-color: #409eff;
}

.section-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

.profile-form {
  margin-bottom: -8px;
}

.form-field-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px 12px;
}

.field-input {
  width: 280px;
  max-width: 100%;
}

.field-tip {
  font-size: 12px;
  color: #9ca3af;
  line-height: 1.4;
}

.section-divider {
  border-top: 1px solid #f0f2f5;
  margin: 22px 0;
}

.security-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.security-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
  border-radius: 8px;
  background: #f9fafc;
  border: 1px solid #eef2f6;
}

.security-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.security-icon {
  width: 38px;
  height: 38px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  background-color: #ecf5ff;
  color: #409eff;
  font-size: 18px;
  flex-shrink: 0;
}

.security-info {
  min-width: 0;
}

.security-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
  margin-bottom: 4px;
}

.security-desc {
  font-size: 12px;
  color: #6b7280;
  line-height: 1.4;
  word-break: break-all;
}

.refresh-header {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  padding: 14px 0 4px;
}

@media (max-width: 768px) {
  .security-item {
    flex-direction: column;
    align-items: flex-start;
  }
}
</style>

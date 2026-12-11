<template>
  <div class="app-container">
    <el-row :gutter="20">
      <el-col :xs="24" :sm="24" :md="9" :lg="8" :xl="7" style="margin-bottom: 12px">
        <el-card class="box-card" shadow="never">
          <div slot="header" class="clearfix">
            <span>个人信息</span>
          </div>
          <div>
            <div style="text-align: center">
              <div class="el-upload">
                <img :src="user.avatarName ? baseApi + '/avatar/' + user.avatarName : Avatar" title="点击上传头像" class="avatar" @click="toggleShow">
                <myUpload
                  v-model="show"
                  :headers="headers"
                  :url="updateAvatarApi"
                  @crop-upload-success="cropUploadSuccess"
                />
              </div>
            </div>
            <ul class="user-info">
              <li>
                <span class="user-label"><svg-icon icon-class="login" /> 登录账号</span>
                <span class="user-right" :title="user.username">{{ user.username }}</span>
              </li>
              <li>
                <span class="user-label"><svg-icon icon-class="user1" /> 用户昵称</span>
                <span class="user-right" :title="user.nickName">{{ user.nickName }}</span>
              </li>
              <li>
                <span class="user-label"><svg-icon icon-class="dept" /> 所属部门</span>
                <span class="user-right" :title="user.dept && user.dept.name">{{ user.dept ? user.dept.name : '' }}</span>
              </li>
              <li>
                <span class="user-label"><svg-icon icon-class="phone" /> 手机号码</span>
                <span class="user-right" :title="user.phone">{{ user.phone }}</span>
              </li>
              <li>
                <span class="user-label"><svg-icon icon-class="email" /> 用户邮箱</span>
                <span class="user-right" :title="user.email">{{ user.email }}</span>
              </li>
              <li>
                <span class="user-label"><svg-icon icon-class="anq" /> 安全设置</span>
                <span class="user-right user-security-links">
                  <a @click="$refs.pass.dialog = true">修改密码</a>
                  <a @click="$refs.email.dialog = true">修改邮箱</a>
                </span>
              </li>
            </ul>
          </div>
        </el-card>
      </el-col>
      <el-col :xs="24" :sm="24" :md="15" :lg="16" :xl="17">
        <!--    用户资料    -->
        <el-card class="box-card" shadow="never">
          <el-tabs v-model="activeName" @tab-click="handleClick">
            <el-tab-pane label="用户资料" name="first">
              <el-form ref="form" :model="form" :rules="rules" style="margin-top: 10px;" size="small" label-width="72px">
                <el-form-item label="昵称" prop="nickName">
                  <el-input v-model="form.nickName" style="width: 300px; max-width: 100%;" />
                  <span style="color: #9ca3af; margin-left: 10px;">用户昵称不作为登录使用</span>
                </el-form-item>
                <el-form-item label="手机号" prop="phone">
                  <el-input v-model="form.phone" style="width: 300px; max-width: 100%;" />
                  <span style="color: #9ca3af; margin-left: 10px;">手机号码不能重复</span>
                </el-form-item>
                <el-form-item label="性别">
                  <el-radio-group v-model="form.gender" style="width: 178px">
                    <el-radio label="男">男</el-radio>
                    <el-radio label="女">女</el-radio>
                  </el-radio-group>
                </el-form-item>
                <el-form-item label="">
                  <el-button :loading="saveLoading" size="small" type="primary" @click="doSubmit">保存配置</el-button>
                </el-form-item>
              </el-form>
            </el-tab-pane>
            <!--    操作日志    -->
            <el-tab-pane label="操作日志" name="second">
              <el-table v-loading="loading" :data="data" style="width: 100%;">
                <el-table-column type="index" :index="getRowIndex" label="序号" width="56" />
                <el-table-column :show-overflow-tooltip="true" prop="description" min-width="100" label="行为" />
                <el-table-column :show-overflow-tooltip="true" prop="requestIp" width="112" label="IP" />
                <el-table-column :show-overflow-tooltip="true" prop="address" min-width="76" label="IP来源" />
                <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="110" label="浏览器" />
                <el-table-column prop="time" width="88" label="请求耗时" align="center">
                  <template slot-scope="scope">
                    <el-tag v-if="scope.row.time <= 300" size="small">{{ scope.row.time }}ms</el-tag>
                    <el-tag v-else-if="scope.row.time <= 1000" size="small" type="warning">{{ scope.row.time }}ms</el-tag>
                    <el-tag v-else size="small" type="danger">{{ scope.row.time }}ms</el-tag>
                  </template>
                </el-table-column>
                <el-table-column
                  :show-overflow-tooltip="true"
                  width="162"
                >
                  <template slot="header">
                    <div style="display: inline-flex; align-items: center; gap: 6px; cursor: pointer" title="刷新操作日志" @click="init">
                      <span>创建日期</span>
                      <i class="el-icon-refresh" />
                    </div>
                  </template>
                  <template slot-scope="scope">
                    <span>{{ scope.row.createTime }}</span>
                  </template>
                </el-table-column>
              </el-table>
              <!--分页组件-->
              <div style="display: flex; justify-content: flex-end; padding: 14px 0 4px;">
                <el-pagination
                  background
                  :total="total"
                  :current-page="page + 1"
                  layout="total, sizes, prev, pager, next"
                  @size-change="sizeChange"
                  @current-change="pageChange"
                />
              </div>
            </el-tab-pane>
            <!--    登录日志    -->
            <el-tab-pane label="登录日志" name="third">
              <el-table v-loading="loginLogLoading" :data="loginLogList" style="width: 100%;">
                <el-table-column type="index" :index="getLoginLogRowIndex" label="序号" width="52" />
                <el-table-column prop="status" width="68" label="状态" align="center">
                  <template slot-scope="scope">
                    <el-tag :type="scope.row.status ? 'success' : 'danger'" size="small" effect="plain">
                      {{ scope.row.status ? '成功' : '失败' }}
                    </el-tag>
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" prop="requestIp" width="108" label="登录IP" />
                <el-table-column :show-overflow-tooltip="true" prop="address" min-width="72" label="地点">
                  <template slot-scope="scope">
                    {{ scope.row.address || '-' }}
                  </template>
                </el-table-column>
                <el-table-column :show-overflow-tooltip="true" prop="browser" min-width="92" label="浏览器" />
                <el-table-column :show-overflow-tooltip="true" prop="os" min-width="76" label="系统" />
                <el-table-column :show-overflow-tooltip="true" prop="msg" min-width="96" label="消息" />
                <el-table-column :show-overflow-tooltip="true" width="162">
                  <template slot="header">
                    <div style="display: inline-flex; align-items: center; gap: 6px; cursor: pointer" title="刷新登录日志" @click="loadLoginLogs">
                      <span>登录时间</span>
                      <i class="el-icon-refresh" />
                    </div>
                  </template>
                  <template slot-scope="scope">
                    <span>{{ scope.row.createTime }}</span>
                  </template>
                </el-table-column>
              </el-table>
              <!--分页组件-->
              <div style="display: flex; justify-content: flex-end; padding: 14px 0 4px;">
                <el-pagination
                  background
                  :total="loginLogTotal"
                  :current-page="loginLogPage + 1"
                  :page-size="loginLogSize"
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
    <updateEmail ref="email" :email="user.email" />
    <updatePass ref="pass" />
  </div>
</template>

<script>
import myUpload from 'vue-image-crop-upload'
import { mapGetters } from 'vuex'
import updatePass from './center/updatePass'
import updateEmail from './center/updateEmail'
import { getToken } from '@/utils/auth'
import store from '@/store'
import { isvalidPhone } from '@/utils/validate'
import crud from '@/mixins/crud'
import { editUser } from '@/api/system/user'
import { getUserLoginLogs } from '@/api/monitor/loginLog'
import Avatar from '@/assets/images/avatar.png'
export default {
  name: 'Center',
  components: { updatePass, updateEmail, myUpload },
  mixins: [crud],
  data() {
    // 自定义验证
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
      show: false,
      Avatar: Avatar,
      activeName: 'first',
      saveLoading: false,
      loginLogLoading: false,
      loginLogList: [],
      loginLogTotal: 0,
      loginLogPage: 0,
      loginLogSize: 10,
      form: {},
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
    ...mapGetters([
      'user',
      'updateAvatarApi',
      'baseApi'
    ]),
    headers() {
      return {
        Authorization: getToken()
      }
    }
  },
  created() {
    this.form = { id: this.user.id, nickName: this.user.nickName, gender: this.user.gender, phone: this.user.phone }
    store.dispatch('GetInfo').then(() => {})
  },
  methods: {
    toggleShow() {
      this.show = !this.show
    },
    handleClick(tab, event) {
      if (tab.name === 'second') {
        this.init()
      } else if (tab.name === 'third') {
        this.loadLoginLogs()
      }
    },
    beforeInit() {
      this.url = 'api/logs/user'
      return true
    },
    loadLoginLogs() {
      this.loginLogLoading = true
      getUserLoginLogs({
        page: this.loginLogPage,
        size: this.loginLogSize,
        sort: 'id,desc'
      }).then(res => {
        this.loginLogList = Array.isArray(res && res.content) ? res.content : []
        this.loginLogTotal = Number(res && res.totalElements) || 0
        this.loginLogLoading = false
      }).catch(() => {
        this.loginLogList = []
        this.loginLogTotal = 0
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
    cropUploadSuccess(jsonData, field) {
      store.dispatch('GetInfo').then(() => {})
    },
    doSubmit() {
      if (this.$refs['form']) {
        this.$refs['form'].validate((valid) => {
          if (valid) {
            this.saveLoading = true
            editUser(this.form).then(() => {
              this.editSuccessNotify()
              store.dispatch('GetInfo').then(() => {})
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
  .avatar {
    width: 104px;
    height: 104px;
    border-radius: 50%;
    object-fit: cover;
    border: 2px solid #ebeef5;
    cursor: pointer;
  }
  .user-info {
    padding-left: 0;
    margin: 16px 0 0;
    list-style: none;
    li {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      border-bottom: 1px solid #f0f2f5;
      padding: 11px 0;
      font-size: 13px;
    }
    .user-label {
      display: inline-flex;
      align-items: center;
      gap: 6px;
      color: #64748b;
      flex-shrink: 0;
    }
    .user-right {
      color: #1f2937;
      text-align: right;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
      a {
        color: var(--theme-color, #1677ff);
      }
    }
    .user-security-links {
      display: inline-flex;
      gap: 10px;
      flex-shrink: 0;
    }
  }
</style>

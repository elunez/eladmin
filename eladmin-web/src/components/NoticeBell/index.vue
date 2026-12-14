<template>
  <div class="notice-bell-wrapper">
    <el-popover
      v-model:visible="popoverVisible"
      placement="bottom-end"
      :width="360"
      trigger="click"
      popper-class="notice-popover"
      @show="handlePopoverShow"
    >
      <div class="notice-popover-header">
        <div class="notice-popover-tabs">
          <span
            class="notice-tab-btn"
            :class="{ active: popoverTab === 'unread' }"
            @click="switchPopoverTab('unread')"
          >
            未读{{ unreadCount > 0 ? ` (${unreadDisplay})` : '' }}
          </span>
          <span
            class="notice-tab-btn"
            :class="{ active: popoverTab === 'all' }"
            @click="switchPopoverTab('all')"
          >
            全部
          </span>
        </div>
        <el-button
          link
          type="primary"
          size="small"
          :disabled="unreadCount <= 0 || markAllLoading"
          @click="handleMarkAllRead"
        >
          全部已读
        </el-button>
      </div>

      <div v-loading="popoverLoading" class="notice-popover-list">
        <template v-if="popoverList.length > 0">
          <div
            v-for="item in popoverList"
            :key="item.id"
            class="notice-popover-item"
            :class="{ 'is-unread': !item.read }"
            @click="openNoticeDetail(item.id)"
          >
            <div class="notice-item-top">
              <div class="notice-item-title-wrap">
                <span v-if="!item.read" class="unread-dot" />
                <span class="notice-item-title">{{ item.title }}</span>
              </div>
              <el-tag :type="levelTagType(item.level)" size="small" effect="plain">
                {{ levelLabel(item.level) }}
              </el-tag>
            </div>
            <div class="notice-item-meta">
              <span class="notice-type-text">{{ typeLabel(item.type) }}</span>
              <span>{{ item.publishTime || '-' }}</span>
            </div>
          </div>
        </template>
        <div v-else class="notice-empty">
          <svg-icon icon-class="bell" class="empty-bell-icon" />
          <span>{{ popoverTab === 'unread' ? '暂无未读消息' : '暂无通知消息' }}</span>
        </div>
      </div>

      <div class="notice-popover-footer">
        <el-button link type="primary" size="small" @click="openDrawer">查看全部消息</el-button>
      </div>

      <template #reference>
        <div
          class="bell-trigger"
          :class="{ 'is-shaking': bellShaking }"
          title="消息中心"
        >
          <svg-icon icon-class="bell" class="nav-bell-icon" />
          <span v-if="unreadCount > 0" class="bell-badge">{{ unreadDisplay }}</span>
        </div>
      </template>
    </el-popover>

    <!-- 完整站内信抽屉 -->
    <el-drawer
      v-model="drawerVisible"
      title="消息中心"
      direction="rtl"
      size="720px"
      append-to-body
      class="notice-center-drawer"
    >
      <div class="drawer-body">
        <div class="drawer-toolbar">
          <div class="drawer-filters">
            <el-radio-group v-model="drawerReadFilter" size="small" @change="handleDrawerFilterChange">
              <el-radio-button value="all">全部</el-radio-button>
              <el-radio-button value="unread">仅未读</el-radio-button>
            </el-radio-group>
            <el-select
              v-model="drawerTypeFilter"
              clearable
              size="small"
              placeholder="消息类型"
              style="width: 112px;"
              @change="handleDrawerFilterChange"
            >
              <el-option label="通知" value="NOTICE" />
              <el-option label="公告" value="ANNOUNCEMENT" />
            </el-select>
          </div>
          <el-button
            size="small"
            type="primary"
            plain
            icon="Check"
            :loading="markAllLoading"
            :disabled="unreadCount <= 0"
            @click="handleMarkAllRead"
          >
            全部已读
          </el-button>
        </div>

        <el-table v-loading="drawerLoading" :data="drawerList" style="width: 100%;" @row-click="handleDrawerRowClick">
          <el-table-column type="index" :index="getDrawerRowIndex" label="序号" width="56" />
          <el-table-column :show-overflow-tooltip="true" prop="title" min-width="200" label="标题">
            <template #default="scope">
              <div class="drawer-title-cell">
                <span v-if="!scope.row.read" class="unread-dot" />
                <span class="drawer-title-text" :class="{ 'is-unread': !scope.row.read }">
                  {{ scope.row.title }}
                </span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="type" width="78" label="类型" align="center">
            <template #default="scope">
              <el-tag :type="scope.row.type === 'ANNOUNCEMENT' ? 'primary' : 'info'" size="small" effect="plain">
                {{ typeLabel(scope.row.type) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="level" width="78" label="级别" align="center">
            <template #default="scope">
              <el-tag :type="levelTagType(scope.row.level)" size="small" effect="plain">
                {{ levelLabel(scope.row.level) }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="read" width="76" label="状态" align="center">
            <template #default="scope">
              <el-tag :type="scope.row.read ? 'info' : 'warning'" size="small" effect="plain">
                {{ scope.row.read ? '已读' : '未读' }}
              </el-tag>
            </template>
          </el-table-column>
          <el-table-column :show-overflow-tooltip="true" prop="publishTime" width="162" label="发布时间" />
        </el-table>

        <div class="drawer-pagination">
          <el-pagination
            background
            :total="drawerTotal"
            :current-page="drawerPage + 1"
            :page-size="drawerSize"
            layout="total, sizes, prev, pager, next"
            @size-change="handleDrawerSizeChange"
            @current-change="handleDrawerPageChange"
          />
        </div>
      </div>
    </el-drawer>

    <!-- 消息详情弹窗（白名单清洗后富文本渲染） -->
    <el-dialog
      v-model="detailVisible"
      :title="detailData ? detailData.title : '通知详情'"
      width="680px"
      append-to-body
    >
      <div v-loading="detailLoading" class="notice-detail-box">
        <template v-if="detailData">
          <div class="notice-detail-meta">
            <el-tag :type="detailData.type === 'ANNOUNCEMENT' ? 'primary' : 'info'" size="small" effect="plain">
              {{ typeLabel(detailData.type) }}
            </el-tag>
            <el-tag :type="levelTagType(detailData.level)" size="small" effect="plain">
              {{ levelLabel(detailData.level) }}
            </el-tag>
            <span class="meta-item">发布人：{{ detailData.createBy || '系统' }}</span>
            <span class="meta-item">时间：{{ detailData.publishTime || '-' }}</span>
          </div>
          <div class="notice-detail-content notice-rich-content" v-html="sanitizeRichHtml(detailData.content)" />
        </template>
      </div>
      <template #footer>
        <div class="dialog-footer">
          <el-button type="primary" size="small" @click="detailVisible = false">关闭</el-button>
        </div>
      </template>
    </el-dialog>
  </div>
</template>

<script>
import { h } from 'vue'
import { useUserStore } from '@/store'
import SvgIcon from '@/components/SvgIcon/index.vue'
import { getToken } from '@/utils/auth'
import { sanitizeRichHtml } from '@/utils/sanitizeHtml'
import { getMyNoticeDetail, getMyNotices, getNoticeSocketTicket, getUnreadCount, markAllNoticeRead } from '@/api/system/notice'

const MAX_RECONNECT_ATTEMPTS = 5
const HEARTBEAT_INTERVAL_MS = 30000

export default {
  name: 'NoticeBell',
  data() {
    return {
      unreadCount: 0,
      popoverVisible: false,
      popoverTab: 'unread',
      popoverLoading: false,
      popoverList: [],
      drawerVisible: false,
      drawerLoading: false,
      drawerList: [],
      drawerTotal: 0,
      drawerPage: 0,
      drawerSize: 10,
      drawerReadFilter: 'all',
      drawerTypeFilter: '',
      markAllLoading: false,
      detailVisible: false,
      detailLoading: false,
      detailData: null,
      ws: null,
      connectionAttempt: 0,
      heartbeatTimer: null,
      reconnectTimer: null,
      reconnectAttempts: 0,
      destroyed: false,
      bellShaking: false,
      bellShakeTimer: null
    }
  },
  computed: {
    token() {
      return useUserStore().token
    },
    unreadDisplay() {
      return this.unreadCount > 99 ? '99+' : String(this.unreadCount)
    }
  },
  watch: {
    token(newToken) {
      this.cleanupWebSocket()
      if (newToken) {
        this.reconnectAttempts = 0
        this.refreshUnreadCount()
        this.connectWebSocket()
      } else {
        this.unreadCount = 0
      }
    }
  },
  mounted() {
    if (getToken()) {
      this.refreshUnreadCount()
      this.connectWebSocket()
    }
  },
  beforeUnmount() {
    this.destroyed = true
    if (this.bellShakeTimer) {
      clearTimeout(this.bellShakeTimer)
      this.bellShakeTimer = null
    }
    this.cleanupWebSocket()
  },
  methods: {
    sanitizeRichHtml,
    typeLabel(type) {
      return type === 'ANNOUNCEMENT' ? '公告' : '通知'
    },
    levelLabel(level) {
      if (level === 'URGENT') {
        return '紧急'
      }
      if (level === 'IMPORTANT') {
        return '重要'
      }
      return '普通'
    },
    levelTagType(level) {
      if (level === 'URGENT') {
        return 'danger'
      }
      if (level === 'IMPORTANT') {
        return 'warning'
      }
      return 'info'
    },
    refreshUnreadCount() {
      if (!getToken()) {
        return
      }
      getUnreadCount().then(res => {
        this.unreadCount = Number(res && res.count) || 0
      }).catch(() => {})
    },
    handlePopoverShow() {
      this.loadPopoverList()
    },
    switchPopoverTab(tab) {
      if (this.popoverTab === tab) {
        return
      }
      this.popoverTab = tab
      this.loadPopoverList()
    },
    loadPopoverList() {
      this.popoverLoading = true
      const params = {
        page: 0,
        size: 8,
        sort: 'publishTime,desc'
      }
      if (this.popoverTab === 'unread') {
        params.read = false
      }
      getMyNotices(params).then(res => {
        this.popoverList = Array.isArray(res && res.content) ? res.content : []
        this.popoverLoading = false
      }).catch(() => {
        this.popoverList = []
        this.popoverLoading = false
      })
    },
    openDrawer() {
      this.popoverVisible = false
      this.drawerVisible = true
      this.drawerPage = 0
      this.loadDrawerList()
    },
    handleDrawerFilterChange() {
      this.drawerPage = 0
      this.loadDrawerList()
    },
    loadDrawerList() {
      this.drawerLoading = true
      const params = {
        page: this.drawerPage,
        size: this.drawerSize,
        sort: 'publishTime,desc'
      }
      if (this.drawerReadFilter === 'unread') {
        params.read = false
      }
      if (this.drawerTypeFilter) {
        params.type = this.drawerTypeFilter
      }
      getMyNotices(params).then(res => {
        this.drawerList = Array.isArray(res && res.content) ? res.content : []
        this.drawerTotal = Number(res && res.totalElements) || 0
        this.drawerLoading = false
      }).catch(() => {
        this.drawerList = []
        this.drawerTotal = 0
        this.drawerLoading = false
      })
    },
    handleDrawerPageChange(val) {
      this.drawerPage = val - 1
      this.loadDrawerList()
    },
    handleDrawerSizeChange(val) {
      this.drawerSize = val
      this.drawerPage = 0
      this.loadDrawerList()
    },
    getDrawerRowIndex(index) {
      return this.drawerPage * this.drawerSize + index + 1
    },
    handleDrawerRowClick(row) {
      if (row && row.id) {
        this.openNoticeDetail(row.id)
      }
    },
    openNoticeDetail(id) {
      if (!id) {
        return
      }
      this.popoverVisible = false
      this.detailVisible = true
      this.detailLoading = true
      this.detailData = null
      getMyNoticeDetail(id).then(res => {
        this.detailData = res || null
        this.detailLoading = false
        this.refreshUnreadCount()
        if (this.drawerVisible) {
          this.loadDrawerList()
        }
      }).catch(() => {
        this.detailLoading = false
      })
    },
    handleMarkAllRead() {
      this.markAllLoading = true
      markAllNoticeRead().then(() => {
        this.markAllLoading = false
        this.unreadCount = 0
        this.$notify({
          title: '操作成功',
          message: '已将全部消息标记为已读',
          type: 'success',
          duration: 2000
        })
        if (this.popoverVisible) {
          this.loadPopoverList()
        }
        if (this.drawerVisible) {
          this.loadDrawerList()
        }
      }).catch(() => {
        this.markAllLoading = false
      })
    },
    resolveWsBaseUrl() {
      const configured = import.meta.env.VUE_APP_WS_API || import.meta.env.VITE_APP_WS_API
      if (configured && configured !== '/' && /^wss?:\/\//i.test(configured)) {
        return configured.replace(/\/+$/, '')
      }
      const api = new URL(import.meta.env.VUE_APP_BASE_API || import.meta.env.VITE_APP_BASE_API || '/', window.location.origin)
      api.protocol = api.protocol === 'https:' ? 'wss:' : 'ws:'
      return (api.origin + api.pathname).replace(/\/+$/, '')
    },
    async connectWebSocket() {
      const token = getToken()
      if (!token || this.destroyed || typeof WebSocket === 'undefined') {
        return
      }
      this.cleanupWebSocket()
      const attempt = this.connectionAttempt
      try {
        const { ticket } = await getNoticeSocketTicket()
        if (attempt !== this.connectionAttempt || token !== getToken()) {
          return
        }
        if (!ticket) {
          this.scheduleReconnect()
          return
        }
        const wsUrl = `${this.resolveWsBaseUrl()}/webSocket/notice?ticket=${encodeURIComponent(ticket)}`
        this.ws = new WebSocket(wsUrl)
      } catch (e) {
        const status = e && e.response && e.response.status
        if (attempt === this.connectionAttempt && status !== 401 && status !== 403) {
          this.scheduleReconnect()
        }
        return
      }
      this.ws.onopen = () => {
        this.reconnectAttempts = 0
        this.startHeartbeat()
      }
      this.ws.onmessage = event => {
        this.handleSocketMessage(event && event.data)
      }
      this.ws.onclose = event => {
        this.stopHeartbeat()
        if (!this.destroyed && event && event.code !== 1008 && getToken()) {
          this.scheduleReconnect()
        }
      }
      this.ws.onerror = () => {
        this.stopHeartbeat()
      }
    },
    startHeartbeat() {
      this.stopHeartbeat()
      this.heartbeatTimer = setInterval(() => {
        if (this.ws && this.ws.readyState === WebSocket.OPEN) {
          this.ws.send('ping')
        }
      }, HEARTBEAT_INTERVAL_MS)
    },
    stopHeartbeat() {
      if (this.heartbeatTimer) {
        clearInterval(this.heartbeatTimer)
        this.heartbeatTimer = null
      }
    },
    scheduleReconnect() {
      if (this.destroyed || this.reconnectAttempts >= MAX_RECONNECT_ATTEMPTS || !getToken()) {
        return
      }
      const delay = Math.min(30000, Math.pow(2, this.reconnectAttempts) * 2000)
      this.reconnectAttempts += 1
      this.reconnectTimer = setTimeout(() => {
        this.connectWebSocket()
      }, delay)
    },
    cleanupWebSocket() {
      this.connectionAttempt += 1
      this.stopHeartbeat()
      if (this.reconnectTimer) {
        clearTimeout(this.reconnectTimer)
        this.reconnectTimer = null
      }
      if (this.ws) {
        try {
          this.ws.onclose = null
          this.ws.close()
        } catch (ignored) {
          // 忽略关闭阶段连接状态异常
        }
        this.ws = null
      }
    },
    triggerBellShake() {
      if (this.bellShakeTimer) {
        clearTimeout(this.bellShakeTimer)
        this.bellShakeTimer = null
      }
      this.bellShaking = false
      this.$nextTick(() => {
        this.bellShaking = true
        this.bellShakeTimer = setTimeout(() => {
          this.bellShaking = false
          this.bellShakeTimer = null
        }, 900)
      })
    },
    handleSocketMessage(raw) {
      if (!raw) {
        return
      }
      let payload
      try {
        payload = JSON.parse(raw)
      } catch (e) {
        return
      }
      if (!payload || payload.msgType !== 'NOTICE') {
        return
      }
      this.refreshUnreadCount()
      if (this.popoverVisible) {
        this.loadPopoverList()
      }
      if (this.drawerVisible) {
        this.loadDrawerList()
      }
      const data = payload.data || {}
      if (data.action === 'PUBLISH') {
        this.triggerBellShake()
        const targetId = data.id
        const isUrgent = data.level === 'URGENT'
        const isImportant = data.level === 'IMPORTANT'
        const isAnnouncement = data.type === 'ANNOUNCEMENT'
        const iconToneClass = isUrgent
          ? 'is-urgent'
          : (isImportant ? 'is-important' : (isAnnouncement ? 'is-announcement' : 'is-normal'))
        const typeText = isAnnouncement ? '公告' : '通知'
        const prefixText = isUrgent
          ? `紧急${typeText}：`
          : (isImportant ? `重要${typeText}：` : `收到新${typeText}：`)
        const prefixToneClass = isUrgent ? 'is-urgent' : (isImportant ? 'is-important' : '')
        const titleText = data.title || payload.msg || '收到一条新消息'
        const vnode = h('div', { class: 'notice-push-bar' }, [
          h('div', { class: ['notice-push-icon', iconToneClass] }, [
            h(SvgIcon, {
              iconClass: 'bell',
              className: 'notice-push-icon-svg'
            })
          ]),
          h('div', {
            class: 'notice-push-text',
            title: `${prefixText}${titleText}`
          }, [
            h('span', { class: ['notice-push-prefix', prefixToneClass] }, prefixText),
            h('span', { class: 'notice-push-title' }, titleText)
          ]),
          h('span', { class: 'notice-push-action' }, '查看')
        ])
        const notifyInstance = this.$notify({
          title: '',
          message: vnode,
          position: 'top-right',
          customClass: 'notice-push-notify',
          duration: 4000,
          onClick: () => {
            if (notifyInstance && notifyInstance.close) {
              notifyInstance.close()
            }
            if (targetId) {
              this.openNoticeDetail(targetId)
            }
          }
        })
      }
    }
  }
}
</script>

<style lang="scss" scoped>
.notice-bell-wrapper {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 0 !important;
}

.bell-trigger {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  cursor: pointer;

  .nav-bell-icon {
    width: 16px !important;
    height: 17px !important;
    font-size: 16px !important;
    vertical-align: 0;
  }

  &.is-shaking .nav-bell-icon {
    transform-origin: top center;
    animation: noticeBellShake 0.8s ease-in-out;
  }

  .bell-badge {
    position: absolute;
    top: 2px;
    right: 2px;
    min-width: 16px;
    height: 16px;
    padding: 0 4px;
    border-radius: 8px;
    background: #ef4444;
    color: #ffffff;
    font-size: 10px;
    font-weight: 600;
    line-height: 16px;
    text-align: center;
    box-shadow: 0 0 0 1.5px #ffffff;
    pointer-events: none;
  }
}

.notice-popover-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 2px 4px 10px;
  border-bottom: 1px solid #f0f2f5;
}

.notice-popover-tabs {
  display: inline-flex;
  align-items: center;
  gap: 14px;
}

.notice-tab-btn {
  font-size: 13px;
  color: #64748b;
  cursor: pointer;
  font-weight: 500;
  transition: color 0.15s ease;

  &.active,
  &:hover {
    color: var(--theme-color, #1677ff);
  }
}

.notice-popover-list {
  max-height: 320px;
  overflow-y: auto;
  padding: 4px 0;
}

.notice-popover-item {
  padding: 10px 8px;
  border-radius: 6px;
  cursor: pointer;
  transition: background-color 0.15s ease;

  &:hover {
    background-color: #f5f9ff;
  }

  &.is-unread .notice-item-title {
    font-weight: 600;
    color: #1f2937;
  }
}

@keyframes noticeBellShake {
  0%,
  100% {
    transform: rotate(0deg);
  }
  18% {
    transform: rotate(14deg);
  }
  36% {
    transform: rotate(-12deg);
  }
  54% {
    transform: rotate(8deg);
  }
  72% {
    transform: rotate(-5deg);
  }
  86% {
    transform: rotate(2deg);
  }
}

.notice-item-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.notice-item-title-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
  flex: 1;
}

.unread-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--theme-color, #1677ff);
  flex-shrink: 0;
}

.notice-item-title {
  font-size: 13px;
  color: #374151;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.notice-item-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 5px;
  font-size: 12px;
  color: #94a3b8;
}

.notice-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 6px;
  padding: 36px 0;
  color: #94a3b8;
  font-size: 13px;

  .empty-bell-icon {
    width: 26px;
    height: 26px;
    font-size: 26px;
    color: #cbd5e1;
  }
}

.notice-popover-footer {
  padding-top: 8px;
  border-top: 1px solid #f0f2f5;
  text-align: center;
}

.drawer-body {
  padding: 14px 24px 20px;
}

.drawer-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  gap: 12px;
}

.drawer-filters {
  display: flex;
  align-items: center;
  gap: 10px;
}

.drawer-title-cell {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  cursor: pointer;

  .drawer-title-text {
    color: #374151;

    &.is-unread {
      font-weight: 600;
      color: var(--theme-color, #1677ff);
    }
  }
}

.drawer-pagination {
  display: flex;
  justify-content: flex-end;
  padding-top: 14px;
}

.notice-detail-box {
  min-height: 80px;
}

.notice-detail-meta {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px 12px;
  padding-bottom: 12px;
  border-bottom: 1px solid #f0f2f5;

  .meta-item {
    font-size: 12.5px;
    color: #64748b;
  }
}

.notice-detail-content {
  margin-top: 14px;
}

.notice-rich-content {
  font-size: 14px;
  line-height: 1.75;
  color: #1f2937;
  word-break: break-word;

  :deep(p) {
    margin: 0 0 10px;
    &:last-child {
      margin-bottom: 0;
    }
  }

  :deep(h1),
  :deep(h2),
  :deep(h3),
  :deep(h4) {
    margin: 14px 0 8px;
    font-weight: 600;
    color: #111827;
    line-height: 1.4;
  }

  :deep(ul),
  :deep(ol) {
    margin: 6px 0 10px;
    padding-left: 22px;
  }

  :deep(blockquote) {
    margin: 10px 0;
    padding: 8px 14px;
    border-left: 3px solid var(--theme-color, #1677ff);
    background: #f8fafc;
    color: #475569;
    border-radius: 0 6px 6px 0;
  }

  :deep(pre) {
    margin: 10px 0;
    padding: 12px 14px;
    background: #f8fafc;
    border: 1px solid #e2e8f0;
    border-radius: 6px;
    overflow-x: auto;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 13px;
  }

  :deep(code) {
    padding: 2px 5px;
    background: #f1f5f9;
    border-radius: 4px;
    font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
    font-size: 12.5px;
  }

  :deep(pre code) {
    padding: 0;
    background: transparent;
  }

  :deep(table) {
    width: 100%;
    border-collapse: collapse;
    margin: 10px 0;
    font-size: 13px;
  }

  :deep(th),
  :deep(td) {
    border: 1px solid #e2e8f0;
    padding: 6px 10px;
    text-align: left;
  }

  :deep(th) {
    background: #f8fafc;
    font-weight: 600;
  }

  :deep(img) {
    max-width: 100%;
    height: auto;
    border-radius: 6px;
    display: inline-block;
    margin: 4px 0;
  }

  :deep(a) {
    color: var(--theme-color, #1677ff);
    text-decoration: underline;
  }
}
</style>

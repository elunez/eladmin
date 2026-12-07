<template>
  <div v-loading="initialLoading" element-loading-text="正在采集缓存监控数据..." class="app-container monitor-page">
    <div v-if="show" class="monitor-shell">
      <!-- 顶部 Redis 实例概览与采样控制条 -->
      <section class="monitor-panel host-bar">
        <div class="host-identity">
          <span class="live-dot" :class="{ 'is-active': isAutoPolling }" />
          <div class="host-primary">
            <div class="host-title-row">
              <span class="host-os">Redis {{ serverInfo.version || '-' }}</span>
              <span class="host-chip">{{ modeLabel }}</span>
              <span class="host-chip">{{ roleLabel }}</span>
              <span v-if="serverInfo.port" class="host-chip">端口 {{ serverInfo.port }}</span>
            </div>
            <div class="host-meta-row">
              <span class="meta-item">
                <span class="meta-label">运行</span>
                <span class="meta-val tabular">{{ serverInfo.uptime || '-' }}</span>
              </span>
              <span class="meta-item">
                <span class="meta-label">AOF</span>
                <span class="meta-val">{{ serverInfo.aofEnabled ? '已开启' : '未开启' }}</span>
              </span>
              <span class="meta-item">
                <span class="meta-label">最近 RDB</span>
                <span class="meta-val">{{ rdbStatusLabel }}</span>
              </span>
              <span class="meta-item">
                <span class="meta-label">淘汰策略</span>
                <span class="meta-val mono">{{ memoryInfo.policy || '-' }}</span>
              </span>
            </div>
          </div>
        </div>

        <div class="host-controls">
          <span class="update-time tabular">更新于 {{ data.time || '--:--:--' }}</span>
          <el-select
            v-model="pollInterval"
            size="mini"
            class="interval-select"
            @change="handleIntervalChange"
          >
            <el-option :value="3000" label="每 3 秒" />
            <el-option :value="5000" label="每 5 秒" />
            <el-option :value="10000" label="每 10 秒" />
            <el-option :value="0" label="仅手动" />
          </el-select>
          <el-button
            v-if="pollInterval > 0"
            size="mini"
            plain
            :icon="paused ? 'el-icon-video-play' : 'el-icon-video-pause'"
            @click="togglePause"
          >
            {{ paused ? '继续' : '暂停' }}
          </el-button>
          <el-button
            size="mini"
            type="primary"
            plain
            :loading="refreshing"
            icon="el-icon-refresh"
            @click="handleManualRefresh"
          >
            刷新
          </el-button>
        </div>
      </section>

      <!-- 核心四指标健康带 -->
      <el-row :gutter="14" class="kpi-row">
        <!-- 内存占用 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">Redis 内存</span>
              <span class="health-badge" :class="memoryHealth.cls">{{ memoryHealth.label }}</span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">{{ memoryInfo.used || '-' }}</div>
                <div class="kpi-sub tabular text-ellipsis">
                  峰值 {{ memoryInfo.peak || '-' }} · 上限 {{ memoryInfo.max || '未限制' }}
                </div>
              </div>
              <el-progress
                type="circle"
                :percentage="memoryUsageRate"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="memoryHealth.color"
              />
            </div>
            <div class="kpi-foot tabular">
              <span>RSS {{ memoryInfo.rss || '-' }}</span>
              <span>碎片率 {{ formatDecimal(memoryInfo.fragmentationRatio) }}</span>
            </div>
          </div>
        </el-col>

        <!-- 瞬时吞吐 QPS -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">瞬时吞吐 (QPS)</span>
              <span class="health-badge is-ok">实时</span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">
                  {{ formatCount(statsInfo.instantaneousOpsPerSec) }}<span class="kpi-unit">ops/s</span>
                </div>
                <div class="kpi-sub tabular">累计命令 {{ formatCount(statsInfo.totalCommandsProcessed) }}</div>
              </div>
            </div>
            <div class="kpi-foot tabular">
              <span>入网 {{ formatDecimal(statsInfo.inputKbps) }} KB/s</span>
              <span>出网 {{ formatDecimal(statsInfo.outputKbps) }} KB/s</span>
            </div>
          </div>
        </el-col>

        <!-- 缓存命中率 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">缓存命中率</span>
              <span class="health-badge" :class="hitRateHealth.cls">{{ hitRateHealth.label }}</span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">
                  {{ hasHitStats ? formatPercent(hitRate) : '--' }}<span v-if="hasHitStats" class="kpi-unit">%</span>
                </div>
                <div class="kpi-sub tabular text-ellipsis">
                  命中 {{ formatCount(statsInfo.keyspaceHits) }} / 未命中 {{ formatCount(statsInfo.keyspaceMisses) }}
                </div>
              </div>
              <el-progress
                type="circle"
                :percentage="hasHitStats ? hitRate : 0"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="hitRateHealth.color"
              />
            </div>
            <div class="kpi-foot tabular">
              <span>已过期 {{ formatCount(statsInfo.expiredKeys) }}</span>
              <span>已淘汰 {{ formatCount(statsInfo.evictedKeys) }}</span>
            </div>
          </div>
        </el-col>

        <!-- 连接与键规模 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">当前库 Key 总数</span>
              <span class="health-badge" :class="(statsInfo.blockedClients || 0) > 0 ? 'is-warn' : 'is-ok'">
                {{ (statsInfo.blockedClients || 0) > 0 ? `阻塞 ${statsInfo.blockedClients}` : '连接正常' }}
              </span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">
                  {{ formatCount(statsInfo.dbSize) }}<span class="kpi-unit">Keys</span>
                </div>
                <div class="kpi-sub tabular">
                  连接 {{ statsInfo.connectedClients || 0 }} / {{ statsInfo.maxClients || '-' }}
                </div>
              </div>
            </div>
            <div class="kpi-foot tabular">
              <span>阻塞客户端 {{ statsInfo.blockedClients || 0 }}</span>
              <span>累计连接 {{ formatCount(statsInfo.totalConnectionsReceived) }}</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 双栏实时趋势图：QPS 与 内存 -->
      <el-row :gutter="14" class="section-row">
        <el-col :xs="24" :lg="12">
          <div class="monitor-panel chart-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">实时 QPS 趋势</span>
                <span class="panel-desc">最近 {{ historyTimestamps.length }} 次采样</span>
              </div>
              <span class="panel-kpi tabular" :style="{ color: themeColor }">
                {{ formatCount(statsInfo.instantaneousOpsPerSec) }} ops/s
              </span>
            </div>
            <v-chart class="monitor-chart" :options="qpsChartOptions" autoresize />
          </div>
        </el-col>

        <el-col :xs="24" :lg="12">
          <div class="monitor-panel chart-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">Redis 内存占用趋势</span>
                <span class="panel-desc">单位 MB</span>
              </div>
              <span class="panel-kpi tabular" :style="{ color: '#0d9488' }">
                {{ memoryInfo.used || '-' }}
              </span>
            </div>
            <v-chart class="monitor-chart" :options="memoryChartOptions" autoresize />
          </div>
        </el-col>
      </el-row>

      <!-- 底部深度诊断：高频命令统计 & 数据库 Keyspace 分布 -->
      <el-row :gutter="14" class="section-row">
        <el-col :xs="24" :lg="12">
          <div class="monitor-panel detail-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">高频命令统计</span>
                <span class="panel-desc">Top {{ commandStats.length }} 调用次数与均耗</span>
              </div>
            </div>
            <v-chart
              v-if="commandStats.length > 0"
              class="command-chart"
              :options="commandChartOptions"
              autoresize
            />
            <div v-else class="empty-hint">暂无命令统计数据</div>
          </div>
        </el-col>

        <el-col :xs="24" :lg="12">
          <div class="monitor-panel detail-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">数据库键空间 (Keyspace)</span>
                <span class="panel-desc">共 {{ keyspaces.length }} 个非空逻辑库</span>
              </div>
            </div>
            <el-table :data="keyspaces" size="small" class="ks-table" empty-text="当前 Redis 无键值数据">
              <el-table-column prop="db" label="逻辑库" width="84">
                <template slot-scope="scope">
                  <span class="mono">{{ scope.row.db }}</span>
                </template>
              </el-table-column>
              <el-table-column label="Key 总数" min-width="96">
                <template slot-scope="scope">
                  <span class="tabular">{{ formatCount(scope.row.keys) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="带过期键" min-width="96">
                <template slot-scope="scope">
                  <span class="tabular">{{ formatCount(scope.row.expires) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="过期占比" width="90">
                <template slot-scope="scope">
                  <span class="tabular">{{ calcExpireRatio(scope.row) }}</span>
                </template>
              </el-table-column>
              <el-table-column label="平均 TTL" min-width="110">
                <template slot-scope="scope">
                  <span class="tabular nowrap">{{ formatTtl(scope.row.avgTtlMs) }}</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 首次采集失败兜底 -->
    <div v-else-if="loadError" class="monitor-panel error-state">
      <i class="el-icon-warning-outline error-icon" />
      <div class="error-title">缓存监控数据采集失败</div>
      <div class="error-desc">{{ loadError }}</div>
      <el-button size="small" type="primary" plain icon="el-icon-refresh" @click="handleManualRefresh">
        重新采集
      </el-button>
    </div>
  </div>
</template>

<script>
import ECharts from 'vue-echarts'
import 'echarts/lib/chart/line'
import 'echarts/lib/chart/bar'
import 'echarts/lib/component/tooltip'
import 'echarts/lib/component/grid'
import { initData } from '@/api/data'

const MAX_POINTS = 30

function hexToRgba(hex, alpha) {
  if (!hex || typeof hex !== 'string') return `rgba(22, 119, 255, ${alpha})`
  const clean = hex.trim().replace('#', '')
  if (clean.length !== 6) return `rgba(22, 119, 255, ${alpha})`
  const r = parseInt(clean.slice(0, 2), 16)
  const g = parseInt(clean.slice(2, 4), 16)
  const b = parseInt(clean.slice(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

/**
 * Redis 缓存状态实时监控页（展示内存、命令统计与命中率趋势）
 */
export default {
  name: 'CacheMonitor',
  components: {
    'v-chart': ECharts
  },
  data() {
    return {
      url: 'api/monitor/redis',
      show: false,
      initialLoading: true,
      refreshing: false,
      loadError: '',
      paused: false,
      isActive: true,
      pollInterval: 3000,
      pollTimer: null,
      data: {},
      historyTimestamps: [],
      qpsSeries: [],
      memoryMbSeries: [],
      themeColor: '#1677ff'
    }
  },
  computed: {
    storeTheme() {
      return this.$store.state.settings.theme
    },
    serverInfo() {
      return this.data.server || {}
    },
    memoryInfo() {
      return this.data.memory || {}
    },
    statsInfo() {
      return this.data.stats || {}
    },
    keyspaces() {
      return Array.isArray(this.data.keyspaces) ? this.data.keyspaces : []
    },
    commandStats() {
      return Array.isArray(this.data.commandStats) ? this.data.commandStats : []
    },
    isAutoPolling() {
      return this.isActive && this.pollInterval > 0 && !this.paused
    },
    modeLabel() {
      const modeMap = {
        standalone: '单机模式',
        cluster: '集群模式',
        sentinel: '哨兵模式'
      }
      return modeMap[this.serverInfo.mode] || this.serverInfo.mode || '单机模式'
    },
    roleLabel() {
      const roleMap = {
        master: '主节点',
        slave: '从节点'
      }
      return roleMap[this.serverInfo.role] || this.serverInfo.role || '主节点'
    },
    rdbStatusLabel() {
      if (this.serverInfo.rdbLastStatus === 'ok') return '正常'
      return this.serverInfo.rdbLastStatus || '-'
    },
    memoryUsageRate() {
      return this.clampPercent(this.memoryInfo.usageRate)
    },
    memoryHealth() {
      const pct = this.memoryUsageRate
      if (pct >= 80) return { label: '告警', cls: 'is-danger', color: '#ef4444' }
      if (pct >= 60) return { label: '偏高', cls: 'is-warn', color: '#f59e0b' }
      return { label: '正常', cls: 'is-ok', color: this.themeColor || '#1677ff' }
    },
    hasHitStats() {
      return ((this.statsInfo.keyspaceHits || 0) + (this.statsInfo.keyspaceMisses || 0)) > 0
    },
    hitRate() {
      return this.clampPercent(this.statsInfo.hitRate)
    },
    hitRateHealth() {
      if (!this.hasHitStats) return { label: '暂无数据', cls: 'is-muted', color: '#cbd5e1' }
      const pct = this.hitRate
      if (pct >= 80) return { label: '良好', cls: 'is-ok', color: '#10b981' }
      if (pct >= 60) return { label: '一般', cls: 'is-warn', color: '#f59e0b' }
      return { label: '偏低', cls: 'is-danger', color: '#ef4444' }
    },
    qpsChartOptions() {
      const primary = this.themeColor || '#1677ff'
      return this.buildLineOption('QPS', 'ops/s', this.qpsSeries, primary)
    },
    memoryChartOptions() {
      return this.buildLineOption('已用内存', 'MB', this.memoryMbSeries, '#0d9488')
    },
    commandChartOptions() {
      const primary = this.themeColor || '#1677ff'
      const reversed = [...this.commandStats].reverse()
      const labels = reversed.map(item => item.name)
      const values = reversed.map(item => ({
        value: item.calls,
        usecPerCall: item.usecPerCall
      }))
      return {
        animationDuration: 300,
        tooltip: {
          trigger: 'axis',
          axisPointer: { type: 'shadow' },
          backgroundColor: 'rgba(15, 23, 42, 0.92)',
          borderWidth: 0,
          textStyle: { color: '#f8fafc', fontSize: 12 },
          formatter(params) {
            if (!Array.isArray(params) || params.length === 0) return ''
            const item = params[0]
            const usec = item.data && item.data.usecPerCall !== undefined ? item.data.usecPerCall : 0
            return `<div style="margin-bottom:4px;font-weight:600">${item.name}</div>` +
              `<div style="font-variant-numeric:tabular-nums">调用次数：<strong>${Number(item.value).toLocaleString()}</strong></div>` +
              `<div style="font-variant-numeric:tabular-nums">平均耗时：<strong>${usec} μs</strong></div>`
          }
        },
        grid: {
          top: 8,
          right: 28,
          bottom: 18,
          left: 88
        },
        xAxis: {
          type: 'value',
          axisLine: { show: false },
          axisTick: { show: false },
          splitLine: { lineStyle: { color: '#f1f5f9', type: 'dashed' }},
          axisLabel: { color: '#94a3b8', fontSize: 11 }
        },
        yAxis: {
          type: 'category',
          data: labels,
          axisLine: { lineStyle: { color: '#e2e8f0' }},
          axisTick: { show: false },
          axisLabel: {
            color: '#334155',
            fontSize: 12,
            fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace'
          }
        },
        series: [{
          name: '调用次数',
          type: 'bar',
          barMaxWidth: 14,
          data: values,
          itemStyle: {
            color: primary,
            borderRadius: [0, 4, 4, 0]
          }
        }]
      }
    }
  },
  watch: {
    storeTheme: {
      handler(val) {
        this.themeColor = val || this.readCssThemeColor()
      },
      immediate: true
    }
  },
  created() {
    this.themeColor = this.storeTheme || this.readCssThemeColor()
    this.fetchRedis()
  },
  mounted() {
    document.addEventListener('visibilitychange', this.handleVisibilityChange)
  },
  activated() {
    this.isActive = true
    this.scheduleNextPoll(true)
  },
  deactivated() {
    this.isActive = false
    this.clearPollTimer()
  },
  beforeDestroy() {
    this.isActive = false
    this.clearPollTimer()
    document.removeEventListener('visibilitychange', this.handleVisibilityChange)
  },
  methods: {
    readCssThemeColor() {
      if (typeof window === 'undefined') return '#1677ff'
      const cssVar = getComputedStyle(document.documentElement).getPropertyValue('--theme-color')
      return (cssVar && cssVar.trim()) || '#1677ff'
    },
    buildLineOption(seriesName, unit, dataArr, color) {
      return {
        animationDuration: 300,
        tooltip: {
          trigger: 'axis',
          backgroundColor: 'rgba(15, 23, 42, 0.92)',
          borderWidth: 0,
          textStyle: { color: '#f8fafc', fontSize: 12 },
          formatter(params) {
            if (!Array.isArray(params) || params.length === 0) return ''
            const item = params[0]
            return `<div style="margin-bottom:4px;color:#94a3b8">${item.axisValue}</div>` +
              `<div style="display:flex;align-items:center;justify-content:space-between;gap:14px;">` +
              `<span>${item.marker}${item.seriesName}</span>` +
              `<strong style="font-variant-numeric:tabular-nums">${item.value} ${unit}</strong>` +
              `</div>`
          }
        },
        grid: {
          top: 24,
          right: 30,
          bottom: 24,
          left: 52
        },
        xAxis: {
          type: 'category',
          boundaryGap: false,
          data: this.historyTimestamps,
          axisLine: { lineStyle: { color: '#e2e8f0' }},
          axisTick: { show: false },
          axisLabel: { color: '#94a3b8', fontSize: 11 }
        },
        yAxis: {
          type: 'value',
          min: 0,
          axisLine: { show: false },
          axisTick: { show: false },
          splitLine: { lineStyle: { color: '#f1f5f9', type: 'dashed' }},
          axisLabel: { color: '#94a3b8', fontSize: 11 }
        },
        series: [{
          name: seriesName,
          type: 'line',
          smooth: 0.35,
          showSymbol: this.historyTimestamps.length <= 2,
          symbolSize: 5,
          data: dataArr,
          lineStyle: { width: 2, color },
          itemStyle: { color },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: hexToRgba(color, 0.22) },
                { offset: 1, color: hexToRgba(color, 0.02) }
              ]
            }
          }
        }]
      }
    },
    fetchRedis() {
      if (this.refreshing) return
      this.clearPollTimer()
      this.refreshing = true
      initData(this.url, {}).then(res => {
        if (!res || !res.server) {
          throw new Error('接口返回数据为空，请检查 Redis 与后端服务状态')
        }
        this.data = res
        this.show = true
        this.loadError = ''
        this.appendHistory(res)
      }).catch(err => {
        if (!this.show) {
          this.loadError = (err && err.message) ? err.message : '无法获取缓存监控数据，请检查后端服务'
        }
      }).finally(() => {
        this.initialLoading = false
        this.refreshing = false
        this.scheduleNextPoll(false)
      })
    },
    appendHistory(res) {
      const label = res.time || ''
      if (this.historyTimestamps.length >= MAX_POINTS) {
        this.historyTimestamps.shift()
        this.qpsSeries.shift()
        this.memoryMbSeries.shift()
      }
      this.historyTimestamps.push(label)
      this.qpsSeries.push(Number((res.stats && res.stats.instantaneousOpsPerSec) || 0))
      this.memoryMbSeries.push(Number((res.memory && res.memory.usedMb) || 0))
    },
    scheduleNextPoll(immediate) {
      this.clearPollTimer()
      if (!this.isAutoPolling || document.hidden) return
      if (immediate) {
        this.fetchRedis()
        return
      }
      this.pollTimer = window.setTimeout(() => {
        this.fetchRedis()
      }, this.pollInterval)
    },
    clearPollTimer() {
      if (this.pollTimer) {
        clearTimeout(this.pollTimer)
        this.pollTimer = null
      }
    },
    handleManualRefresh() {
      this.fetchRedis()
    },
    togglePause() {
      this.paused = !this.paused
      if (this.paused) {
        this.clearPollTimer()
      } else {
        this.fetchRedis()
      }
    },
    handleIntervalChange(val) {
      if (val === 0) {
        this.clearPollTimer()
      } else {
        this.paused = false
        this.scheduleNextPoll(false)
      }
    },
    handleVisibilityChange() {
      if (document.hidden) {
        this.clearPollTimer()
      } else if (this.isAutoPolling) {
        this.fetchRedis()
      }
    },
    clampPercent(val) {
      const num = parseFloat(val)
      if (Number.isNaN(num) || !Number.isFinite(num)) return 0
      return Math.max(0, Math.min(100, num))
    },
    formatPercent(val) {
      return this.clampPercent(val).toFixed(1)
    },
    formatDecimal(val) {
      const num = parseFloat(val)
      if (Number.isNaN(num) || !Number.isFinite(num)) return '0.00'
      return num.toFixed(2)
    },
    formatCount(val) {
      const num = Number(val)
      if (Number.isNaN(num) || !Number.isFinite(num)) return '0'
      return num.toLocaleString()
    },
    calcExpireRatio(row) {
      const keys = Number(row.keys || 0)
      const expires = Number(row.expires || 0)
      if (keys <= 0) return '0.0%'
      return `${(expires * 100 / keys).toFixed(1)}%`
    },
    formatTtl(ms) {
      const val = Number(ms || 0)
      if (val <= 0) return '永久 / 无'
      const sec = Math.floor(val / 1000)
      if (sec < 60) return `${sec} 秒`
      if (sec < 3600) return `${Math.floor(sec / 60)} 分钟`
      if (sec < 86400) return `${(sec / 3600).toFixed(1)} 小时`
      return `${(sec / 86400).toFixed(1)} 天`
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.monitor-page {
  min-height: 460px;
}

.monitor-shell {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.monitor-panel {
  background: #ffffff;
  border: 1px solid #e5e7eb;
  border-radius: 8px;
}

.tabular {
  font-variant-numeric: tabular-nums;
}

.nowrap {
  white-space: nowrap;
}

.mono {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 12px;
}

.text-ellipsis {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.host-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px 16px;
  padding: 14px 18px;
}

.host-identity {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  min-width: 0;
  flex: 1;
}

.live-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  margin-top: 6px;
  flex-shrink: 0;
  background: #94a3b8;

  &.is-active {
    background: #10b981;
    box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.16);
  }
}

.host-primary {
  min-width: 0;
}

.host-title-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 6px;
}

.host-os {
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
}

.host-chip {
  font-size: 11.5px;
  color: #475569;
  background: #f1f5f9;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  padding: 1px 6px;
  line-height: 18px;
}

.host-meta-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px 18px;
  font-size: 12.5px;
}

.meta-item {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.meta-label {
  color: #94a3b8;
}

.meta-val {
  color: #334155;
  font-weight: 500;
}

.host-controls {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.update-time {
  font-size: 12px;
  color: #94a3b8;
  margin-right: 4px;
}

.interval-select {
  width: 92px;
}

.kpi-row,
.section-row {
  margin-bottom: -14px;

  ::v-deep .el-col {
    margin-bottom: 14px;
  }
}

.kpi-card {
  padding: 16px 18px 13px;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.kpi-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.kpi-title {
  font-size: 13.5px;
  font-weight: 500;
  color: #475569;
}

.health-badge {
  font-size: 11.5px;
  font-weight: 500;
  padding: 1px 8px;
  border-radius: 10px;
  line-height: 18px;

  &.is-ok {
    color: #059669;
    background: #ecfdf5;
  }

  &.is-warn {
    color: #d97706;
    background: #fffbeb;
  }

  &.is-danger {
    color: #dc2626;
    background: #fef2f2;
  }

  &.is-muted {
    color: #64748b;
    background: #f1f5f9;
  }
}

.kpi-body {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 62px;
}

.kpi-main {
  min-width: 0;
  flex: 1;
}

.kpi-value {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.15;
  color: #0f172a;
  letter-spacing: -0.5px;
}

.kpi-unit {
  font-size: 13px;
  font-weight: 500;
  color: #64748b;
  margin-left: 4px;
}

.kpi-sub {
  margin-top: 6px;
  font-size: 12.5px;
  color: #64748b;
}

.kpi-foot {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid #f1f5f9;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  font-size: 12px;
  color: #64748b;
  white-space: nowrap;
  overflow: hidden;
}

.chart-card,
.detail-card {
  padding: 16px 18px;
  height: 100%;
}

.panel-header {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
  margin-bottom: 12px;
}

.panel-title {
  font-size: 14.5px;
  font-weight: 600;
  color: #0f172a;
}

.panel-desc {
  margin-left: 8px;
  font-size: 12px;
  color: #94a3b8;
}

.panel-kpi {
  font-size: 15px;
  font-weight: 600;
}

.monitor-chart {
  width: 100% !important;
  height: 245px !important;
}

.command-chart {
  width: 100% !important;
  height: 245px !important;
}

.ks-table {
  width: 100%;

  &::before {
    display: none;
  }
}

.empty-hint {
  padding: 28px 16px;
  text-align: center;
  font-size: 13px;
  color: #64748b;
  background: #f8fafc;
  border-radius: 6px;
}

.error-state {
  padding: 48px 20px;
  text-align: center;
}

.error-icon {
  font-size: 36px;
  color: #f59e0b;
}

.error-title {
  margin-top: 10px;
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
}

.error-desc {
  margin: 6px 0 16px;
  font-size: 13px;
  color: #64748b;
}
</style>

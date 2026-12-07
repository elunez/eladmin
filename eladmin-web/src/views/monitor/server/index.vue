<template>
  <div v-loading="initialLoading" element-loading-text="正在采集服务监控数据..." class="app-container monitor-page">
    <div v-if="show" class="monitor-shell">
      <!-- 顶部主机概览与采样控制条 -->
      <section class="monitor-panel host-bar">
        <div class="host-identity">
          <span class="live-dot" :class="{ 'is-active': isAutoPolling }" />
          <div class="host-primary">
            <div class="host-title-row">
              <span class="host-os">{{ sysInfo.os || '未知系统' }}</span>
              <span v-if="sysInfo.arch" class="host-chip">{{ sysInfo.arch }}</span>
            </div>
            <div class="host-meta-row">
              <span class="meta-item">
                <span class="meta-label">IP</span>
                <span class="meta-val tabular">{{ sysInfo.ip || '-' }}</span>
              </span>
              <span class="meta-item">
                <span class="meta-label">应用运行</span>
                <span class="meta-val tabular">{{ sysInfo.day || '-' }}</span>
              </span>
              <span v-if="sysInfo.osUptime" class="meta-item">
                <span class="meta-label">宿主机运行</span>
                <span class="meta-val tabular">{{ sysInfo.osUptime }}</span>
              </span>
              <span v-if="formattedLoadAverage" class="meta-item">
                <span class="meta-label">负载 (1/5/15m)</span>
                <span class="meta-val tabular">{{ formattedLoadAverage }}</span>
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
        <!-- CPU -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">CPU 使用率</span>
              <span class="health-badge" :class="healthLevel(cpuPercent).cls">
                {{ healthLevel(cpuPercent).label }}
              </span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">{{ formatPercent(cpuPercent) }}<span class="kpi-unit">%</span></div>
                <el-tooltip placement="top" :disabled="!cpuInfo.name">
                  <div slot="content" class="tip-lines">
                    <div>{{ cpuInfo.name }}</div>
                    <div v-if="cpuInfo.package">{{ cpuInfo.package }}</div>
                    <div v-if="cpuInfo.core">{{ cpuInfo.core }}</div>
                    <div v-if="cpuInfo.logic">{{ cpuInfo.logic }}</div>
                  </div>
                  <div class="kpi-sub text-ellipsis">
                    {{ cpuInfo.coreNumber || 0 }} 物理核 / {{ cpuInfo.logicNumber ? `${cpuInfo.logicNumber} 逻辑核` : (cpuInfo.logic || '-') }}
                  </div>
                </el-tooltip>
              </div>
              <el-progress
                type="circle"
                :percentage="cpuPercent"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="healthColor(cpuPercent)"
              />
            </div>
            <div class="kpi-foot tabular">
              <template v-if="hasCpuBreakdown">
                <span>用户 {{ formatPercent(cpuInfo.user) }}%</span>
                <span>内核 {{ formatPercent(cpuInfo.sys) }}%</span>
                <span>IO {{ formatPercent(cpuInfo.iowait) }}%</span>
              </template>
              <template v-else>
                <span>空闲 {{ formatPercent(cpuInfo.idle) }}%</span>
                <span class="text-ellipsis">{{ cpuInfo.name || '-' }}</span>
              </template>
            </div>
          </div>
        </el-col>

        <!-- 系统内存 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">系统内存</span>
              <span class="health-badge" :class="healthLevel(memoryPercent).cls">
                {{ healthLevel(memoryPercent).label }}
              </span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">{{ formatPercent(memoryPercent) }}<span class="kpi-unit">%</span></div>
                <div class="kpi-sub tabular">{{ memoryInfo.used || '-' }} / {{ memoryInfo.total || '-' }}</div>
              </div>
              <el-progress
                type="circle"
                :percentage="memoryPercent"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="healthColor(memoryPercent)"
              />
            </div>
            <div class="kpi-foot tabular">
              <span>可用 {{ memoryInfo.available || '-' }}</span>
              <span>交换区 {{ formatPercent(swapPercent) }}% ({{ swapInfo.used || '0' }})</span>
            </div>
          </div>
        </el-col>

        <!-- JVM 堆内存 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">JVM 堆内存</span>
              <span v-if="hasJvm" class="health-badge" :class="healthLevel(jvmHeapPercent).cls">
                {{ healthLevel(jvmHeapPercent).label }}
              </span>
              <span v-else class="health-badge is-muted">待重启后端</span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">
                  {{ hasJvm ? formatPercent(jvmHeapPercent) : '--' }}<span v-if="hasJvm" class="kpi-unit">%</span>
                </div>
                <div class="kpi-sub tabular">
                  {{ hasJvm ? `${jvmInfo.heapUsed} / ${jvmInfo.heapMax}` : '重启后端后展示 JVM 指标' }}
                </div>
              </div>
              <el-progress
                type="circle"
                :percentage="hasJvm ? jvmHeapPercent : 0"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="hasJvm ? healthColor(jvmHeapPercent) : '#cbd5e1'"
              />
            </div>
            <div class="kpi-foot tabular">
              <template v-if="hasJvm">
                <span>已分配 {{ jvmInfo.heapTotal }}</span>
                <span>非堆 {{ jvmInfo.nonHeapUsed }}</span>
              </template>
              <template v-else>
                <span>交换区 {{ swapInfo.used || '-' }} / {{ swapInfo.total || '-' }}</span>
              </template>
            </div>
          </div>
        </el-col>

        <!-- 磁盘总量 -->
        <el-col :xs="24" :sm="12" :lg="6">
          <div class="monitor-panel kpi-card">
            <div class="kpi-head">
              <span class="kpi-title">磁盘使用率</span>
              <span class="health-badge" :class="healthLevel(diskPercent).cls">
                {{ healthLevel(diskPercent).label }}
              </span>
            </div>
            <div class="kpi-body">
              <div class="kpi-main">
                <div class="kpi-value tabular">{{ formatPercent(diskPercent) }}<span class="kpi-unit">%</span></div>
                <div class="kpi-sub tabular">{{ diskInfo.used || '-' }} / {{ diskInfo.total || '-' }}</div>
              </div>
              <el-progress
                type="circle"
                :percentage="diskPercent"
                :width="62"
                :stroke-width="6"
                :show-text="false"
                :color="healthColor(diskPercent)"
              />
            </div>
            <div class="kpi-foot tabular">
              <span>剩余 {{ diskInfo.available || '-' }}</span>
              <span>{{ diskPartitions.length }} 个分区</span>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 双栏实时趋势图 -->
      <el-row :gutter="14" class="section-row">
        <el-col :xs="24" :lg="12">
          <div class="monitor-panel chart-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">CPU 实时趋势</span>
                <span class="panel-desc">最近 {{ historyTimestamps.length }} 次采样</span>
              </div>
              <span class="panel-kpi tabular" :style="{ color: healthColor(cpuPercent) }">
                {{ formatPercent(cpuPercent) }}%
              </span>
            </div>
            <v-chart class="monitor-chart" :options="cpuChartOptions" autoresize />
          </div>
        </el-col>

        <el-col :xs="24" :lg="12">
          <div class="monitor-panel chart-card">
            <div class="panel-header">
              <div>
                <span class="panel-title">内存与 JVM 堆趋势</span>
                <span class="panel-desc">宿主机内存 vs JVM 堆上限占比</span>
              </div>
              <span class="panel-kpi tabular" :style="{ color: healthColor(memoryPercent) }">
                {{ formatPercent(memoryPercent) }}%
              </span>
            </div>
            <v-chart class="monitor-chart" :options="memoryChartOptions" autoresize />
          </div>
        </el-col>
      </el-row>

      <!-- 底部深度诊断区：JVM 详情 & 磁盘分区明细 -->
      <el-row :gutter="14" class="section-row">
        <el-col :xs="24" :lg="12">
          <div class="monitor-panel detail-card">
            <div class="panel-header">
              <span class="panel-title">JVM 运行时与线程 / GC</span>
              <span v-if="hasJvm" class="panel-desc tabular">JDK {{ jvmInfo.version }}</span>
            </div>

            <div v-if="hasJvm" class="jvm-body">
              <div class="mini-stat-grid">
                <div class="mini-stat">
                  <div class="mini-stat-label"><span>线程数</span></div>
                  <div class="mini-stat-val tabular">{{ jvmInfo.threadCount }}</div>
                  <div class="mini-stat-sub tabular">
                    守护 {{ jvmInfo.daemonThreadCount }} · 峰值 {{ jvmInfo.peakThreadCount }}
                  </div>
                </div>

                <div class="mini-stat">
                  <div class="mini-stat-label"><span>垃圾回收 (GC)</span></div>
                  <div class="mini-stat-val tabular">{{ jvmInfo.gcCount }}<span class="mini-stat-unit">次</span></div>
                  <div class="mini-stat-sub tabular">累计耗时 {{ jvmInfo.gcTimeMs }} ms</div>
                </div>

                <div class="mini-stat">
                  <div class="mini-stat-label"><span>非堆内存</span></div>
                  <div class="mini-stat-val tabular">{{ jvmInfo.nonHeapUsed }}</div>
                  <div class="mini-stat-sub tabular">分配 {{ jvmInfo.nonHeapCommitted }} / {{ jvmInfo.nonHeapMax }}</div>
                </div>
              </div>

              <div v-if="jvmInfo.gcDetails && jvmInfo.gcDetails.length" class="gc-pills">
                <div v-for="gc in jvmInfo.gcDetails" :key="gc.name" class="gc-pill tabular">
                  <span class="gc-name">{{ gc.name }}</span>
                  <span class="gc-val">{{ gc.count }} 次 / {{ gc.timeMs }} ms</span>
                </div>
              </div>

              <div class="kv-grid">
                <div class="kv-item">
                  <span class="kv-key">虚拟机</span>
                  <el-tooltip :content="jvmInfo.name" placement="top">
                    <span class="kv-val text-ellipsis">{{ jvmInfo.name || '-' }}</span>
                  </el-tooltip>
                </div>
                <div class="kv-item">
                  <span class="kv-key">启动时间</span>
                  <span class="kv-val tabular">{{ jvmInfo.startTime || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="kv-key">堆分配/上限</span>
                  <span class="kv-val tabular">{{ jvmInfo.heapTotal || '-' }} / {{ jvmInfo.heapMax || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="kv-key">堆剩余可用</span>
                  <span class="kv-val tabular">{{ jvmInfo.heapFree || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="kv-key">JVM 运行</span>
                  <span class="kv-val tabular">{{ jvmInfo.uptime || '-' }}</span>
                </div>
                <div class="kv-item">
                  <span class="kv-key">Swap 交换区</span>
                  <span class="kv-val tabular">{{ swapInfo.used || '-' }} / {{ swapInfo.total || '-' }}</span>
                </div>
              </div>
            </div>

            <div v-else class="empty-hint">
              当前后端接口暂未返回 JVM 监控字段，重启新版后端服务后即可查看堆内存、线程与 GC 统计。
            </div>
          </div>
        </el-col>

        <el-col :xs="24" :lg="12">
          <div class="monitor-panel detail-card">
            <div class="panel-header">
              <span class="panel-title">磁盘分区明细</span>
              <span class="panel-desc tabular">总容量 {{ diskInfo.total || '-' }} · 已用 {{ diskInfo.used || '-' }}</span>
            </div>

            <el-table :data="diskPartitions" size="small" class="disk-table">
              <el-table-column prop="mount" label="挂载点" min-width="84" show-overflow-tooltip>
                <template slot-scope="scope">
                  <span class="mono">{{ scope.row.mount }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="type" label="类型" width="66" show-overflow-tooltip />
              <el-table-column label="已用 / 总量" min-width="156">
                <template slot-scope="scope">
                  <span class="tabular nowrap">{{ scope.row.used }} / {{ scope.row.total }}</span>
                </template>
              </el-table-column>
              <el-table-column prop="available" label="可用" width="88">
                <template slot-scope="scope">
                  <span class="tabular nowrap">{{ scope.row.available }}</span>
                </template>
              </el-table-column>
              <el-table-column label="使用率" width="124">
                <template slot-scope="scope">
                  <div class="disk-bar-cell">
                    <el-progress
                      :percentage="toNumber(scope.row.usageRate)"
                      :stroke-width="6"
                      :show-text="false"
                      :color="healthColor(toNumber(scope.row.usageRate))"
                      class="disk-bar"
                    />
                    <span class="disk-pct tabular">{{ formatPercent(scope.row.usageRate) }}%</span>
                  </div>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-col>
      </el-row>
    </div>

    <!-- 首次加载失败时的明确兜底提示 -->
    <div v-else-if="loadError" class="monitor-panel error-state">
      <i class="el-icon-warning-outline error-icon" />
      <div class="error-title">服务监控数据采集失败</div>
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
import 'echarts/lib/component/tooltip'
import 'echarts/lib/component/legend'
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
 * 服务器硬件与 JVM 实时监控页（支持定时轮询、暂停与主题自适应折线图）
 */
export default {
  name: 'ServerMonitor',
  components: {
    'v-chart': ECharts
  },
  data() {
    return {
      url: 'api/monitor',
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
      cpuTotalSeries: [],
      cpuUserSeries: [],
      cpuSysSeries: [],
      memorySeries: [],
      jvmHeapSeries: [],
      themeColor: '#1677ff'
    }
  },
  computed: {
    storeTheme() {
      return this.$store.state.settings.theme
    },
    sysInfo() {
      return this.data.sys || {}
    },
    cpuInfo() {
      return this.data.cpu || {}
    },
    memoryInfo() {
      return this.data.memory || {}
    },
    swapInfo() {
      return this.data.swap || {}
    },
    diskInfo() {
      return this.data.disk || {}
    },
    jvmInfo() {
      return this.data.jvm || null
    },
    hasJvm() {
      return !!(this.jvmInfo && this.jvmInfo.heapMax)
    },
    hasCpuBreakdown() {
      return this.cpuInfo.user !== undefined && this.cpuInfo.sys !== undefined
    },
    cpuPercent() {
      return this.toNumber(this.cpuInfo.used)
    },
    memoryPercent() {
      return this.toNumber(this.memoryInfo.usageRate)
    },
    swapPercent() {
      return this.toNumber(this.swapInfo.usageRate)
    },
    diskPercent() {
      return this.toNumber(this.diskInfo.usageRate)
    },
    jvmHeapPercent() {
      return this.hasJvm ? this.toNumber(this.jvmInfo.heapUsageRate) : 0
    },
    isAutoPolling() {
      return this.pollInterval > 0 && !this.paused && this.isActive
    },
    formattedLoadAverage() {
      const arr = this.cpuInfo.loadAverage
      if (!Array.isArray(arr) || arr.length === 0) return ''
      const valid = arr.filter(v => typeof v === 'number' && v >= 0)
      if (valid.length === 0) return ''
      return valid.map(v => v.toFixed(2)).join(' / ')
    },
    diskPartitions() {
      if (Array.isArray(this.data.disks) && this.data.disks.length > 0) {
        return this.data.disks
      }
      if (this.diskInfo && this.diskInfo.total) {
        return [{
          mount: '/',
          type: '-',
          used: this.diskInfo.used,
          total: this.diskInfo.total,
          available: this.diskInfo.available,
          usageRate: this.diskInfo.usageRate
        }]
      }
      return []
    },
    cpuChartOptions() {
      const primary = this.themeColor || '#1677ff'
      const series = [
        {
          name: '总使用率',
          type: 'line',
          smooth: 0.35,
          showSymbol: this.historyTimestamps.length <= 2,
          symbolSize: 5,
          data: this.cpuTotalSeries,
          lineStyle: { width: 2, color: primary },
          itemStyle: { color: primary },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: hexToRgba(primary, 0.24) },
                { offset: 1, color: hexToRgba(primary, 0.02) }
              ]
            }
          }
        }
      ]
      if (this.hasCpuBreakdown) {
        series.push(
          {
            name: '用户态',
            type: 'line',
            smooth: 0.35,
            showSymbol: false,
            data: this.cpuUserSeries,
            lineStyle: { width: 1.5, type: 'dashed', color: '#0d9488' },
            itemStyle: { color: '#0d9488' }
          },
          {
            name: '内核态',
            type: 'line',
            smooth: 0.35,
            showSymbol: false,
            data: this.cpuSysSeries,
            lineStyle: { width: 1.5, type: 'dotted', color: '#f59e0b' },
            itemStyle: { color: '#f59e0b' }
          }
        )
      }
      return this.buildTrendOption(series)
    },
    memoryChartOptions() {
      const primary = this.themeColor || '#1677ff'
      const series = [
        {
          name: '系统内存',
          type: 'line',
          smooth: 0.35,
          showSymbol: this.historyTimestamps.length <= 2,
          symbolSize: 5,
          data: this.memorySeries,
          lineStyle: { width: 2, color: primary },
          itemStyle: { color: primary },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: hexToRgba(primary, 0.22) },
                { offset: 1, color: hexToRgba(primary, 0.02) }
              ]
            }
          }
        }
      ]
      if (this.hasJvm) {
        series.push({
          name: 'JVM 堆内存',
          type: 'line',
          smooth: 0.35,
          showSymbol: this.historyTimestamps.length <= 2,
          symbolSize: 5,
          data: this.jvmHeapSeries,
          lineStyle: { width: 2, color: '#0d9488' },
          itemStyle: { color: '#0d9488' },
          areaStyle: {
            color: {
              type: 'linear',
              x: 0,
              y: 0,
              x2: 0,
              y2: 1,
              colorStops: [
                { offset: 0, color: 'rgba(13, 148, 136, 0.16)' },
                { offset: 1, color: 'rgba(13, 148, 136, 0.01)' }
              ]
            }
          }
        })
      }
      return this.buildTrendOption(series)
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
    this.fetchMonitor()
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
    buildTrendOption(series) {
      return {
        animationDuration: 300,
        tooltip: {
          trigger: 'axis',
          backgroundColor: 'rgba(15, 23, 42, 0.92)',
          borderWidth: 0,
          textStyle: { color: '#f8fafc', fontSize: 12 },
          formatter(params) {
            if (!Array.isArray(params) || params.length === 0) return ''
            const lines = [`<div style="margin-bottom:4px;color:#94a3b8">${params[0].axisValue}</div>`]
            params.forEach(item => {
              const val = typeof item.value === 'number' ? item.value.toFixed(2) : item.value
              lines.push(
                `<div style="display:flex;align-items:center;justify-content:space-between;gap:14px;">` +
                `<span>${item.marker}${item.seriesName}</span>` +
                `<strong style="font-variant-numeric:tabular-nums">${val}%</strong>` +
                `</div>`
              )
            })
            return lines.join('')
          }
        },
        legend: {
          top: 0,
          right: 4,
          icon: 'circle',
          itemWidth: 8,
          itemHeight: 8,
          itemGap: 14,
          textStyle: { color: '#64748b', fontSize: 12 }
        },
        grid: {
          top: 32,
          right: 30,
          bottom: 24,
          left: 44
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
          max: 100,
          interval: 20,
          axisLine: { show: false },
          axisTick: { show: false },
          splitLine: { lineStyle: { color: '#f1f5f9', type: 'dashed' }},
          axisLabel: { color: '#94a3b8', fontSize: 11, formatter: '{value}%' }
        },
        series
      }
    },
    fetchMonitor() {
      if (this.refreshing) return
      this.clearPollTimer()
      this.refreshing = true
      initData(this.url, {}).then(res => {
        if (!res || !res.sys) {
          throw new Error('接口返回数据为空，请检查后端服务状态')
        }
        this.data = res
        this.show = true
        this.loadError = ''
        this.appendHistory(res)
      }).catch(err => {
        if (!this.show) {
          this.loadError = (err && err.message) ? err.message : '无法连接到服务监控接口'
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
        this.cpuTotalSeries.shift()
        this.cpuUserSeries.shift()
        this.cpuSysSeries.shift()
        this.memorySeries.shift()
        this.jvmHeapSeries.shift()
      }
      this.historyTimestamps.push(label)
      this.cpuTotalSeries.push(this.toNumber(res.cpu && res.cpu.used))
      this.cpuUserSeries.push(this.toNumber(res.cpu && res.cpu.user))
      this.cpuSysSeries.push(this.toNumber(res.cpu && res.cpu.sys))
      this.memorySeries.push(this.toNumber(res.memory && res.memory.usageRate))
      this.jvmHeapSeries.push(this.toNumber(res.jvm && res.jvm.heapUsageRate))
    },
    scheduleNextPoll(immediate) {
      this.clearPollTimer()
      if (!this.isAutoPolling || document.hidden) return
      if (immediate) {
        this.fetchMonitor()
        return
      }
      this.pollTimer = window.setTimeout(() => {
        this.fetchMonitor()
      }, this.pollInterval)
    },
    clearPollTimer() {
      if (this.pollTimer) {
        clearTimeout(this.pollTimer)
        this.pollTimer = null
      }
    },
    handleManualRefresh() {
      this.fetchMonitor()
    },
    togglePause() {
      this.paused = !this.paused
      if (this.paused) {
        this.clearPollTimer()
      } else {
        this.fetchMonitor()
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
        this.fetchMonitor()
      }
    },
    toNumber(val) {
      const num = parseFloat(val)
      if (Number.isNaN(num) || !Number.isFinite(num)) return 0
      return Math.max(0, Math.min(100, num))
    },
    formatPercent(val) {
      return this.toNumber(val).toFixed(1)
    },
    healthColor(pct) {
      if (pct >= 80) return '#ef4444'
      if (pct >= 60) return '#f59e0b'
      return this.themeColor || '#1677ff'
    },
    healthLevel(pct) {
      if (pct >= 80) return { label: '告警', cls: 'is-danger' }
      if (pct >= 60) return { label: '偏高', cls: 'is-warn' }
      return { label: '正常', cls: 'is-ok' }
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

/* 顶部主机信息条 */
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

/* 核心四指标带 */
.kpi-row {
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
}

.kpi-main {
  min-width: 0;
  flex: 1;
}

.kpi-value {
  font-size: 28px;
  font-weight: 600;
  line-height: 1.15;
  color: #0f172a;
  letter-spacing: -0.5px;
}

.kpi-unit {
  font-size: 14px;
  font-weight: 500;
  color: #64748b;
  margin-left: 2px;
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

/* 趋势图与深度诊断区 */
.section-row {
  margin-bottom: -14px;

  ::v-deep .el-col {
    margin-bottom: 14px;
  }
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
  height: 250px !important;
}

/* JVM 诊断面板 */
.mini-stat-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 10px;
  margin-bottom: 12px;
}

.mini-stat {
  background: #f8fafc;
  border: 1px solid #f1f5f9;
  border-radius: 6px;
  padding: 10px 12px;
}

.mini-stat-label {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #64748b;
  margin-bottom: 4px;
}

.mini-stat-val {
  font-size: 19px;
  font-weight: 600;
  color: #0f172a;
  line-height: 1.25;
}

.mini-stat-unit {
  font-size: 12px;
  font-weight: 400;
  color: #64748b;
  margin-left: 3px;
}

.mini-stat-sub {
  margin-top: 3px;
  font-size: 11.5px;
  color: #64748b;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.gc-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.gc-pill {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 4px;
  padding: 4px 9px;
}

.gc-name {
  color: #334155;
  font-weight: 500;
}

.gc-val {
  color: #64748b;
}

.kv-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px 16px;
  padding-top: 10px;
  border-top: 1px solid #f1f5f9;
}

.kv-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  min-width: 0;
}

.kv-key {
  color: #94a3b8;
  flex-shrink: 0;
  width: 78px;
}

.kv-val {
  color: #334155;
  min-width: 0;
  flex: 1;
}

/* 磁盘分区表格 */
.disk-table {
  width: 100%;

  &::before {
    display: none;
  }
}

.disk-bar-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.disk-bar {
  flex: 1;
}

.disk-pct {
  width: 44px;
  text-align: right;
  font-size: 12px;
  color: #334155;
  flex-shrink: 0;
}

.tip-lines {
  font-size: 12px;
  line-height: 1.7;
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

@media (max-width: 768px) {
  .mini-stat-grid {
    grid-template-columns: 1fr;
  }

  .kv-grid {
    grid-template-columns: 1fr;
  }
}
</style>

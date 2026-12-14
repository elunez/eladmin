<template>
  <div class="dashboard-page">
    <div class="dashboard-shell">
      <!-- 第一行：4 张精致 KPI 指标卡 -->
      <el-row :gutter="16" class="kpi-row">
        <el-col
          v-for="card in kpiCards"
          :key="card.key"
          :xs="24"
          :sm="12"
          :lg="6"
          class="kpi-col"
        >
          <div
            class="panel-card kpi-card"
            :class="{ 'is-active': activeMetric === card.key }"
            :style="{ '--accent-color': card.color }"
            role="button"
            tabindex="0"
            @click="selectMetric(card.key)"
            @keydown.enter="selectMetric(card.key)"
          >
            <div class="kpi-top">
              <div class="kpi-identity">
                <span
                  class="kpi-icon-box"
                  :style="{ color: card.color, backgroundColor: card.iconBg }"
                >
                  <el-icon><component :is="card.icon" /></el-icon>
                </span>
                <span class="kpi-label">{{ card.label }}</span>
              </div>
              <span class="trend-pill" :class="card.isRise ? 'is-rise' : 'is-fall'">
                {{ card.isRise ? '↑' : '↓' }} {{ card.delta }}
              </span>
            </div>

            <div class="kpi-content">
              <div class="kpi-numbers">
                <div class="kpi-value tabular">
                  <span v-if="card.prefix" class="kpi-prefix">{{ card.prefix }}</span>
                  <count-to :start-val="0" :end-val="card.value" :duration="1100" />
                </div>
                <div class="kpi-compare tabular">
                  {{ card.compareText }}
                </div>
              </div>

              <svg
                class="sparkline"
                viewBox="0 0 88 34"
                preserveAspectRatio="none"
                aria-hidden="true"
              >
                <defs>
                  <linearGradient
                    :id="`spark-grad-${card.key}`"
                    x1="0"
                    y1="0"
                    x2="0"
                    y2="1"
                  >
                    <stop offset="0%" :stop-color="card.color" stop-opacity="0.24" />
                    <stop offset="100%" :stop-color="card.color" stop-opacity="0.01" />
                  </linearGradient>
                </defs>
                <path :d="card.spark.area" :fill="`url(#spark-grad-${card.key})`" />
                <path
                  :d="card.spark.line"
                  fill="none"
                  :stroke="card.color"
                  stroke-width="2"
                  stroke-linecap="round"
                  stroke-linejoin="round"
                />
              </svg>
            </div>
          </div>
        </el-col>
      </el-row>

      <!-- 第二行：16 : 8 主副首屏双栏 -->
      <el-row :gutter="16" class="flex-row">
        <el-col :xs="24" :sm="24" :lg="16" class="flex-col">
          <section class="panel-card section-card">
            <div class="card-head">
              <div class="head-left">
                <h3 class="card-title">{{ currentMetricMeta.chartTitle }}</h3>
                <span class="summary-chip tabular">{{ currentSummaryText }}</span>
              </div>
              <div class="range-switch" role="group" aria-label="统计周期">
                <button
                  type="button"
                  class="range-btn"
                  :class="{ 'is-active': trendRange === '7d' }"
                  @click="trendRange = '7d'"
                >
                  近 7 天
                </button>
                <button
                  type="button"
                  class="range-btn"
                  :class="{ 'is-active': trendRange === '30d' }"
                  @click="trendRange = '30d'"
                >
                  近 30 天
                </button>
              </div>
            </div>
            <div class="chart-box">
              <base-chart :option="mainTrendOption" height="292px" />
            </div>
          </section>
        </el-col>

        <el-col :xs="24" :sm="24" :lg="8" class="flex-col">
          <section class="panel-card section-card">
            <div class="card-head">
              <h3 class="card-title">访问渠道</h3>
              <span class="head-meta">近 30 日</span>
            </div>
            <div class="channel-chart-wrap">
              <base-chart :option="channelPieOption" height="174px" />
            </div>
            <div class="channel-list">
              <div
                v-for="ch in channelItems"
                :key="ch.name"
                class="channel-row"
              >
                <div class="channel-name-wrap">
                  <span class="channel-dot" :style="{ backgroundColor: ch.color }" />
                  <span class="channel-name">{{ ch.name }}</span>
                </div>
                <div class="channel-stats tabular">
                  <span class="channel-count">{{ ch.countText }}</span>
                  <span class="channel-percent">{{ ch.percent }}</span>
                </div>
              </div>
            </div>
          </section>
        </el-col>
      </el-row>

      <!-- 第三行：12 : 12 均衡双栏 -->
      <el-row :gutter="16" class="flex-row">
        <el-col :xs="24" :sm="24" :lg="12" class="flex-col">
          <section class="panel-card section-card">
            <div class="card-head">
              <h3 class="card-title">本周工单处理</h3>
              <span class="head-meta">单位：单</span>
            </div>
            <div class="chart-box">
              <base-chart :option="workloadBarOption" height="260px" />
            </div>
          </section>
        </el-col>

        <el-col :xs="24" :sm="24" :lg="12" class="flex-col">
          <section class="panel-card section-card">
            <div class="card-head">
              <h3 class="card-title">热门模块排行</h3>
              <span class="head-meta">近 7 日</span>
            </div>
            <div class="rank-list">
              <div
                v-for="(item, index) in moduleRanks"
                :key="item.name"
                class="rank-item"
              >
                <div class="rank-top">
                  <div class="rank-left">
                    <span class="rank-badge" :class="`is-top-${index + 1}`">{{ index + 1 }}</span>
                    <span class="rank-name">{{ item.name }}</span>
                  </div>
                  <div class="rank-values tabular">
                    <span class="rank-count">{{ item.countText }}</span>
                    <span class="rank-share">{{ item.share }}</span>
                  </div>
                </div>
                <div class="rank-track">
                  <div
                    class="rank-fill"
                    :style="{ width: `${item.barPercent}%`, backgroundColor: item.barColor }"
                  />
                </div>
              </div>
            </div>
          </section>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script>
import CountTo from '@/components/CountTo/index.vue'
import BaseChart from '@/components/Echarts/BaseChart.vue'
import {
  PALETTE,
  CHART_COLORS,
  BASE_TOOLTIP,
  BASE_AXIS_LABEL,
  BASE_AXIS_LINE,
  BASE_SPLIT_LINE,
  BASE_LEGEND,
  createAreaGradient
} from '@/components/Echarts/chartTheme'

function buildSparkline(values, width = 88, height = 34) {
  if (!Array.isArray(values) || values.length < 2) {
    return { line: '', area: '' }
  }
  const padX = 2
  const padY = 4
  const minVal = Math.min.apply(null, values)
  const maxVal = Math.max.apply(null, values)
  const span = maxVal - minVal || 1
  const usableW = width - padX * 2
  const usableH = height - padY * 2

  const pts = values.map((v, idx) => {
    const x = padX + (usableW * idx) / (values.length - 1)
    const y = padY + usableH * (1 - (v - minVal) / span)
    return [Number(x.toFixed(1)), Number(y.toFixed(1))]
  })

  let line = `M ${pts[0][0]} ${pts[0][1]}`
  for (let i = 1; i < pts.length; i++) {
    const prev = pts[i - 1]
    const curr = pts[i]
    const midX = Number(((prev[0] + curr[0]) / 2).toFixed(1))
    const midY = Number(((prev[1] + curr[1]) / 2).toFixed(1))
    line += ` Q ${prev[0]} ${prev[1]} ${midX} ${midY}`
  }
  const last = pts[pts.length - 1]
  line += ` L ${last[0]} ${last[1]}`
  const area = `${line} L ${last[0]} ${height} L ${pts[0][0]} ${height} Z`
  return { line, area }
}

const METRIC_META = {
  visits: {
    label: '今日访问量',
    prefix: '',
    value: 12846,
    delta: '12.4%',
    isRise: true,
    compareText: '较昨日 +1,417',
    icon: 'DataLine',
    iconBg: '#eff6ff',
    color: PALETTE.primary,
    chartTitle: '系统访问量趋势',
    summary7d: '近 7 日累计 74,616 次',
    summary30d: '近 30 日累计 318,420 次',
    dates7d: ['12/04', '12/05', '12/06', '12/07', '12/08', '12/09', '12/10'],
    current7d: [8640, 10280, 9450, 11860, 12420, 9120, 12846],
    previous7d: [7920, 9140, 8860, 10120, 10840, 8540, 11429],
    dates30d: ['11/12', '11/15', '11/18', '11/21', '11/24', '11/27', '11/30', '12/03', '12/06', '12/10'],
    current30d: [7820, 8640, 8190, 9420, 10280, 9640, 10860, 11540, 9980, 12846],
    previous30d: [7240, 7890, 7610, 8450, 9120, 8980, 9640, 10310, 9420, 11240]
  },
  activeUsers: {
    label: '活跃用户数',
    prefix: '',
    value: 3428,
    delta: '6.8%',
    isRise: true,
    compareText: '较昨日 +218',
    icon: 'User',
    iconBg: '#f0fdfa',
    color: PALETTE.teal,
    chartTitle: '活跃用户数趋势',
    summary7d: '近 7 日均值 3,081 人/日',
    summary30d: '近 30 日峰值 3,428 人/日',
    dates7d: ['12/04', '12/05', '12/06', '12/07', '12/08', '12/09', '12/10'],
    current7d: [2580, 2940, 2720, 3180, 3310, 2890, 3428],
    previous7d: [2410, 2680, 2540, 2860, 3020, 2750, 3210],
    dates30d: ['11/12', '11/15', '11/18', '11/21', '11/24', '11/27', '11/30', '12/03', '12/06', '12/10'],
    current30d: [2240, 2480, 2360, 2720, 2890, 2740, 3050, 3190, 2980, 3428],
    previous30d: [2080, 2240, 2190, 2460, 2610, 2520, 2740, 2910, 2810, 3140]
  },
  revenue: {
    label: '订单成交额',
    prefix: '¥',
    value: 86420,
    delta: '15.2%',
    isRise: true,
    compareText: '较昨日 +¥11,400',
    icon: 'Wallet',
    iconBg: '#eef2ff',
    color: PALETTE.indigo,
    chartTitle: '订单成交额趋势',
    summary7d: '近 7 日成交 ¥502,240',
    summary30d: '近 30 日成交 ¥2,084,600',
    dates7d: ['12/04', '12/05', '12/06', '12/07', '12/08', '12/09', '12/10'],
    current7d: [58400, 69200, 61800, 74500, 81900, 70020, 86420],
    previous7d: [52100, 60800, 56900, 64200, 71300, 65400, 75020],
    dates30d: ['11/12', '11/15', '11/18', '11/21', '11/24', '11/27', '11/30', '12/03', '12/06', '12/10'],
    current30d: [49800, 56400, 53200, 63900, 69800, 64200, 73800, 78400, 71200, 86420],
    previous30d: [46200, 50400, 48900, 56200, 61400, 58100, 65300, 69200, 66100, 75900]
  },
  pendingTasks: {
    label: '待办审批数',
    prefix: '',
    value: 24,
    delta: '8.3%',
    isRise: false,
    compareText: '较昨日 -2 项',
    icon: 'Tickets',
    iconBg: '#fffbeb',
    color: PALETTE.amber,
    chartTitle: '待办审批余量趋势',
    summary7d: '当前待处理 24 项',
    summary30d: '近 30 日累计消化 412 项',
    dates7d: ['12/04', '12/05', '12/06', '12/07', '12/08', '12/09', '12/10'],
    current7d: [42, 36, 39, 32, 28, 26, 24],
    previous7d: [46, 41, 43, 38, 34, 31, 26],
    dates30d: ['11/12', '11/15', '11/18', '11/21', '11/24', '11/27', '11/30', '12/03', '12/06', '12/10'],
    current30d: [52, 46, 48, 41, 37, 39, 33, 29, 26, 24],
    previous30d: [56, 51, 52, 47, 43, 44, 39, 36, 32, 29]
  }
}

const CHANNEL_DATA = [
  { name: '桌面 Web', value: 16890, countText: '16,890', percent: '52.0%', color: CHART_COLORS[0] },
  { name: '移动端 H5', value: 8445, countText: '8,445', percent: '26.0%', color: CHART_COLORS[1] },
  { name: '微信小程序', value: 4547, countText: '4,547', percent: '14.0%', color: CHART_COLORS[2] },
  { name: '开放 API', value: 2598, countText: '2,598', percent: '8.0%', color: CHART_COLORS[3] }
]

const MODULE_RANKS = [
  { name: '用户管理', count: 4180, countText: '4,180', share: '27.7%', barColor: PALETTE.primary },
  { name: '角色管理', count: 3420, countText: '3,420', share: '22.6%', barColor: PALETTE.teal },
  { name: '字典管理', count: 2840, countText: '2,840', share: '18.8%', barColor: PALETTE.indigo },
  { name: '代码生成', count: 2120, countText: '2,120', share: '14.0%', barColor: '#64748b' },
  { name: '定时任务', count: 1460, countText: '1,460', share: '9.7%', barColor: '#94a3b8' },
  { name: '缓存监控', count: 1090, countText: '1,090', share: '7.2%', barColor: '#cbd5e1' }
]

export default {
  name: 'Dashboard',
  components: {
    CountTo,
    BaseChart
  },
  data() {
    return {
      activeMetric: 'visits',
      trendRange: '7d'
    }
  },
  computed: {
    kpiCards() {
      return Object.keys(METRIC_META).map(key => {
        const meta = METRIC_META[key]
        return {
          key,
          ...meta,
          spark: buildSparkline(meta.current7d)
        }
      })
    },
    currentMetricMeta() {
      return METRIC_META[this.activeMetric] || METRIC_META.visits
    },
    currentSummaryText() {
      const meta = this.currentMetricMeta
      return this.trendRange === '7d' ? meta.summary7d : meta.summary30d
    },
    channelItems() {
      return CHANNEL_DATA
    },
    moduleRanks() {
      const maxCount = MODULE_RANKS[0].count || 1
      return MODULE_RANKS.map(item => ({
        ...item,
        barPercent: Math.round((item.count / maxCount) * 100)
      }))
    },
    mainTrendOption() {
      const meta = this.currentMetricMeta
      const is7d = this.trendRange === '7d'
      const xData = is7d ? meta.dates7d : meta.dates30d
      const currentData = is7d ? meta.current7d : meta.current30d
      const previousData = is7d ? meta.previous7d : meta.previous30d

      return {
        color: [meta.color, '#94a3b8'],
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis',
          axisPointer: {
            type: 'line',
            lineStyle: {
              color: '#cbd5e1',
              type: 'dashed'
            }
          }
        },
        legend: {
          ...BASE_LEGEND,
          top: 0,
          right: 4,
          data: ['当前周期', '上一周期']
        },
        grid: {
          top: 38,
          left: 10,
          right: 14,
          bottom: 6,
          containLabel: true
        },
        xAxis: {
          type: 'category',
          boundaryGap: false,
          data: xData,
          axisLine: BASE_AXIS_LINE,
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL
        },
        yAxis: {
          type: 'value',
          scale: true,
          min: value => {
            const floorVal = Math.floor(value.min * 0.85)
            return floorVal > 0 ? floorVal : 0
          },
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL,
          splitLine: BASE_SPLIT_LINE
        },
        series: [
          {
            name: '当前周期',
            type: 'line',
            smooth: true,
            symbol: 'circle',
            symbolSize: 6,
            showSymbol: false,
            lineStyle: {
              width: 2.5,
              color: meta.color
            },
            areaStyle: {
              color: createAreaGradient(meta.color, 0.22, 0.02)
            },
            data: currentData
          },
          {
            name: '上一周期',
            type: 'line',
            smooth: true,
            symbol: 'none',
            lineStyle: {
              width: 1.8,
              type: 'dashed',
              color: '#94a3b8'
            },
            data: previousData
          }
        ]
      }
    },
    channelPieOption() {
      return {
        color: CHART_COLORS,
        title: {
          text: '32,480',
          subtext: '总访问',
          left: 'center',
          top: '35%',
          itemGap: 4,
          textStyle: {
            fontSize: 20,
            fontWeight: 600,
            color: PALETTE.textMain
          },
          subtextStyle: {
            fontSize: 12,
            color: PALETTE.textMuted
          }
        },
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'item',
          formatter: '{b}: {c} ({d}%)'
        },
        series: [
          {
            name: '访问渠道',
            type: 'pie',
            radius: ['62%', '84%'],
            center: ['50%', '50%'],
            avoidLabelOverlap: true,
            label: { show: false },
            labelLine: { show: false },
            itemStyle: {
              borderColor: '#ffffff',
              borderWidth: 2
            },
            data: CHANNEL_DATA.map(item => ({
              name: item.name,
              value: item.value
            }))
          }
        ]
      }
    },
    workloadBarOption() {
      return {
        color: [PALETTE.primary, PALETTE.teal],
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis',
          axisPointer: { type: 'shadow' }
        },
        legend: {
          ...BASE_LEGEND,
          top: 0,
          right: 4,
          data: ['已办结', '新受理']
        },
        grid: {
          top: 38,
          left: 8,
          right: 10,
          bottom: 4,
          containLabel: true
        },
        xAxis: {
          type: 'category',
          data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'],
          axisLine: BASE_AXIS_LINE,
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL
        },
        yAxis: {
          type: 'value',
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL,
          splitLine: BASE_SPLIT_LINE
        },
        series: [
          {
            name: '已办结',
            type: 'bar',
            barMaxWidth: 16,
            itemStyle: {
              borderRadius: [4, 4, 0, 0]
            },
            data: [142, 168, 156, 184, 210, 96, 84]
          },
          {
            name: '新受理',
            type: 'bar',
            barMaxWidth: 16,
            itemStyle: {
              borderRadius: [4, 4, 0, 0]
            },
            data: [158, 174, 149, 192, 198, 88, 72]
          }
        ]
      }
    }
  },
  methods: {
    selectMetric(key) {
      this.activeMetric = key
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.dashboard-page {
  min-height: calc(100vh - 84px);
  padding: 18px 20px 32px;
  background-color: #f0f2f6;
}

.dashboard-shell {
  max-width: 1440px;
  margin: 0 auto;
}

.panel-card {
  background: #ffffff;
  border: 1px solid #e6ebf2;
  border-radius: 10px;
  box-shadow: 0 1px 3px rgba(15, 23, 42, 0.03);
}

.tabular {
  font-variant-numeric: tabular-nums;
}

.kpi-row {
  margin-bottom: 0;
}

.kpi-col {
  margin-bottom: 16px;
}

.kpi-card {
  position: relative;
  overflow: hidden;
  padding: 15px 18px 16px;
  cursor: pointer;
  outline: none;
  transition: border-color 0.2s ease, box-shadow 0.2s ease, transform 0.2s ease;

  &::before {
    content: '';
    position: absolute;
    top: 0;
    left: 0;
    right: 0;
    height: 3px;
    background: var(--accent-color, #2563eb);
    opacity: 0;
    transition: opacity 0.2s ease;
  }

  &:hover {
    border-color: #d4dce8;
    box-shadow: 0 4px 12px rgba(15, 23, 42, 0.05);
  }

  &.is-active {
    border-color: #d0dceb;
    box-shadow: 0 6px 16px rgba(15, 23, 42, 0.06);

    &::before {
      opacity: 1;
    }
  }
}

.kpi-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.kpi-identity {
  display: flex;
  align-items: center;
  gap: 9px;
  min-width: 0;
}

.kpi-icon-box {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  border-radius: 8px;
  font-size: 16px;
  flex-shrink: 0;
}

.kpi-label {
  font-size: 13.5px;
  font-weight: 500;
  color: #475569;
  white-space: nowrap;
}

.trend-pill {
  display: inline-flex;
  align-items: center;
  padding: 2px 7px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 500;
  font-variant-numeric: tabular-nums;

  &.is-rise {
    color: #059669;
    background: #ecfdf5;
  }

  &.is-fall {
    color: #dc2626;
    background: #fef2f2;
  }
}

.kpi-content {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-top: 14px;
}

.kpi-numbers {
  min-width: 0;
}

.kpi-value {
  font-size: 26px;
  font-weight: 600;
  line-height: 1.1;
  color: #0f172a;
  letter-spacing: -0.4px;
}

.kpi-prefix {
  font-size: 18px;
  font-weight: 500;
  margin-right: 2px;
}

.kpi-compare {
  margin-top: 6px;
  font-size: 12px;
  color: #64748b;
}

.sparkline {
  width: 88px;
  height: 34px;
  flex-shrink: 0;
}

.flex-row {
  display: flex;
  flex-wrap: wrap;
}

.flex-col {
  margin-bottom: 16px;
  min-width: 0;
}

.section-card {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-width: 0;
  padding: 18px 20px 16px;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 12px;
}

.head-left {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
}

.card-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
  line-height: 1.4;
}

.summary-chip {
  font-size: 12px;
  color: #475569;
  background: #f1f5f9;
  padding: 2px 9px;
  border-radius: 999px;
}

.head-meta {
  font-size: 12px;
  color: #94a3b8;
}

.range-switch {
  display: inline-flex;
  align-items: center;
  padding: 3px;
  background: #f1f5f9;
  border-radius: 7px;
}

.range-btn {
  padding: 4px 11px;
  font-size: 12.5px;
  color: #64748b;
  background: transparent;
  border: 0;
  border-radius: 5px;
  cursor: pointer;
  transition: all 0.16s ease;

  &.is-active {
    color: #0f172a;
    font-weight: 500;
    background: #ffffff;
    box-shadow: 0 1px 3px rgba(15, 23, 42, 0.08);
  }
}

.chart-box {
  flex: 1;
  min-width: 0;
  overflow: hidden;
}

.channel-chart-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
}

.channel-list {
  margin-top: 8px;
  padding-top: 10px;
  border-top: 1px solid #f1f5f9;
}

.channel-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 6px 0;
  font-size: 13px;
}

.channel-name-wrap {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #334155;
}

.channel-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  flex-shrink: 0;
}

.channel-stats {
  display: flex;
  align-items: center;
  gap: 14px;
}

.channel-count {
  color: #0f172a;
  font-weight: 500;
}

.channel-percent {
  width: 44px;
  text-align: right;
  color: #64748b;
}

.rank-list {
  flex: 1;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  gap: 12px;
  padding-top: 4px;
}

.rank-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.rank-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rank-badge {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 20px;
  height: 20px;
  border-radius: 6px;
  font-size: 11.5px;
  font-weight: 600;
  color: #64748b;
  background: #f1f5f9;

  &.is-top-1 {
    color: #ffffff;
    background: #2563eb;
  }

  &.is-top-2 {
    color: #ffffff;
    background: #0d9488;
  }

  &.is-top-3 {
    color: #ffffff;
    background: #6366f1;
  }
}

.rank-name {
  font-size: 13px;
  font-weight: 500;
  color: #1e293b;
}

.rank-values {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 12.5px;
}

.rank-count {
  font-weight: 500;
  color: #0f172a;
}

.rank-share {
  width: 42px;
  text-align: right;
  color: #64748b;
}

.rank-track {
  height: 6px;
  background: #f1f5f9;
  border-radius: 999px;
  overflow: hidden;
}

.rank-fill {
  height: 100%;
  border-radius: 999px;
  transition: width 0.3s ease;
}

@media (max-width: 768px) {
  .dashboard-page {
    padding: 14px;
  }
}
</style>

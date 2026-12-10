<template>
  <div class="charts-page">
    <div class="charts-shell">
      <section class="panel-card gallery-header">
        <div class="header-main">
          <h2 class="gallery-title">图表库示例</h2>
          <p class="gallery-desc">
            基于 <code>BaseChart</code> 与 <code>chartTheme</code> 封装，兼容 ECharts 4 并支持窗口缩放与侧边栏折叠自适应。
          </p>
        </div>
        <el-button
          size="small"
          type="primary"
          plain
          icon="el-icon-refresh"
          @click="refreshMockData"
        >
          刷新示例数据
        </el-button>
      </section>

      <el-row :gutter="20">
        <el-col
          v-for="item in chartCards"
          :key="item.key"
          :xs="24"
          :sm="24"
          :lg="12"
          class="chart-col"
        >
          <section class="panel-card chart-card">
            <div class="card-header">
              <div class="card-title-group">
                <h3 class="card-title">{{ item.title }}</h3>
                <span class="card-subtitle">{{ item.subtitle }}</span>
              </div>
              <span class="type-tag">{{ item.tag }}</span>
            </div>
            <base-chart :option="item.option" height="300px" />
          </section>
        </el-col>
      </el-row>
    </div>
  </div>
</template>

<script>
import BaseChart from '@/components/Echarts/BaseChart'
import {
  PALETTE,
  CHART_COLORS,
  BASE_TOOLTIP,
  BASE_AXIS_LABEL,
  BASE_AXIS_LINE,
  BASE_SPLIT_LINE,
  BASE_LEGEND,
  createAreaGradient,
  createHorizontalGradient
} from '@/components/Echarts/chartTheme'

function randomInRange(min, max) {
  return Math.floor(Math.random() * (max - min + 1)) + min
}

function createInitialState() {
  return {
    uvList: [1820, 2140, 1980, 2460, 2790, 2320, 2680],
    pvList: [5420, 6180, 5890, 7120, 7840, 6650, 7490],
    quarterRevenue: [320, 412, 486, 548],
    quarterCost: [215, 268, 304, 336],
    sourceValues: [
      { value: 3350, name: '直接访问' },
      { value: 2480, name: '搜索引擎' },
      { value: 1960, name: '内部系统' },
      { value: 1240, name: '合作伙伴' },
      { value: 820, name: '邮件推广' }
    ],
    moduleRanks: [1420, 1890, 2360, 2840, 3420, 4180],
    requestCounts: [42, 56, 51, 64, 72, 34, 29],
    avgLatency: [38, 42, 39, 46, 52, 31, 28],
    completionRate: 78
  }
}

export default {
  name: 'Echarts',
  components: {
    BaseChart
  },
  data() {
    return {
      mock: createInitialState()
    }
  },
  computed: {
    trendAreaOption() {
      return {
        color: [PALETTE.primary, PALETTE.teal],
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis'
        },
        legend: {
          ...BASE_LEGEND,
          top: 0,
          right: 4,
          data: ['页面浏览 (PV)', '独立访客 (UV)']
        },
        grid: {
          top: 38,
          left: 10,
          right: 16,
          bottom: 8,
          containLabel: true
        },
        xAxis: {
          type: 'category',
          boundaryGap: false,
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
            name: '页面浏览 (PV)',
            type: 'line',
            smooth: true,
            symbol: 'circle',
            symbolSize: 6,
            showSymbol: false,
            lineStyle: { width: 2.5 },
            areaStyle: {
              color: createAreaGradient(PALETTE.primary, 0.22, 0.02)
            },
            data: this.mock.pvList
          },
          {
            name: '独立访客 (UV)',
            type: 'line',
            smooth: true,
            symbol: 'circle',
            symbolSize: 6,
            showSymbol: false,
            lineStyle: { width: 2.5 },
            areaStyle: {
              color: createAreaGradient(PALETTE.teal, 0.18, 0.02)
            },
            data: this.mock.uvList
          }
        ]
      }
    },
    groupedBarOption() {
      return {
        color: [PALETTE.primary, PALETTE.indigo],
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis',
          axisPointer: { type: 'shadow' }
        },
        legend: {
          ...BASE_LEGEND,
          top: 0,
          right: 4,
          data: ['营业收入', '运营成本']
        },
        grid: {
          top: 38,
          left: 10,
          right: 12,
          bottom: 8,
          containLabel: true
        },
        xAxis: {
          type: 'category',
          data: ['第一季度', '第二季度', '第三季度', '第四季度'],
          axisLine: BASE_AXIS_LINE,
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL
        },
        yAxis: {
          type: 'value',
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: {
            ...BASE_AXIS_LABEL,
            formatter: '{value} 万'
          },
          splitLine: BASE_SPLIT_LINE
        },
        series: [
          {
            name: '营业收入',
            type: 'bar',
            barMaxWidth: 22,
            itemStyle: {
              barBorderRadius: [4, 4, 0, 0]
            },
            data: this.mock.quarterRevenue
          },
          {
            name: '运营成本',
            type: 'bar',
            barMaxWidth: 22,
            itemStyle: {
              barBorderRadius: [4, 4, 0, 0]
            },
            data: this.mock.quarterCost
          }
        ]
      }
    },
    ringPieOption() {
      const total = this.mock.sourceValues.reduce((sum, item) => sum + item.value, 0)
      return {
        color: CHART_COLORS,
        title: {
          text: total.toLocaleString(),
          subtext: '总访问次数',
          left: 'center',
          top: '35%',
          itemGap: 4,
          textStyle: {
            fontSize: 22,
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
        legend: {
          ...BASE_LEGEND,
          bottom: 2,
          left: 'center',
          itemGap: 14,
          data: this.mock.sourceValues.map(item => item.name)
        },
        series: [
          {
            name: '访问来源',
            type: 'pie',
            radius: ['52%', '74%'],
            center: ['50%', '43%'],
            avoidLabelOverlap: true,
            label: { show: false },
            labelLine: { show: false },
            itemStyle: {
              borderColor: '#ffffff',
              borderWidth: 2
            },
            data: this.mock.sourceValues
          }
        ]
      }
    },
    rankingBarOption() {
      return {
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis',
          axisPointer: { type: 'shadow' }
        },
        grid: {
          top: 12,
          left: 10,
          right: 42,
          bottom: 8,
          containLabel: true
        },
        xAxis: {
          type: 'value',
          axisLine: { show: false },
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL,
          splitLine: BASE_SPLIT_LINE
        },
        yAxis: {
          type: 'category',
          data: ['缓存监控', '定时任务', '代码生成', '字典管理', '角色管理', '用户管理'],
          axisLine: BASE_AXIS_LINE,
          axisTick: { show: false },
          axisLabel: {
            ...BASE_AXIS_LABEL,
            color: PALETTE.textSecondary
          }
        },
        series: [
          {
            name: '访问次数',
            type: 'bar',
            barWidth: 14,
            itemStyle: {
              barBorderRadius: [0, 4, 4, 0],
              color: createHorizontalGradient(PALETTE.primary, PALETTE.sky)
            },
            label: {
              show: true,
              position: 'right',
              color: PALETTE.textMuted,
              fontSize: 12
            },
            data: this.mock.moduleRanks
          }
        ]
      }
    },
    mixedComboOption() {
      return {
        color: [PALETTE.primary, PALETTE.amber],
        tooltip: {
          ...BASE_TOOLTIP,
          trigger: 'axis',
          axisPointer: { type: 'cross' }
        },
        legend: {
          ...BASE_LEGEND,
          top: 0,
          left: 'center',
          data: ['请求量 (千次)', '平均耗时 (ms)']
        },
        grid: {
          top: 52,
          left: 12,
          right: 12,
          bottom: 8,
          containLabel: true
        },
        xAxis: {
          type: 'category',
          data: ['周一', '周二', '周三', '周四', '周五', '周六', '周日'],
          axisLine: BASE_AXIS_LINE,
          axisTick: { show: false },
          axisLabel: BASE_AXIS_LABEL
        },
        yAxis: [
          {
            type: 'value',
            name: '千次',
            nameTextStyle: {
              color: PALETTE.textMuted,
              fontSize: 11
            },
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: BASE_AXIS_LABEL,
            splitLine: BASE_SPLIT_LINE
          },
          {
            type: 'value',
            name: '耗时(ms)',
            min: 0,
            max: 80,
            nameTextStyle: {
              color: PALETTE.textMuted,
              fontSize: 11
            },
            axisLine: { show: false },
            axisTick: { show: false },
            axisLabel: BASE_AXIS_LABEL,
            splitLine: { show: false }
          }
        ],
        series: [
          {
            name: '请求量 (千次)',
            type: 'bar',
            barMaxWidth: 20,
            itemStyle: {
              barBorderRadius: [4, 4, 0, 0]
            },
            data: this.mock.requestCounts
          },
          {
            name: '平均耗时 (ms)',
            type: 'line',
            yAxisIndex: 1,
            smooth: true,
            symbol: 'circle',
            symbolSize: 7,
            lineStyle: { width: 2.5 },
            data: this.mock.avgLatency
          }
        ]
      }
    },
    gaugeOption() {
      const rate = this.mock.completionRate
      const ratio = Number((rate / 100).toFixed(2))
      return {
        tooltip: {
          ...BASE_TOOLTIP,
          formatter: '{b}: {c}%'
        },
        series: [
          {
            name: '任务达成率',
            type: 'gauge',
            radius: '86%',
            center: ['50%', '55%'],
            startAngle: 210,
            endAngle: -30,
            min: 0,
            max: 100,
            splitNumber: 5,
            axisLine: {
              lineStyle: {
                width: 14,
                color: [
                  [ratio, PALETTE.primary],
                  [1, '#e2e8f0']
                ]
              }
            },
            pointer: {
              width: 5,
              length: '50%'
            },
            itemStyle: {
              color: PALETTE.textMain
            },
            axisTick: {
              show: false
            },
            splitLine: {
              length: 12,
              lineStyle: {
                color: '#cbd5e1',
                width: 1.5
              }
            },
            axisLabel: {
              color: PALETTE.textMuted,
              fontSize: 11,
              distance: 10
            },
            title: {
              offsetCenter: [0, '68%'],
              fontSize: 13,
              color: PALETTE.textMuted
            },
            detail: {
              valueAnimation: true,
              offsetCenter: [0, '40%'],
              formatter: '{value}%',
              fontSize: 28,
              fontWeight: 600,
              color: PALETTE.textMain
            },
            data: [
              {
                value: rate,
                name: '本月目标达成率'
              }
            ]
          }
        ]
      }
    },
    chartCards() {
      return [
        {
          key: 'trend',
          title: '流量趋势面积图',
          subtitle: '近 7 日页面浏览量与独立访客趋势',
          tag: '折线面积图',
          option: this.trendAreaOption
        },
        {
          key: 'bar',
          title: '季度营收与成本对比',
          subtitle: '按季度统计营业收入与运营支出',
          tag: '分组柱状图',
          option: this.groupedBarOption
        },
        {
          key: 'pie',
          title: '业务流量来源占比',
          subtitle: '各访问来源渠道贡献明细',
          tag: '环形占比图',
          option: this.ringPieOption
        },
        {
          key: 'rank',
          title: '热门功能模块访问排行',
          subtitle: '后台各主要模块累计访问次数对比',
          tag: '水平条形图',
          option: this.rankingBarOption
        },
        {
          key: 'combo',
          title: '接口请求量与平均耗时',
          subtitle: '双 Y 轴联动观察吞吐量与响应延迟',
          tag: '柱线混合图',
          option: this.mixedComboOption
        },
        {
          key: 'gauge',
          title: '月度任务达成率',
          subtitle: '当月计划任务完成进度指标',
          tag: '仪表盘',
          option: this.gaugeOption
        }
      ]
    }
  },
  methods: {
    refreshMockData() {
      const uv = Array.from({ length: 7 }, () => randomInRange(1500, 3200))
      const pv = uv.map(val => Math.round(val * (2.6 + Math.random() * 0.5)))
      const rev = Array.from({ length: 4 }, () => randomInRange(300, 620))
      const cost = rev.map(val => Math.round(val * (0.58 + Math.random() * 0.12)))
      const rankVals = Array.from({ length: 6 }, () => randomInRange(1200, 4800)).sort((a, b) => a - b)

      this.mock = {
        uvList: uv,
        pvList: pv,
        quarterRevenue: rev,
        quarterCost: cost,
        sourceValues: [
          { value: randomInRange(2600, 3800), name: '直接访问' },
          { value: randomInRange(1800, 2800), name: '搜索引擎' },
          { value: randomInRange(1400, 2200), name: '内部系统' },
          { value: randomInRange(900, 1500), name: '合作伙伴' },
          { value: randomInRange(500, 1000), name: '邮件推广' }
        ],
        moduleRanks: rankVals,
        requestCounts: Array.from({ length: 7 }, () => randomInRange(28, 86)),
        avgLatency: Array.from({ length: 7 }, () => randomInRange(24, 62)),
        completionRate: randomInRange(62, 95)
      }
    }
  }
}
</script>

<style rel="stylesheet/scss" lang="scss" scoped>
.charts-page {
  min-height: calc(100vh - 84px);
  padding: 20px 24px 36px;
  background-color: #f5f7fa;
}

.charts-shell {
  max-width: 1440px;
  margin: 0 auto;
}

.panel-card {
  background: #ffffff;
  border: 1px solid #ebeef5;
  border-radius: 10px;
}

.gallery-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
  padding: 16px 20px;
  margin-bottom: 18px;
}

.header-main {
  min-width: 0;
}

.gallery-title {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: #0f172a;
}

.gallery-desc {
  margin: 4px 0 0;
  font-size: 13px;
  color: #64748b;

  code {
    padding: 1px 6px;
    font-size: 12px;
    color: #1e293b;
    background: #f1f5f9;
    border-radius: 4px;
  }
}

.chart-col {
  margin-bottom: 20px;
}

.chart-card {
  padding: 18px 20px 14px;
}

.card-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.card-title-group {
  min-width: 0;
}

.card-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #0f172a;
  line-height: 1.4;
}

.card-subtitle {
  display: inline-block;
  margin-top: 3px;
  font-size: 12.5px;
  color: #94a3b8;
}

.type-tag {
  flex-shrink: 0;
  font-size: 12px;
  color: #475569;
  background: #f8fafc;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  padding: 2px 9px;
}

@media (max-width: 768px) {
  .charts-page {
    padding: 14px;
  }
}
</style>

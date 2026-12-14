import * as echarts from 'echarts'

export const CHART_COLORS = [
  '#2563eb',
  '#0d9488',
  '#d97706',
  '#6366f1',
  '#e11d48',
  '#0284c7'
]

export const PALETTE = {
  primary: '#2563eb',
  teal: '#0d9488',
  amber: '#d97706',
  indigo: '#6366f1',
  rose: '#e11d48',
  sky: '#0284c7',
  textMain: '#0f172a',
  textSecondary: '#475569',
  textMuted: '#64748b',
  axisLine: '#e2e8f0',
  splitLine: '#f1f5f9'
}

function hexToRgba(hex, alpha) {
  const clean = hex.replace('#', '')
  const r = parseInt(clean.substring(0, 2), 16)
  const g = parseInt(clean.substring(2, 4), 16)
  const b = parseInt(clean.substring(4, 6), 16)
  return `rgba(${r}, ${g}, ${b}, ${alpha})`
}

export function createAreaGradient(hexColor, topAlpha = 0.22, bottomAlpha = 0.02) {
  return new echarts.graphic.LinearGradient(0, 0, 0, 1, [
    { offset: 0, color: hexToRgba(hexColor, topAlpha) },
    { offset: 1, color: hexToRgba(hexColor, bottomAlpha) }
  ])
}

export function createHorizontalGradient(startHex, endHex) {
  return new echarts.graphic.LinearGradient(0, 0, 1, 0, [
    { offset: 0, color: startHex },
    { offset: 1, color: endHex }
  ])
}

export const BASE_TOOLTIP = {
  backgroundColor: 'rgba(15, 23, 42, 0.92)',
  borderWidth: 0,
  padding: [10, 14],
  textStyle: {
    color: '#f8fafc',
    fontSize: 12
  }
}

export const BASE_AXIS_LABEL = {
  color: PALETTE.textMuted,
  fontSize: 12
}

export const BASE_AXIS_LINE = {
  lineStyle: {
    color: PALETTE.axisLine
  }
}

export const BASE_SPLIT_LINE = {
  lineStyle: {
    color: '#eef2f6',
    type: 'dashed'
  }
}

export const BASE_LEGEND = {
  icon: 'circle',
  itemWidth: 8,
  itemHeight: 8,
  itemGap: 18,
  textStyle: {
    color: PALETTE.textSecondary,
    fontSize: 12
  }
}

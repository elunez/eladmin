/**
 * 日期范围选择器快捷预设选项配置（Element Plus 格式：{ text, value }）
 */
import Date from './datetime.js'

export const calendarBaseShortcuts = [{
  text: '今天',
  value: () => {
    const startTime = new Date(new Date().setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}, {
  text: '昨天',
  value: () => {
    const startTime = new Date(new Date().daysAgo(1).setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().daysAgo(1).setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}, {
  text: '本周',
  value: () => {
    const now = new Date()
    const day = now.getDay() || 7
    const startTime = new Date(now.daysAgo(day - 1).setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}, {
  text: '这个月',
  value: () => {
    const startTime = new Date(new Date().monthBegin().setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}, {
  text: '当前季度',
  value: () => {
    const startTime = new Date(new Date().quarterBegin().setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}, {
  text: '最近30天',
  value: () => {
    const startTime = new Date(new Date().daysAgo(30).setHours(0, 0, 0, 0))
    const endTime = new Date(new Date().setHours(23, 59, 59, 0))
    return [startTime, endTime]
  }
}]

export const calendarShortcuts = [
  ...calendarBaseShortcuts
]

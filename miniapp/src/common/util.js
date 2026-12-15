/** 生成 16—64 个 ASCII 字符的幂等键；同一业务请求重试时复用同一个键。 */
export function newIdempotencyKey() {
  const random = () => Math.random().toString(16).slice(2)
  return 'idem-' + Date.now().toString(16) + random() + random() + random()
}

export function errorText(error) {
  if (!error) {
    return '操作失败，请稍后重试'
  }
  const base = error.message || (typeof error === 'string' ? error : '操作失败')
  return error.traceId ? base + '（traceId ' + error.traceId + '）' : base
}

export function showError(error) {
  uni.showToast({ title: errorText(error).slice(0, 60), icon: 'none', duration: 2500 })
}

export function pad(value) {
  return String(value).padStart(2, '0')
}

export function dateStr(date) {
  return date.getFullYear() + '-' + pad(date.getMonth() + 1) + '-' + pad(date.getDate())
}

export function tomorrowStr() {
  const date = new Date()
  date.setDate(date.getDate() + 1)
  return dateStr(date)
}

export function shortTime(iso) {
  return (iso || '').slice(0, 16).replace('T', ' ')
}

export const RESERVATION_STATUS = {
  PENDING: '待使用',
  IN_USE: '使用中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  NO_SHOW: '未到场',
  REVIEW: '待核实'
}

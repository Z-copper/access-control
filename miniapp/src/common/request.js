import { API_BASE_URL, REQUEST_TIMEOUT } from './config'

/**
 * 统一请求封装：与 Web 端一致的 Result 结构（code=1 成功）。
 * 失败时抛出带 message/errorCode/traceId 的错误，页面只处理一种异常。
 * 401 时清理本地登录态并回到登录页（登录/绑定接口本身除外）。
 */
export function request(options) {
  return new Promise((resolve, reject) => {
    const token = uni.getStorageSync('token')
    const isAuthCall = (options.url || '').startsWith('/auth/')
    uni.request({
      url: API_BASE_URL + options.url,
      method: options.method || 'GET',
      data: options.data || {},
      timeout: REQUEST_TIMEOUT,
      header: {
        'Content-Type': 'application/json',
        ...(token && !isAuthCall ? { Authorization: 'Bearer ' + token } : {}),
        ...(options.header || {})
      },
      success: (response) => {
        const body = response.data || {}
        if (body.code === 1) {
          resolve(body.data)
          return
        }
        if (response.statusCode === 401 && !isAuthCall) {
          uni.removeStorageSync('token')
          uni.removeStorageSync('user')
          uni.reLaunch({ url: '/pages/login/login' })
        }
        reject({
          message: body.msg || '请求失败',
          errorCode: body.errorCode || null,
          traceId: body.traceId || null,
          status: response.statusCode
        })
      },
      fail: () => {
        reject({ message: '无法连接后端服务，请确认后端已启动', errorCode: null, traceId: null })
      }
    })
  })
}

import axios, { AxiosError, type AxiosInstance, type AxiosResponse } from 'axios'

/** 后端统一响应结构，与 com.campus.space.common.Result 对应 */
export interface ApiResult<T> {
  code: number
  msg: string
  data: T | null
  errorCode: string | null
  traceId: string | null
}

/** 业务错误：带后端 errorCode 与 traceId，便于页面提示与问题定位 */
export class ApiError extends Error {
  constructor(
    message: string,
    public readonly errorCode: string | null = null,
    public readonly traceId: string | null = null,
    public readonly httpStatus: number | null = null
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

const instance: AxiosInstance = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' }
})

// 请求：预留令牌注入位置，第六阶段接入登录后在此添加 Authorization
instance.interceptors.request.use((config) => {
  return config
})

// 响应：成功统一取出 data；失败转换为 ApiError，页面只需要处理一种异常
instance.interceptors.response.use(
  (response: AxiosResponse<ApiResult<unknown>>) => {
    const result = response.data
    if (result && typeof result.code === 'number' && result.code !== 1) {
      throw new ApiError(result.msg || '请求失败', result.errorCode, result.traceId, response.status)
    }
    return result?.data as never
  },
  (error: AxiosError<ApiResult<unknown>>) => {
    const body = error.response?.data
    if (body && typeof body.msg === 'string') {
      throw new ApiError(body.msg, body.errorCode ?? null, body.traceId ?? null,
        error.response?.status ?? null)
    }
    if (error.code === 'ECONNABORTED') {
      throw new ApiError('请求超时，请稍后重试')
    }
    throw new ApiError('无法连接后端服务，请确认后端已启动')
  }
)

export default instance

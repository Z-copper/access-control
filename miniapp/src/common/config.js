// 小程序端配置：不含任何密钥；令牌在登录后由 uni.setStorageSync 保存。
// 微信开发者工具调试本机后端需勾选“不校验合法域名”；真机/体验版要求 HTTPS 且已配置 request 合法域名。
// 构建 H5 自检时可用 VITE_API_BASE 指向隔离后端；小程序构建默认使用本机 8080。
const envBase = import.meta.env.VITE_API_BASE
export const API_BASE_URL = envBase || 'http://127.0.0.1:8080/api'

export const REQUEST_TIMEOUT = 15000

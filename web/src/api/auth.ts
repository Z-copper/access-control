import http from './http'
import { setSession, setUser, clearSession, type AuthUser } from '@/auth/session'

export interface LoginResult {
  token: string
  expiresAt: string
  user: { id: string; displayName: string; roles: string[] }
}

/** 登录：拿到令牌后立即调用 /users/me 取完整本人信息（含楼栋范围） */
export async function login(username: string, password: string): Promise<void> {
  const result = await http.post<never, LoginResult>('/auth/login', { username, password })
  setSession(result.token, result.expiresAt)
  try {
    await me()
  } catch (error) {
    clearSession()
    throw error
  }
}

export async function me(): Promise<AuthUser> {
  const user = await http.get<never, AuthUser>('/users/me')
  setUser(user)
  return user
}

/** 退出：无论接口是否成功都清理本地登录态 */
export async function logout(): Promise<void> {
  try {
    await http.post<never, void>('/auth/logout')
  } finally {
    clearSession()
  }
}

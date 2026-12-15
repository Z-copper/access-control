import { reactive } from 'vue'

export interface AuthUser {
  id: string
  username: string
  displayName: string
  roles: string[]
  buildingIds?: string[]
}

export interface SessionState {
  token: string
  expiresAt: string
  user: AuthUser | null
}

const STORAGE_KEY = 'campus-space-session'

function load(): SessionState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<SessionState>
      if (parsed && typeof parsed.token === 'string' && parsed.token) {
        return {
          token: parsed.token,
          expiresAt: typeof parsed.expiresAt === 'string' ? parsed.expiresAt : '',
          user: parsed.user ?? null
        }
      }
    }
  } catch {
    // 本地存储损坏时按未登录处理
  }
  return { token: '', expiresAt: '', user: null }
}

/** 当前会话（含本地持久化）：令牌与用户摘要只放本地，页面与接口均以后端校验为准 */
export const session = reactive<SessionState>(load())

function persist() {
  if (session.token) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify({
      token: session.token,
      expiresAt: session.expiresAt,
      user: session.user
    }))
  } else {
    localStorage.removeItem(STORAGE_KEY)
  }
}

export function setSession(token: string, expiresAt: string) {
  session.token = token
  session.expiresAt = expiresAt
  persist()
}

export function setUser(user: AuthUser | null) {
  session.user = user
  persist()
}

export function clearSession() {
  session.token = ''
  session.expiresAt = ''
  session.user = null
  persist()
}

export function hasRole(role: string): boolean {
  return session.user?.roles.includes(role) ?? false
}

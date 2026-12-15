import http from './http'

export interface HealthInfo {
  status: string
  application: string
  version: string
  serverTime: string
  profile: string
  javaVersion: string
}

export interface DbHealthInfo {
  connected: boolean
  database: string | null
  product: string | null
  productVersion: string | null
  tableCount: number
  checkedAt: string
  latencyMs: number
  message: string | null
}

export interface ConfigCheckInfo {
  activeProfile: string
  timeZone: string
  deepseekApiKeyPresent: boolean
  deepseekModel: string
  deepseekBaseUrl: string
  jwtSecretPresent: boolean
  passwordSecretPresent: boolean
  passwordKeyId: string
  wechatAppIdPresent: boolean
  wechatAppSecretPresent: boolean
  note: string
}

export interface RoomTypeRule {
  typeCode: string
  typeName: string
  requiresApproval: boolean
  maxDurationMinutes: number
  slotMinutes: number
  maxAdvanceDays: number
  dailyLimit: number | null
  cancelBeforeMinutes: number
  passwordEarlyMinutes: number
  checkinDeadlineMinutes: number
  receiptTtlSeconds: number
}

export interface BookingRules {
  restStart: string
  restEnd: string
  policyVersion: number
  policyUpdatedAt: string
  roomTypes: RoomTypeRule[]
  pendingNote: string
  queriedAt: string
}

export const fetchHealth = () => http.get<never, HealthInfo>('/health')
export const fetchDbHealth = () => http.get<never, DbHealthInfo>('/health/db')
export const fetchConfigCheck = () => http.get<never, ConfigCheckInfo>('/system/config-check')
export const fetchBookingRules = () => http.get<never, BookingRules>('/system/rules')

import http from './http'
import type { PageData } from './user'

export interface ViolationVo {
  id: string
  reservationId: string
  type: string
  status: 'ACTIVE' | 'REVOKED'
  occurredAt: string
  handledAt: string | null
  handlingReason: string | null
}

export const listViolations = (params: { page: number; pageSize: number }) =>
  http.get<never, PageData<ViolationVo>>('/violations', { params })

import http from './http'
import type { PageData } from './user'

export type { PageData }

export interface UnlockRecordVo {
  requestId: string
  roomId: string
  eventType: string
  outcome: string
  occurredAt: string
}

export const listUnlockRecords = (params: { page: number; pageSize: number; reservationId?: string }) =>
  http.get<never, PageData<UnlockRecordVo>>('/unlock-records', { params })

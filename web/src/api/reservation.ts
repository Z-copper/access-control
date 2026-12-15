import http from './http'
import type { PageData } from './user'

export type { PageData }

export interface ReservationVo {
  id: string
  roomId: string
  roomName: string | null
  roomType: string | null
  startAt: string
  plannedEndAt: string
  occupancyEndAt: string
  actualEndAt: string | null
  status: 'PENDING' | 'IN_USE' | 'COMPLETED' | 'CANCELLED' | 'NO_SHOW' | 'REVIEW'
  cancelDeadlineAt: string
}

export interface PasswordVo {
  password: string
  validFrom: string
  validUntil: string
}

export interface CancelResultVo {
  reservationId: string
  status: string
  cancelledAt: string | null
}

export interface FinishResultVo {
  reservationId: string
  status: string
  actualEndAt: string
  occupancyEndAt: string
}

/** 生成 16—64 个 ASCII 字符的幂等键（同一业务请求重试时复用同一个键）。 */
export function newIdempotencyKey(): string {
  const c = globalThis.crypto as Crypto | undefined
  if (c && typeof c.randomUUID === 'function') {
    return 'idem-' + c.randomUUID().replace(/-/g, '')
  }
  return 'idem-' + Date.now().toString(16) + Math.random().toString(16).slice(2) + Math.random().toString(16).slice(2)
}

export const listReservations = (params: { page: number; pageSize: number; status?: string }) =>
  http.get<never, PageData<ReservationVo>>('/reservations', { params })

export const getReservation = (id: string) =>
  http.get<never, ReservationVo>(`/reservations/${id}`)

export const createReservation = (
  payload: { roomId: number; startAt: string; endAt: string },
  idempotencyKey: string
) => http.post<never, ReservationVo>('/reservations', payload, {
  headers: { 'Idempotency-Key': idempotencyKey }
})

export const cancelReservation = (id: string, reason: string, idempotencyKey: string) =>
  http.post<never, CancelResultVo>(`/reservations/${id}/cancel`, { reason }, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

export const getReservationPassword = (id: string) =>
  http.get<never, PasswordVo>(`/reservations/${id}/password`)

/** 提前结束使用：重复调用不改变真实结束时间与释放边界。 */
export const finishReservation = (id: string) =>
  http.post<never, FinishResultVo>(`/reservations/${id}/finish`)

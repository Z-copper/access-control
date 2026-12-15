import http from './http'
import type { PageData } from './user'
import { newIdempotencyKey } from './reservation'

export type { PageData }
export { newIdempotencyKey }

export interface GroupApplicationVo {
  id: string
  roomId: string
  roomName: string | null
  applicantName: string | null
  groupName: string
  eventName: string
  expectedPeople: number
  startAt: string
  endAt: string
  status: 'PENDING' | 'APPROVED' | 'REJECTED' | 'WITHDRAWN' | 'CANCELLED' | 'COMPLETED'
  reviewComment: string | null
  reservationId: string | null
  createdAt: string
}

export interface GroupApplicationPayload {
  roomId: number
  groupName: string
  eventName: string
  expectedPeople: number
  startAt: string
  endAt: string
}

export const listGroupApplications = (params: { page: number; pageSize: number; status?: string }) =>
  http.get<never, PageData<GroupApplicationVo>>('/group-applications', { params })

export const createGroupApplication = (payload: GroupApplicationPayload, idempotencyKey: string) =>
  http.post<never, GroupApplicationVo>('/group-applications', payload, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

export const updateGroupApplication = (id: string, payload: GroupApplicationPayload, idempotencyKey: string) =>
  http.put<never, GroupApplicationVo>(`/group-applications/${id}`, payload, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

export const reviewGroupApplication = (
  id: string,
  payload: { decision: 'APPROVE' | 'REJECT'; comment?: string },
  idempotencyKey: string
) => http.post<never, GroupApplicationVo>(`/group-applications/${id}/review`, payload, {
  headers: { 'Idempotency-Key': idempotencyKey }
})

export const cancelGroupApplication = (id: string, reason: string, idempotencyKey: string) =>
  http.post<never, { id: string; status: string }>(`/group-applications/${id}/cancel`, { reason }, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

import http from './http'
import type { PageData } from './user'

export interface ReviewVo {
  reviewId: string
  reservationId: string
  roomId: string | null
  roomName: string | null
  reasonCode: string
  status: 'OPEN' | 'RESOLVED'
  openedAt: string
  resolutionCode: string | null
  resolutionNote: string | null
  resolvedAt: string | null
}

export interface ReviewResolveVo {
  reviewId: string
  status: string
  reservationStatus: string
}

export const listReviews = (params: { page: number; pageSize: number; status?: string }) =>
  http.get<never, PageData<ReviewVo>>('/admin/reservation-reviews', { params })

export const resolveReview = (
  id: string,
  payload: { resolutionCode: 'CHECKIN_CONFIRMED' | 'NO_SHOW' | 'EXEMPT'; resolutionNote: string },
  idempotencyKey: string
) => http.post<never, ReviewResolveVo>(`/admin/reservation-reviews/${id}/resolve`, payload, {
  headers: { 'Idempotency-Key': idempotencyKey }
})

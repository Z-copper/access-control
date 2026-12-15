import http from './http'

export interface AiAnswerVo {
  answer: string
  source: 'RULES' | 'MY_RESERVATIONS' | 'MY_VIOLATIONS'
  queriedAt: string
  items: Array<Record<string, unknown>>
  degraded: boolean
}

export interface AiCandidateVo {
  roomId: string
  roomName: string
  roomCode: string
  buildingName: string
  capacity: number
}

export interface AiDraftVo {
  status: 'NEEDS_INFO' | 'PENDING' | 'CONFIRMED' | 'EXPIRED' | 'CANCELLED'
  missingFields: string[]
  draftId: string | null
  expiresAt: string | null
  candidates: AiCandidateVo[] | null
  roomType: string | null
  desiredStartAt: string | null
  desiredEndAt: string | null
}

export interface AiDraftPayload {
  message: string
  roomType?: string
  desiredStartAt?: string
  desiredEndAt?: string
}

export interface AiReservationDraftConfirmPayload {
  roomId: number
  startAt: string
  endAt: string
  groupName?: string
  eventName?: string
  expectedPeople?: number
}

export interface AiConfirmVo {
  resultType: 'RESERVATION' | 'GROUP_APPLICATION'
  resultId: string
  status: string
}

export const chatAi = (payload: { message: string; intent?: string; page?: number; pageSize?: number }) =>
  http.post<never, AiAnswerVo>('/ai/chat', payload)

export const createAiDraft = (payload: AiDraftPayload, idempotencyKey: string) =>
  http.post<never, AiDraftVo>('/ai/reservation-drafts', payload, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

export const confirmAiDraft = (
  id: string,
  payload: AiReservationDraftConfirmPayload,
  idempotencyKey: string
) => http.post<never, AiConfirmVo>(`/ai/reservation-drafts/${id}/confirm`, payload, {
  headers: { 'Idempotency-Key': idempotencyKey }
})

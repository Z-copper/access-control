import http from './http'
import type { PageData } from './user'

export interface NotificationVo {
  id: string
  messageType: string
  messageText: string
  readAt: string | null
  createdAt: string
}

export const listNotifications = (params: { page: number; pageSize: number }) =>
  http.get<never, PageData<NotificationVo>>('/notifications', { params })

export const markNotificationRead = (id: string, idempotencyKey: string) =>
  http.put<never, { id: string; readAt: string }>(`/notifications/${id}/read`, undefined, {
    headers: { 'Idempotency-Key': idempotencyKey }
  })

import http from './http'
import type { PageData } from './user'

export type { PageData }

export interface RoomSummary {
  id: string
  buildingId: string
  buildingName: string | null
  roomType: 'STUDY' | 'ACTIVITY'
  roomCode: string
  roomName: string
  capacity: number
  status: 'OPEN' | 'CLOSED' | 'MAINTENANCE'
}

export interface LockItem {
  id: string
  deviceCode: string
  roomId: string | null
  roomName: string | null
  status: 'NORMAL' | 'FAULT' | 'OFFLINE' | 'DISABLED'
  lockedUntil: string | null
}

export interface RuleItem {
  id?: string
  weekday: number
  startTime: string
  endTime: string
  status: 'ENABLED' | 'DISABLED'
}

export interface ExceptionItem {
  id: string
  startAt: string
  endAt: string
  type: 'OPEN' | 'CLOSED'
  status: 'ACTIVE' | 'REVOKED'
  reason: string | null
  createdAt: string | null
  revokedAt: string | null
  revokeReason: string | null
}

export interface SlotItem {
  startAt: string
  endAt: string
  available: boolean
  reasonCode: string | null
}

export interface Schedule {
  date: string
  slots: SlotItem[]
}

export interface RoomCreatePayload {
  buildingId: number
  roomType: 'STUDY' | 'ACTIVITY'
  roomCode: string
  roomName: string
  capacity: number
}

export interface RoomUpdatePayload {
  roomName: string
  capacity: number
  status: 'OPEN' | 'CLOSED' | 'MAINTENANCE'
}

export const listRooms = (params: { page: number; pageSize: number; buildingId?: number; roomType?: string }) =>
  http.get<never, PageData<RoomSummary>>('/rooms', { params })

export const getRoom = (id: string) => http.get<never, RoomSummary>(`/rooms/${id}`)

export const getSchedule = (id: string, date: string) =>
  http.get<never, Schedule>(`/rooms/${id}/schedules`, { params: { date } })

export const createBuilding = (payload: { buildingCode: string; buildingName: string }) =>
  http.post<never, { id: string; status: string }>('/admin/buildings', payload)

export const createRoom = (payload: RoomCreatePayload) =>
  http.post<never, RoomSummary>('/admin/rooms', payload)

export const updateRoom = (id: string, payload: RoomUpdatePayload) =>
  http.put<never, RoomSummary>(`/admin/rooms/${id}`, payload)

export const listLocks = (params: { page: number; pageSize: number; buildingId?: number }) =>
  http.get<never, PageData<LockItem>>('/admin/locks', { params })

export const createLock = (payload: { deviceCode: string; status?: string }) =>
  http.post<never, { id: string; deviceCode: string; status: string }>('/admin/locks', payload)

export const bindLock = (id: string, roomId: number | null) =>
  http.put<never, LockItem>(`/admin/locks/${id}/binding`, { roomId })

export const updateLockStatus = (id: string, status: string, reason: string) =>
  http.put<never, LockItem>(`/admin/locks/${id}/status`, { status, reason })

export const getOpeningRules = (roomId: string) =>
  http.get<never, { rules: RuleItem[] }>(`/admin/rooms/${roomId}/opening-rules`)

export const replaceOpeningRules = (roomId: string, rules: RuleItem[]) =>
  http.put<never, { rules: RuleItem[] }>(`/admin/rooms/${roomId}/opening-rules`, { rules })

export const listExceptions = (roomId: string, params: { page: number; pageSize: number; from?: string; to?: string }) =>
  http.get<never, PageData<ExceptionItem>>(`/admin/rooms/${roomId}/exceptions`, { params })

export const createException = (roomId: string,
  payload: { startAt: string; endAt: string; type: 'OPEN' | 'CLOSED'; reason: string }) =>
  http.post<never, ExceptionItem>(`/admin/rooms/${roomId}/exceptions`, payload)

export const revokeException = (id: string, reason: string) =>
  http.post<never, ExceptionItem>(`/admin/room-exceptions/${id}/revoke`, { reason })

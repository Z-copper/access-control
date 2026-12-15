import http from './http'

export interface PageData<T> {
  total: number
  rows: T[]
}

export interface UserSummary {
  id: string
  username: string
  displayName: string
  studentNumber: string | null
  status: 'ENABLED' | 'DISABLED'
  roles: string[]
  createdAt: string | null
}

export interface RoleItem {
  code: string
  name: string
  status: string
}

export interface BuildingItem {
  id: string
  code: string
  name: string
  status: string
}

export interface UserCreatePayload {
  username: string
  displayName: string
  initialPassword: string
  studentNumber?: string
  roleCodes: string[]
}

export const listUsers = (params: { page: number; pageSize: number; username?: string }) =>
  http.get<never, PageData<UserSummary>>('/admin/users', { params })

export const createUser = (payload: UserCreatePayload) =>
  http.post<never, { id: string; status: string }>('/admin/users', payload)

export const updateUserStatus = (id: string, status: 'ENABLED' | 'DISABLED') =>
  http.put<never, { id: string; status: string }>(`/admin/users/${id}/status`, { status })

export const replaceUserRoles = (id: string, roleCodes: string[]) =>
  http.put<never, { id: string; roleCodes: string[] }>(`/admin/users/${id}/role`, { roleCodes })

export const getUserBuildings = (id: string) =>
  http.get<never, { userId: string; buildingIds: string[] }>(`/admin/users/${id}/buildings`)

export const replaceUserBuildings = (id: string, buildingIds: number[]) =>
  http.put<never, { userId: string; buildingIds: string[] }>(`/admin/users/${id}/buildings`, { buildingIds })

export const listRoles = () =>
  http.get<never, { roles: RoleItem[] }>('/admin/roles')

export const listBuildings = (params: { page: number; pageSize: number }) =>
  http.get<never, PageData<BuildingItem>>('/admin/buildings', { params })

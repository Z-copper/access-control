import { request } from './request'

export function getToken() {
  return uni.getStorageSync('token') || ''
}

export function getUser() {
  try {
    return uni.getStorageSync('user') || null
  } catch (e) {
    return null
  }
}

export function setSession(token, user) {
  uni.setStorageSync('token', token)
  if (user) {
    uni.setStorageSync('user', user)
  }
}

export function clearSession() {
  uni.removeStorageSync('token')
  uni.removeStorageSync('user')
}

export async function fetchMe() {
  const me = await request({ url: '/users/me' })
  uni.setStorageSync('user', me)
  return me
}

export function goLogin() {
  uni.reLaunch({ url: '/pages/login/login' })
}

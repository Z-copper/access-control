<template>
  <view class="page">
    <view class="card">
      <view class="title">校园空间预约 · 学生端</view>
      <view v-if="user" class="line">当前账号：{{ user.displayName || user.username }}</view>
      <view v-if="user" class="line">角色：{{ (user.roles || []).join('、') }}</view>
      <view class="line">服务状态：{{ healthText }}</view>
      <view class="line" v-if="health.serverTime">服务器时间：{{ health.serverTime }}</view>
      <view class="line error" v-if="errorText">{{ errorText }}</view>
      <button class="btn" type="primary" @click="goRooms">房间与时段</button>
      <button class="btn" type="success" @click="goReservations">我的预约</button>
      <button class="btn" type="default" @click="handleLogout">退出登录</button>
      <view class="hint">自习间可在线预约；活动室请到电脑端提交团体申请并由管理员审核。</view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request } from '@/common/request'
import { clearSession, fetchMe, getToken, goLogin } from '@/common/session'

const user = ref(null)
const health = ref({})
const errorText = ref('')
const healthText = computed(() => {
  if (health.value.status) {
    return health.value.status
  }
  return errorText.value ? '连接失败' : '检测中…'
})

async function load() {
  errorText.value = ''
  try {
    health.value = await request({ url: '/health' })
  } catch (error) {
    health.value = {}
  }
  try {
    user.value = await fetchMe()
  } catch (error) {
    user.value = null
    errorText.value = error.message || '登录状态已失效'
  }
}

function goRooms() {
  uni.navigateTo({ url: '/pages/rooms/rooms' })
}

function goReservations() {
  uni.switchTab({ url: '/pages/reservations/reservations' })
}

async function handleLogout() {
  try {
    await request({ url: '/auth/logout', method: 'POST' })
  } catch (error) {
    // 退出接口失败也清理本地登录态
  }
  clearSession()
  uni.showToast({ title: '已退出登录', icon: 'none' })
  setTimeout(goLogin, 400)
}

onShow(() => {
  if (!getToken()) {
    goLogin()
    return
  }
  load()
})
</script>

<style>
.page {
  padding: 24rpx;
}
.card {
  background: #ffffff;
  border-radius: 16rpx;
  padding: 28rpx;
}
.title {
  font-size: 34rpx;
  font-weight: 600;
  margin-bottom: 16rpx;
}
.line {
  font-size: 26rpx;
  color: #606266;
  margin-bottom: 8rpx;
}
.error {
  color: #f56c6c;
}
.btn {
  margin-top: 20rpx;
}
.hint {
  margin-top: 18rpx;
  font-size: 24rpx;
  color: #909399;
}
</style>

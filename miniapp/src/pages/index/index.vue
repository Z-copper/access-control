<template>
  <view class="page">
    <view class="card">
      <view class="title">第五阶段骨架</view>
      <view class="line">后端地址：{{ baseUrl }}</view>
      <view class="line">服务状态：{{ statusText }}</view>
      <view class="line" v-if="health.serverTime">服务器时间：{{ health.serverTime }}</view>
      <view class="line" v-if="health.version">服务版本：{{ health.version }}</view>
      <view class="line error" v-if="errorText">连接失败：{{ errorText }}</view>
      <button class="btn" type="primary" :loading="loading" @click="checkHealth">测试后端连通</button>
      <view class="hint">进入页面自动检测一次后端连通；学生预约、取消、本人密码与提前结束页面在第六阶段实现。</view>
    </view>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { API_BASE_URL } from '@/common/config'
import { request } from '@/common/request'

const baseUrl = API_BASE_URL
const loading = ref(false)
const health = ref({})
const errorText = ref('')

const statusText = computed(() => {
  if (loading.value) {
    return '检测中…'
  }
  if (health.value.status) {
    return health.value.status
  }
  return errorText.value ? '连接失败' : '未获取'
})

async function checkHealth() {
  loading.value = true
  errorText.value = ''
  try {
    health.value = await request({ url: '/health' })
  } catch (error) {
    health.value = {}
    errorText.value = (error.message || '未知错误') + (error.traceId ? '（traceId ' + error.traceId + '）' : '')
  } finally {
    loading.value = false
  }
}

onShow(() => {
  checkHealth()
})

// 兜底：部分运行环境首次进入页面时 onShow 可能延迟或未触发，直接检测一次
checkHealth()
</script>

<style>
.page {
  padding: 24rpx;
}
.card {
  background: #ffffff;
  border-radius: 12rpx;
  padding: 24rpx;
}
.title {
  font-size: 32rpx;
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
  word-break: break-all;
}
.btn {
  margin-top: 24rpx;
}
.hint {
  margin-top: 16rpx;
  font-size: 24rpx;
  color: #909399;
}
</style>

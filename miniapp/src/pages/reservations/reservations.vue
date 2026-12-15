<template>
  <view class="page">
    <view class="card">
      <view class="title">我的预约</view>
      <view v-if="errorText" class="line error">{{ errorText }}</view>
      <view v-if="rows.length === 0" class="line">暂无预约记录</view>
      <view v-for="row in rows" :key="row.id" class="item">
        <view class="item-head">
          <text class="room-name">{{ row.roomName || '房间' }}</text>
          <text class="status">{{ statusLabel(row.status) }}</text>
        </view>
        <view class="line">预约号：{{ row.id }}</view>
        <view class="line">{{ shortTime(row.startAt) }} ~ {{ shortTime(row.plannedEndAt) }}</view>
        <view class="line">取消截止：{{ shortTime(row.cancelDeadlineAt) }}</view>
        <view class="actions">
          <button v-if="row.status === 'PENDING' || row.status === 'IN_USE'" class="mini-btn" size="mini"
            @click="viewPassword(row)">查看密码</button>
          <button v-if="row.status === 'PENDING'" class="mini-btn" size="mini" type="warn"
            @click="cancel(row)">取消预约</button>
          <button v-if="row.status === 'IN_USE'" class="mini-btn" size="mini" type="primary"
            @click="finish(row)">提前结束</button>
        </view>
      </view>
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request } from '@/common/request'
import { getToken, goLogin } from '@/common/session'
import { RESERVATION_STATUS, errorText as formatError, newIdempotencyKey, shortTime } from '@/common/util'

const rows = ref([])
const errorText = ref('')

function statusLabel(status) {
  return RESERVATION_STATUS[status] || status
}

async function load() {
  errorText.value = ''
  try {
    const data = await request({ url: '/reservations', data: { page: 1, pageSize: 50 } })
    rows.value = data.rows || []
  } catch (error) {
    errorText.value = formatError(error)
  }
}

function viewPassword(row) {
  request({ url: '/reservations/' + row.id + '/password' }).then((data) => {
    uni.showModal({
      title: '预约密码', showCancel: false,
      content: '密码：' + data.password + '\n生效：' + shortTime(data.validFrom) + '\n失效：' + shortTime(data.validUntil) +
        '\n仅本人使用，请勿告知他人。'
    })
  }).catch((error) => {
    uni.showToast({ title: formatError(error).slice(0, 60), icon: 'none' })
  })
}

function cancel(row) {
  uni.showModal({
    title: '取消预约', content: '确定取消该预约吗？取消后密码立即失效。', confirmText: '确定取消', cancelText: '返回',
    success: (result) => {
      if (!result.confirm) {
        return
      }
      request({
        url: '/reservations/' + row.id + '/cancel', method: 'POST', data: { reason: '本人取消' },
        header: { 'Idempotency-Key': newIdempotencyKey() }
      }).then(() => {
        uni.showToast({ title: '已取消', icon: 'success' })
        load()
      }).catch((error) => {
        uni.showToast({ title: formatError(error).slice(0, 60), icon: 'none', duration: 2500 })
      })
    }
  })
}

function finish(row) {
  uni.showModal({
    title: '提前结束', content: '确定提前结束使用吗？结束后密码立即失效。', confirmText: '确认结束', cancelText: '返回',
    success: (result) => {
      if (!result.confirm) {
        return
      }
      request({ url: '/reservations/' + row.id + '/finish', method: 'POST' }).then(() => {
        uni.showToast({ title: '已结束使用', icon: 'success' })
        load()
      }).catch((error) => {
        uni.showToast({ title: formatError(error).slice(0, 60), icon: 'none', duration: 2500 })
      })
    }
  })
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
  padding: 24rpx;
}
.title {
  font-size: 30rpx;
  font-weight: 600;
  margin-bottom: 16rpx;
}
.line {
  font-size: 26rpx;
  color: #606266;
  margin-bottom: 6rpx;
}
.error {
  color: #f56c6c;
}
.item {
  border: 1rpx solid #ebeef5;
  border-radius: 10rpx;
  padding: 18rpx;
  margin-bottom: 16rpx;
}
.item-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8rpx;
}
.room-name {
  font-size: 28rpx;
  font-weight: 600;
}
.status {
  font-size: 24rpx;
  color: #e6a23c;
}
.actions {
  display: flex;
  gap: 12rpx;
  margin-top: 12rpx;
}
.mini-btn {
  margin: 0;
}
</style>

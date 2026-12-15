<template>
  <view class="page">
    <view class="card">
      <view class="title">房间列表</view>
      <view v-if="rooms.length === 0" class="line">暂无可查看的房间</view>
      <view v-for="room in rooms" :key="room.id" class="room-item" :class="{ active: selected && selected.id === room.id }"
        @click="selectRoom(room)">
        <view class="room-head">
          <text class="room-name">{{ room.roomName }}（{{ room.roomCode }}）</text>
          <text class="tag">{{ room.roomType === 'ACTIVITY' ? '活动室' : '自习间' }}</text>
        </view>
        <view class="room-sub">{{ room.buildingName }} · 容量 {{ room.capacity }} 人 · {{ room.status === 'OPEN' ? '开放' : '不可用' }}</view>
      </view>
    </view>

    <view v-if="selected" class="card">
      <view class="title">{{ selected.roomName }} · 时段看板</view>
      <picker mode="date" :value="date" @change="onDateChange">
        <view class="pick">日期：{{ date }}（点击更换）</view>
      </picker>
      <view class="slots">
        <view v-for="slot in slots" :key="slot.startAt" class="slot" :class="{ ok: slot.available }">
          <view class="slot-time">{{ (slot.startAt || '').slice(11, 16) }}</view>
          <view class="slot-state">{{ slot.available ? '可预约' : reasonLabel(slot.reasonCode) }}</view>
        </view>
      </view>
    </view>

    <view v-if="selected && selected.roomType === 'STUDY'" class="card">
      <view class="title">预约自习间</view>
      <picker mode="selector" :range="timeOptions" :value="startIndex" @change="onStartChange">
        <view class="pick">开始时间：{{ timeOptions[startIndex] }}</view>
      </picker>
      <picker mode="selector" :range="timeOptions" :value="endIndex" @change="onEndChange">
        <view class="pick">结束时间：{{ timeOptions[endIndex] }}</view>
      </picker>
      <button class="btn" type="primary" :loading="booking" @click="submitBooking">提交预约</button>
      <view class="hint">预约日期：{{ date }}；可预约今天和明天；30 分钟粒度；单次最长 4 小时；每日最多 3 次。</view>
    </view>

    <view v-if="selected && selected.roomType === 'ACTIVITY'" class="card">
      <view class="line">活动室需提交团体申请并由管理员审核，请在电脑端「活动室申请」中提交。</view>
    </view>
  </view>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request } from '@/common/request'
import { getToken, goLogin } from '@/common/session'
import { errorText, newIdempotencyKey, showError, tomorrowStr } from '@/common/util'

const REASON_LABEL = {
  PAST: '已过去', BUILDING_DISABLED: '楼栋停用', ROOM_UNAVAILABLE: '房间不可用',
  LOCK_UNAVAILABLE: '门锁异常', EXCEPTION_CLOSED: '临时关闭', OCCUPIED: '已被预约', NO_OPEN_HOURS: '未开放'
}
const timeOptions = []
for (let minutes = 6 * 60; minutes <= 22 * 60; minutes += 30) {
  timeOptions.push(String(Math.floor(minutes / 60)).padStart(2, '0') + ':' + String(minutes % 60).padStart(2, '0'))
}

const rooms = ref([])
const selected = ref(null)
const date = ref(tomorrowStr())
const slots = ref([])
const startIndex = ref(timeOptions.indexOf('10:00'))
const endIndex = ref(timeOptions.indexOf('11:00'))
const booking = ref(false)
const idemKey = ref(newIdempotencyKey())

function reasonLabel(code) {
  return REASON_LABEL[code] || '不可预约'
}

async function loadRooms() {
  try {
    const data = await request({ url: '/rooms', data: { page: 1, pageSize: 100 } })
    rooms.value = data.rows || []
  } catch (error) {
    showError(error)
  }
}

async function loadSchedule() {
  if (!selected.value) {
    return
  }
  try {
    const data = await request({ url: '/rooms/' + selected.value.id + '/schedules', data: { date: date.value } })
    slots.value = data.slots || []
  } catch (error) {
    slots.value = []
    showError(error)
  }
}

function selectRoom(room) {
  selected.value = room
  idemKey.value = newIdempotencyKey()
  loadSchedule()
}

function onDateChange(event) {
  date.value = event.detail.value
  loadSchedule()
}

function onStartChange(event) {
  startIndex.value = Number(event.detail.value)
}

function onEndChange(event) {
  endIndex.value = Number(event.detail.value)
}

async function submitBooking() {
  if (!selected.value || !selected.value.id) {
    uni.showToast({ title: '请先选择房间', icon: 'none' })
    return
  }
  const start = timeOptions[startIndex.value]
  const end = timeOptions[endIndex.value]
  if (end <= start) {
    uni.showToast({ title: '结束时间必须晚于开始时间', icon: 'none' })
    return
  }
  booking.value = true
  try {
    await request({
      url: '/reservations', method: 'POST',
      data: {
        roomId: Number(selected.value.id),
        startAt: date.value + 'T' + start + ':00+08:00',
        endAt: date.value + 'T' + end + ':00+08:00'
      },
      header: { 'Idempotency-Key': idemKey.value }
    })
    uni.showToast({ title: '预约成功', icon: 'success' })
    idemKey.value = newIdempotencyKey()
    await loadSchedule()
  } catch (error) {
    showError(error)
  } finally {
    booking.value = false
  }
}

onShow(() => {
  if (!getToken()) {
    goLogin()
    return
  }
  loadRooms()
})

onMounted(() => {
  if (getToken()) {
    loadRooms()
  }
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
  margin-bottom: 20rpx;
}
.title {
  font-size: 30rpx;
  font-weight: 600;
  margin-bottom: 16rpx;
}
.line {
  font-size: 26rpx;
  color: #606266;
  margin-bottom: 8rpx;
}
.room-item {
  border: 1rpx solid #ebeef5;
  border-radius: 10rpx;
  padding: 18rpx;
  margin-bottom: 14rpx;
}
.room-item.active {
  border-color: #409eff;
  background: #ecf5ff;
}
.room-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.room-name {
  font-size: 28rpx;
  font-weight: 600;
}
.tag {
  font-size: 22rpx;
  color: #409eff;
}
.room-sub {
  font-size: 24rpx;
  color: #909399;
  margin-top: 6rpx;
}
.pick {
  border: 1rpx solid #dcdfe6;
  border-radius: 8rpx;
  padding: 14rpx 18rpx;
  margin-bottom: 14rpx;
  font-size: 26rpx;
}
.slots {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx;
}
.slot {
  width: 150rpx;
  border: 1rpx solid #ebeef5;
  border-radius: 8rpx;
  padding: 10rpx 0;
  text-align: center;
  background: #f5f7fa;
}
.slot.ok {
  border-color: #b3e19d;
  background: #f0f9eb;
}
.slot-time {
  font-size: 24rpx;
}
.slot-state {
  font-size: 20rpx;
  color: #909399;
}
.btn {
  margin-top: 10rpx;
}
.hint {
  margin-top: 14rpx;
  font-size: 22rpx;
  color: #909399;
}
</style>

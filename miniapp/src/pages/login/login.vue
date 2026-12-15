<template>
  <view class="page">
    <view class="card">
      <view class="title">登录 / 绑定</view>
      <view class="line">第五阶段仅保留页面骨架。</view>
      <view class="line">微信登录与账号绑定接口（/api/auth/wx-login、/api/auth/wx-bind）在第六阶段接入。</view>
      <button class="btn" type="default" @click="goHome">返回首页</button>
    </view>
  </view>
</template>

<script setup>
function goHome() {
  uni.switchTab({ url: '/pages/index/index' })
}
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
.btn {
  margin-top: 24rpx;
}
</style>

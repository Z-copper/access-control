<template>
  <view class="page">
    <view class="card">
      <view class="title">校园空间预约 · 学生端</view>
      <!-- #ifndef H5 -->
      <view class="hint">使用微信登录；首次登录需要绑定学号/用户名与密码。</view>
      <button class="btn" type="primary" :loading="loading" @click="wxLogin">微信一键登录</button>
      <view v-if="loginPhase || !loginError" class="hint">{{ loginPhase || '点击后将在此显示登录进度。' }}</view>
      <view v-if="loginError" class="login-error">{{ loginError }}</view>
      <view v-if="bindingRequired" class="bind">
        <view class="sub-title">绑定学生账号</view>
        <input class="input" v-model="username" placeholder="学号 / 用户名" />
        <input class="input" v-model="password" password placeholder="登录密码" />
        <button class="btn" type="success" :loading="loading" @click="bind">绑定并登录</button>
        <view class="hint">只能绑定学生账号；一个微信只能绑定一个账号。</view>
      </view>
      <!-- #endif -->
      <!-- #ifdef H5 -->
      <view class="hint">H5 调试登录（正式小程序请使用微信登录）。</view>
      <input class="input" v-model="debugUsername" placeholder="学号 / 用户名" />
      <input class="input" v-model="debugPassword" type="password" password placeholder="登录密码" />
      <button class="btn" type="primary" :loading="loading" @click="debugLogin">账号密码登录</button>
      <!-- #endif -->
    </view>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { request } from '@/common/request'
import { getToken, setSession } from '@/common/session'
import { errorText } from '@/common/util'

const loading = ref(false)
const loginError = ref('')
const loginPhase = ref('')
const bindingRequired = ref(false)
const bindingTicket = ref('')
const username = ref('')
const password = ref('')
// #ifdef H5
const debugUsername = ref('student1')
const debugPassword = ref('123456')
// #endif

function toastError(error) {
  const message = error?.message || error?.errMsg || errorText(error)
  loginError.value = message
  uni.showToast({ title: message.slice(0, 60), icon: 'none', duration: 2500 })
}

async function finishLogin(token) {
  setSession(token, null)
  const me = await request({ url: '/users/me' })
  setSession(token, me)
  uni.showToast({ title: '登录成功', icon: 'success' })
  setTimeout(() => {
    uni.switchTab({ url: '/pages/index/index' })
  }, 400)
}

// #ifndef H5
async function wxLogin() {
  if (loading.value) return
  loading.value = true
  loginError.value = ''
  loginPhase.value = '正在获取微信登录凭证…'
  try {
    const loginResult = await new Promise((resolve, reject) => {
      const timer = setTimeout(() => reject({ message: '获取微信登录凭证超时，请检查开发者工具的微信登录状态和网络后重试。' }), 12000)
      uni.login({
        provider: 'weixin',
        success: result => { clearTimeout(timer); resolve(result) },
        fail: error => { clearTimeout(timer); reject(error) }
      })
    })
    if (!loginResult || !loginResult.code) {
      throw { message: '未获取到微信登录 code，请重试' }
    }
    loginPhase.value = '正在连接登录服务…'
    const data = await request({ url: '/auth/wx-login', method: 'POST', data: { code: loginResult.code } })
    if (data.bindingRequired) {
      bindingRequired.value = true
      bindingTicket.value = data.bindingTicket || ''
      return
    }
    await finishLogin(data.token)
  } catch (error) {
    toastError(error)
  } finally {
    loading.value = false
    loginPhase.value = ''
  }
}

async function bind() {
  if (!username.value.trim() || !password.value) {
    uni.showToast({ title: '请输入账号和密码', icon: 'none' })
    return
  }
  loading.value = true
  loginError.value = ''
  try {
    const data = await request({
      url: '/auth/wx-bind', method: 'POST',
      data: { bindingTicket: bindingTicket.value, username: username.value.trim(), password: password.value }
    })
    await finishLogin(data.token)
  } catch (error) {
    toastError(error)
  } finally {
    loading.value = false
  }
}
// #endif

// #ifdef H5
async function debugLogin() {
  if (!debugUsername.value.trim() || !debugPassword.value) {
    uni.showToast({ title: '请输入账号和密码', icon: 'none' })
    return
  }
  loading.value = true
  loginError.value = ''
  try {
    const data = await request({
      url: '/auth/login', method: 'POST',
      data: { username: debugUsername.value.trim(), password: debugPassword.value }
    })
    await finishLogin(data.token)
  } catch (error) {
    toastError(error)
  } finally {
    loading.value = false
  }
}
// #endif

onShow(() => {
  if (getToken()) {
    uni.switchTab({ url: '/pages/index/index' })
  }
})
</script>

<style>
.page {
  padding: 40rpx 32rpx;
}
.card {
  background: #ffffff;
  border-radius: 16rpx;
  padding: 32rpx;
}
.title {
  font-size: 36rpx;
  font-weight: 600;
  margin-bottom: 20rpx;
}
.sub-title {
  font-size: 30rpx;
  font-weight: 600;
  margin: 24rpx 0 12rpx;
}
.input {
  border: 1rpx solid #dcdfe6;
  border-radius: 8rpx;
  padding: 16rpx 20rpx;
  margin-top: 16rpx;
  font-size: 28rpx;
}
.btn {
  margin-top: 24rpx;
}
.hint {
  font-size: 24rpx;
  color: #909399;
  margin-top: 12rpx;
}
.login-error {
  margin-top: 16rpx;
  color: #c62828;
  font-size: 25rpx;
  line-height: 1.5;
}
</style>

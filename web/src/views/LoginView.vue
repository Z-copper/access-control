<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '@/api/auth'
import { ApiError } from '@/api/http'

const router = useRouter()
const route = useRoute()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const errorMessage = ref('')
const traceId = ref('')

async function submit() {
  errorMessage.value = ''
  traceId.value = ''
  if (!form.username.trim() || !form.password) {
    errorMessage.value = '请输入用户名和密码'
    return
  }
  loading.value = true
  try {
    await login(form.username.trim(), form.password)
    ElMessage.success('登录成功')
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/rooms'
    await router.replace(redirect)
  } catch (error) {
    if (error instanceof ApiError) {
      errorMessage.value = error.message
      traceId.value = error.traceId ?? ''
    } else {
      errorMessage.value = '登录失败，请稍后重试'
    }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <el-card class="login-card" shadow="always">
      <template #header>
        <div class="login-title">校园空间预约与门禁管理系统</div>
        <div class="login-subtitle">学生 / 管理员登录</div>
      </template>
      <el-form label-position="top" @submit.prevent="submit">
        <el-form-item label="用户名">
          <el-input v-model="form.username" placeholder="请输入用户名" autocomplete="username"
            @keyup.enter="submit" />
        </el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password" show-password placeholder="请输入密码"
            autocomplete="current-password" @keyup.enter="submit" />
        </el-form-item>
        <el-alert v-if="errorMessage" type="error" :closable="false" show-icon class="block">
          <template #title>{{ errorMessage }}</template>
          <template #default v-if="traceId">traceId：{{ traceId }}</template>
        </el-alert>
        <el-button type="primary" class="submit-btn" :loading="loading" @click="submit">登录</el-button>
      </el-form>
      <div class="login-note">账号由系统管理员维护；登录后才可查看本人预约与密码。</div>
    </el-card>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: linear-gradient(135deg, #e8f1fb 0%, #f5f7fa 100%);
}
.login-card {
  width: 400px;
}
.login-title {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
}
.login-subtitle {
  margin-top: 4px;
  font-size: 13px;
  color: #909399;
}
.block {
  margin-bottom: 12px;
}
.submit-btn {
  width: 100%;
}
.login-note {
  margin-top: 14px;
  font-size: 12px;
  color: #909399;
  line-height: 1.6;
}
</style>

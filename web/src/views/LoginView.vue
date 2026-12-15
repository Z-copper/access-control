<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowRight, Lock, OfficeBuilding, User } from '@element-plus/icons-vue'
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
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : '/dashboard'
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
  <div class="login-screen">
    <div class="login-ambient ambient-one" />
    <div class="login-ambient ambient-two" />

    <div class="login-card">
      <div class="login-brand">
        <div class="login-mark">
          <el-icon :size="32"><OfficeBuilding /></el-icon>
        </div>
        <div class="login-name">Campus Space</div>
        <div class="login-tagline">校园空间预约与门禁管理系统</div>
      </div>

      <form class="login-form" @submit.prevent="submit">
        <label class="field">
          <span class="field-label">账号</span>
          <el-input
            v-model="form.username"
            size="large"
            placeholder="请输入用户名"
            autocomplete="username"
            @keyup.enter="submit"
          >
            <template #prefix>
              <el-icon><User /></el-icon>
            </template>
          </el-input>
        </label>

        <label class="field">
          <span class="field-label">密码</span>
          <el-input
            v-model="form.password"
            size="large"
            type="password"
            show-password
            placeholder="请输入密码"
            autocomplete="current-password"
            @keyup.enter="submit"
          >
            <template #prefix>
              <el-icon><Lock /></el-icon>
            </template>
          </el-input>
        </label>

        <el-alert v-if="errorMessage" type="error" :closable="false" show-icon class="login-error">
          <template #title>{{ errorMessage }}</template>
          <template #default v-if="traceId">traceId：{{ traceId }}</template>
        </el-alert>

        <el-button type="primary" size="large" class="submit-btn" :loading="loading" @click="submit">
          <span>登录</span>
          <el-icon class="submit-arrow"><ArrowRight /></el-icon>
        </el-button>
      </form>

      <div class="login-footer">
        <span>登录后可查看本人预约、密码与门禁记录</span>
        <span>账号由系统管理员维护</span>
      </div>
    </div>

    <div class="login-copyright">Campus Space · 校园空间预约与门禁管理系统</div>
  </div>
</template>

<style scoped>
.login-screen {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 26px;
  min-height: 100vh;
  padding: 36px 20px;
  overflow: hidden;
  background:
    radial-gradient(circle at 15% 15%, rgba(99, 102, 241, 0.12), transparent 28%),
    radial-gradient(circle at 85% 85%, rgba(16, 185, 129, 0.1), transparent 30%),
    linear-gradient(145deg, #f8fafc 0%, #eef2ff 52%, #ecfdf5 100%);
}

.login-screen::before {
  position: absolute;
  inset: 0;
  background-image: radial-gradient(rgba(100, 116, 139, 0.12) 0.7px, transparent 0.7px);
  background-size: 22px 22px;
  content: '';
  mask-image: linear-gradient(to bottom, rgba(0, 0, 0, 0.65), transparent 80%);
  pointer-events: none;
}

.login-ambient {
  position: absolute;
  border-radius: 50%;
  filter: blur(70px);
  opacity: 0.6;
  pointer-events: none;
}

.ambient-one {
  width: 460px;
  height: 460px;
  top: -170px;
  left: -150px;
  background: radial-gradient(circle, rgba(99, 102, 241, 0.32), transparent 66%);
}

.ambient-two {
  width: 420px;
  height: 420px;
  right: -170px;
  bottom: -190px;
  background: radial-gradient(circle, rgba(16, 185, 129, 0.24), transparent 66%);
}

.login-card {
  position: relative;
  z-index: 1;
  width: min(460px, 100%);
  padding: 46px 42px 32px;
  background: rgba(255, 255, 255, 0.96);
  border: 1px solid rgba(255, 255, 255, 0.8);
  border-radius: 28px;
  box-shadow:
    0 30px 80px rgba(15, 23, 42, 0.12),
    0 8px 22px rgba(15, 23, 42, 0.04);
}

.login-brand {
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.login-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 72px;
  height: 72px;
  margin-bottom: 18px;
  color: #ffffff;
  background: linear-gradient(135deg, #5b5bd6, #8b5cf6);
  border-radius: 24px;
  box-shadow: 0 18px 32px rgba(91, 91, 214, 0.3);
}

.login-name {
  color: var(--campus-text);
  font-size: 28px;
  font-weight: 900;
  letter-spacing: 0.06em;
  line-height: 1.1;
  text-transform: uppercase;
}

.login-tagline {
  margin-top: 10px;
  color: #64748b;
  font-size: 13px;
  line-height: 1.5;
}

.login-form {
  display: flex;
  flex-direction: column;
  gap: 18px;
  margin-top: 34px;
}

.field {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.field-label {
  color: #475569;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.login-form :deep(.el-input__wrapper) {
  min-height: 48px;
  padding: 1px 14px;
  background: #f8fafc;
  border-radius: 12px;
  box-shadow: 0 0 0 1px #e5e9f2 inset;
}

.login-form :deep(.el-input__wrapper.is-focus) {
  background: #ffffff;
  box-shadow: 0 0 0 1px var(--campus-primary) inset, 0 0 0 3px rgba(91, 91, 214, 0.1);
}

.login-form :deep(.el-input__prefix) {
  color: #94a3b8;
}

.login-error {
  margin: 0;
}

.submit-btn {
  width: 100%;
  height: 48px;
  margin-top: 4px;
  color: #ffffff;
  font-size: 15px;
  font-weight: 700;
  background: #10b981 !important;
  border: 0 !important;
  border-radius: 12px;
  box-shadow: 0 14px 26px rgba(16, 185, 129, 0.24);
}

.submit-btn:hover,
.submit-btn:focus {
  background: #0d9668 !important;
  box-shadow: 0 16px 28px rgba(16, 185, 129, 0.3);
}

.submit-arrow {
  margin-left: 8px;
}

.login-footer {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  margin-top: 26px;
  color: #94a3b8;
  font-size: 11px;
  line-height: 1.6;
  text-align: center;
}

.login-copyright {
  position: relative;
  z-index: 1;
  color: #94a3b8;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.08em;
}

@media (max-width: 520px) {
  .login-card {
    padding: 36px 24px 26px;
    border-radius: 24px;
  }

  .login-name {
    font-size: 24px;
  }
}
</style>

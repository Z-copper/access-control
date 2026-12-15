<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { hasRole, session } from '@/auth/session'
import { logout } from '@/api/auth'

const route = useRoute()
const router = useRouter()
const activeMenu = computed(() => route.path)
const isSystemAdmin = computed(() => hasRole('SYSTEM_ADMIN'))
const isStudent = computed(() => hasRole('STUDENT'))
const isAdmin = computed(() => hasRole('SYSTEM_ADMIN') || hasRole('ROOM_ADMIN'))
const roleLabel = (role: string) => {
  const labels: Record<string, string> = {
    STUDENT: '学生',
    ROOM_ADMIN: '房间管理员',
    SYSTEM_ADMIN: '系统管理员'
  }
  return labels[role] ?? role
}

async function handleLogout() {
  try {
    await logout()
  } catch {
    // 退出接口失败也清理本地登录态
  }
  ElMessage.success('已退出登录')
  await router.replace('/login')
}
</script>

<template>
  <el-container class="layout">
    <el-aside width="220px" class="layout-aside">
      <div class="brand">校园空间预约</div>
      <el-menu :default-active="activeMenu" router class="layout-menu">
        <el-menu-item index="/rooms"><span>房间与时段</span></el-menu-item>
        <el-menu-item index="/my-reservations"><span>我的预约</span></el-menu-item>
        <el-menu-item index="/unlock-records"><span>使用记录</span></el-menu-item>
        <el-menu-item index="/group-applications"><span>活动室申请</span></el-menu-item>
        <el-menu-item index="/violations"><span>违约记录</span></el-menu-item>
        <el-menu-item index="/notifications"><span>消息通知</span></el-menu-item>
        <el-menu-item v-if="isStudent" index="/ai-assistant"><span>AI 助手</span></el-menu-item>
        <el-menu-item index="/home"><span>连接自检</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/rooms"><span>房间管理</span></el-menu-item>
        <el-menu-item v-if="isSystemAdmin" index="/admin/buildings"><span>楼栋管理</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/locks"><span>门锁管理</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/group-applications"><span>申请审核</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/reservation-reviews"><span>预约复核</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/admin/room-rules"><span>开放规则与例外</span></el-menu-item>
        <el-menu-item v-if="isSystemAdmin" index="/admin/users"><span>用户管理</span></el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="layout-header">
        <div class="header-title">{{ (route.meta.title as string) ?? '' }}</div>
        <div class="header-user">
          <span class="user-name">{{ session.user?.displayName ?? session.user?.username ?? '未登录' }}</span>
          <el-tag v-for="role in session.user?.roles ?? []" :key="role" size="small" class="role-tag">
            {{ roleLabel(role) }}
          </el-tag>
          <el-button link type="primary" @click="handleLogout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="layout-main">
        <el-alert v-if="!session.user" type="warning" :closable="false" class="block"
          title="未能读取本人信息，请重新登录" />
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout { min-height: 100vh; }
.layout-aside { background: #ffffff; border-right: 1px solid #e4e7ed; }
.brand { height: 56px; line-height: 56px; text-align: center; font-size: 16px; font-weight: 600; color: #303133; border-bottom: 1px solid #e4e7ed; }
.layout-menu { border-right: none; }
.layout-header { display: flex; align-items: center; justify-content: space-between; background: #ffffff; border-bottom: 1px solid #e4e7ed; }
.header-title { font-size: 16px; font-weight: 600; color: #303133; }
.header-user { display: flex; align-items: center; gap: 8px; }
.user-name { font-size: 14px; color: #606266; }
.role-tag { margin-left: 2px; }
.layout-main { background: #f5f7fa; }
.block { margin-bottom: 16px; }
</style>

<script setup lang="ts">
import { computed, markRaw, nextTick, ref, watch, type Component } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import {
  Bell,
  Calendar,
  Clock,
  Connection,
  DocumentChecked,
  Expand,
  Finished,
  Grid,
  Lock,
  MagicStick,
  Odometer,
  OfficeBuilding,
  Setting,
  SwitchButton,
  Tickets,
  UserFilled,
  Warning
} from '@element-plus/icons-vue'
import { hasRole, session } from '@/auth/session'
import { logout } from '@/api/auth'

interface MenuItem {
  label: string
  path: string
  icon: Component
  visible: boolean
}

interface MenuGroup {
  label: string
  items: MenuItem[]
}

const route = useRoute()
const router = useRouter()
const sidebarOpen = ref(false)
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

const displayName = computed(() => session.user?.displayName ?? session.user?.username ?? '未登录')
const initials = computed(() => displayName.value.slice(0, 1).toUpperCase())
const roleText = computed(() => (session.user?.roles ?? []).map(roleLabel).join(' / '))
const headerTitle = computed(() => (route.meta.title as string | undefined) ?? '校园空间')
const headerSubtitle = computed(() => (route.meta.subtitle as string | undefined) ?? '')

function item(label: string, path: string, icon: Component, visible = true): MenuItem {
  return { label, path, icon: markRaw(icon), visible }
}

const menuGroups = computed<MenuGroup[]>(() =>
  [
    {
      label: '概览',
      items: [item('工作台', '/dashboard', Odometer)]
    },
    {
      label: '预约服务',
      items: [
        item('房间与时段', '/rooms', Calendar),
        item('我的预约', '/my-reservations', Tickets),
        item('使用记录', '/unlock-records', Clock),
        item('活动室申请', '/group-applications', OfficeBuilding),
        item('违约记录', '/violations', Warning)
      ]
    },
    {
      label: '智能与消息',
      items: [
        item('消息通知', '/notifications', Bell),
        item('AI 助手', '/ai-assistant', MagicStick, isStudent.value),
        item('连接自检', '/home', Connection)
      ]
    },
    {
      label: '空间管理',
      items: [
        item('房间管理', '/admin/rooms', Grid, isAdmin.value),
        item('楼栋管理', '/admin/buildings', OfficeBuilding, isSystemAdmin.value),
        item('门锁管理', '/admin/locks', Lock, isAdmin.value),
        item('开放规则与例外', '/admin/room-rules', Setting, isAdmin.value)
      ]
    },
    {
      label: '审核与用户',
      items: [
        item('申请审核', '/admin/group-applications', DocumentChecked, isAdmin.value),
        item('预约复核', '/admin/reservation-reviews', Finished, isAdmin.value),
        item('用户管理', '/admin/users', UserFilled, isSystemAdmin.value)
      ]
    }
  ]
    .map((group) => ({ ...group, items: group.items.filter((entry) => entry.visible) }))
    .filter((group) => group.items.length > 0)
)

const currentGroupLabel = computed(() => {
  for (const group of menuGroups.value) {
    if (group.items.some((entry) => entry.path === route.path)) return group.label
  }
  return ''
})

async function handleLogout() {
  try {
    await logout()
  } catch {
    // 退出接口失败也清理本地登录态
  }
  ElMessage.success('已退出登录')
  await router.replace('/login')
}

function keepActiveMenuVisible() {
  const menu = document.querySelector<HTMLElement>('.layout-menu')
  const active = menu?.querySelector<HTMLElement>('.el-menu-item.is-active')
  if (!menu || !active) return
  const menuRect = menu.getBoundingClientRect()
  const activeRect = active.getBoundingClientRect()
  if (activeRect.top < menuRect.top) {
    menu.scrollTop -= menuRect.top - activeRect.top + 8
  } else if (activeRect.bottom > menuRect.bottom) {
    menu.scrollTop += activeRect.bottom - menuRect.bottom + 8
  }
}

watch(
  () => route.fullPath,
  async () => {
    sidebarOpen.value = false
    await nextTick()
    keepActiveMenuVisible()
  },
  { immediate: true }
)
</script>

<template>
  <el-container class="layout">
    <div v-if="sidebarOpen" class="layout-overlay" @click="sidebarOpen = false" />

    <el-aside width="264px" class="layout-aside" :class="{ 'is-open': sidebarOpen }">
      <div class="brand">
        <div class="brand-mark">
          <el-icon :size="22"><OfficeBuilding /></el-icon>
        </div>
        <div class="brand-copy">
          <div class="brand-name">Campus Space</div>
          <div class="brand-sub">空间预约与门禁</div>
        </div>
      </div>

      <el-menu
        :default-active="activeMenu"
        router
        class="layout-menu"
        @select="sidebarOpen = false"
      >
        <el-menu-item-group v-for="group in menuGroups" :key="group.label">
          <template #title>
            <span class="menu-group-title">{{ group.label }}</span>
          </template>
          <el-menu-item v-for="entry in group.items" :key="entry.path" :index="entry.path">
            <el-icon class="menu-icon"><component :is="entry.icon" /></el-icon>
            <span>{{ entry.label }}</span>
          </el-menu-item>
        </el-menu-item-group>
      </el-menu>

      <div class="aside-footer">
        <span>Campus Space</span>
        <span>v1.0</span>
      </div>
    </el-aside>

    <el-container class="layout-main">
      <el-header class="layout-header">
        <div class="header-left">
          <button type="button" class="menu-toggle" aria-label="打开导航" @click="sidebarOpen = true">
            <el-icon :size="20"><Expand /></el-icon>
          </button>
          <div class="header-copy">
            <span v-if="currentGroupLabel" class="header-eyebrow">{{ currentGroupLabel }}</span>
            <h1 class="header-title">{{ headerTitle }}</h1>
            <p v-if="headerSubtitle" class="header-subtitle">{{ headerSubtitle }}</p>
          </div>
        </div>

        <div class="header-user">
          <div class="user-avatar">{{ initials }}</div>
          <div class="user-text">
            <span class="user-name">{{ displayName }}</span>
            <span class="user-roles">{{ roleText || '已登录' }}</span>
          </div>
          <el-button text class="logout-btn" @click="handleLogout">
            <el-icon><SwitchButton /></el-icon>
            <span>退出登录</span>
          </el-button>
        </div>
      </el-header>

      <el-main class="layout-main-content">
        <el-alert
          v-if="!session.user"
          type="warning"
          :closable="false"
          class="block"
          title="未能读取本人信息，请重新登录"
        />
        <RouterView />
      </el-main>
    </el-container>
  </el-container>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  background: var(--campus-bg);
}

.layout-overlay {
  position: fixed;
  inset: 0;
  z-index: 90;
  display: none;
  background: rgba(15, 23, 42, 0.38);
  backdrop-filter: blur(3px);
}

.layout-aside {
  position: sticky;
  top: 0;
  z-index: 100;
  display: flex;
  flex-direction: column;
  height: 100vh;
  padding: 0;
  overflow: hidden;
  background: var(--campus-surface);
  border-right: 1px solid var(--campus-border);
  box-shadow: 8px 0 30px rgba(15, 23, 42, 0.03);
}

.brand {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 0 0 auto;
  height: 84px;
  padding: 0 24px;
  border-bottom: 1px solid var(--campus-border-soft);
}

.brand-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 44px;
  height: 44px;
  color: #ffffff;
  background: linear-gradient(135deg, var(--campus-primary), #8b5cf6);
  border-radius: 14px;
  box-shadow: 0 10px 20px rgba(91, 91, 214, 0.28);
}

.brand-name {
  color: var(--campus-text);
  font-size: 20px;
  font-weight: 800;
  letter-spacing: -0.03em;
  line-height: 1;
}

.brand-sub {
  margin-top: 6px;
  color: var(--campus-primary);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.14em;
  line-height: 1;
}

.layout-menu {
  flex: 1 1 auto;
  min-height: 0;
  padding: 8px 14px 18px;
  overflow-y: auto;
  border-right: none;
  background: transparent;
}

.layout-menu :deep(.el-menu-item-group__title) {
  padding: 18px 12px 8px;
}

.menu-group-title {
  display: block;
  color: #94a3b8;
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.14em;
}

.layout-menu :deep(.el-menu-item) {
  height: 46px;
  margin: 2px 0;
  padding: 0 14px !important;
  color: #64748b;
  font-size: 14px;
  font-weight: 600;
  line-height: 46px;
  border-radius: 12px;
  transition: color 0.18s ease, background 0.18s ease, transform 0.18s ease;
}

.layout-menu :deep(.el-menu-item:hover) {
  color: var(--campus-primary-dark);
  background: #f8fafc;
}

.layout-menu :deep(.el-menu-item.is-active) {
  color: var(--campus-primary-dark);
  font-weight: 700;
  background: var(--campus-primary-soft);
}

.layout-menu :deep(.el-menu-item .el-icon) {
  width: 22px;
  margin-right: 9px;
  font-size: 19px;
}

.aside-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex: 0 0 auto;
  padding: 16px 24px;
  color: var(--campus-text-muted);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
  border-top: 1px solid var(--campus-border-soft);
}

.layout-main {
  min-width: 0;
  background: var(--campus-bg);
}

.layout-header {
  position: sticky;
  top: 0;
  z-index: 80;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  height: auto;
  padding: 22px 32px 14px;
  background: rgba(245, 247, 251, 0.9);
  border-bottom: 1px solid transparent;
  backdrop-filter: blur(16px);
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.menu-toggle {
  display: none;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  color: var(--campus-text);
  background: var(--campus-surface);
  border: 1px solid var(--campus-border);
  border-radius: 12px;
  cursor: pointer;
}

.header-copy {
  min-width: 0;
}

.header-eyebrow {
  display: block;
  margin-bottom: 4px;
  color: var(--campus-primary);
  font-size: 10px;
  font-weight: 800;
  letter-spacing: 0.16em;
  line-height: 1;
}

.header-title {
  margin: 0;
  color: var(--campus-text);
  font-size: 26px;
  font-weight: 800;
  letter-spacing: -0.035em;
  line-height: 1.15;
}

.header-subtitle {
  margin: 5px 0 0;
  color: var(--campus-text-muted);
  font-size: 13px;
  line-height: 1.5;
}

.header-user {
  display: flex;
  align-items: center;
  gap: 12px;
  flex: 0 0 auto;
}

.user-avatar {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: #ffffff;
  font-size: 15px;
  font-weight: 800;
  background: linear-gradient(135deg, #5b5bd6, #8b5cf6);
  border-radius: 50%;
  box-shadow: 0 8px 18px rgba(91, 91, 214, 0.22);
}

.user-text {
  display: flex;
  flex-direction: column;
  gap: 3px;
  max-width: 180px;
}

.user-name {
  overflow: hidden;
  color: var(--campus-text);
  font-size: 14px;
  font-weight: 700;
  line-height: 1.2;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.user-roles {
  color: var(--campus-text-muted);
  font-size: 11px;
  line-height: 1.2;
}

.logout-btn {
  height: 38px;
  padding: 0 14px;
  color: #475569 !important;
  font-size: 13px;
  font-weight: 600;
  background: #ffffff;
  border: 1px solid var(--campus-border) !important;
  border-radius: 12px;
  box-shadow: var(--campus-shadow-sm);
}

.logout-btn:hover {
  color: var(--campus-primary) !important;
  border-color: #cfd5ff !important;
  background: #f8f9ff;
}

.layout-main-content {
  padding: 6px 32px 34px;
}

@media (max-width: 1024px) {
  .layout-overlay {
    display: block;
  }

  .layout-aside {
    position: fixed;
    left: 0;
    top: 0;
    bottom: 0;
    width: 264px;
    transform: translateX(-100%);
    transition: transform 0.24s ease;
  }

  .layout-aside.is-open {
    transform: translateX(0);
  }

  .menu-toggle {
    display: inline-flex;
  }

  .layout-header {
    padding: 18px 20px 12px;
  }

  .layout-main-content {
    padding: 6px 20px 28px;
  }
}

@media (max-width: 720px) {
  .layout-header {
    align-items: flex-start;
    padding: 16px 16px 10px;
  }

  .header-title {
    font-size: 22px;
  }

  .header-subtitle {
    display: none;
  }

  .header-user {
    gap: 8px;
  }

  .user-text {
    display: none;
  }

  .logout-btn {
    height: 36px;
    padding: 0 10px;
  }

  .logout-btn span {
    display: none;
  }

  .layout-main-content {
    padding: 6px 14px 24px;
  }
}
</style>

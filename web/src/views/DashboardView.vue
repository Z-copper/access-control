<script setup lang="ts">
import { computed, markRaw, onMounted, ref, type Component } from 'vue'
import { useRouter } from 'vue-router'
import {
  ArrowRight,
  Calendar,
  CircleCheck,
  Clock,
  DocumentChecked,
  Finished,
  Lock,
  MagicStick,
  OfficeBuilding,
  Setting,
  Tickets,
  UserFilled
} from '@element-plus/icons-vue'
import { ApiError } from '@/api/http'
import { fetchHealth, type HealthInfo } from '@/api/system'
import { listLocks, listRooms, type LockItem, type RoomSummary } from '@/api/space'
import { listReservations, type ReservationVo } from '@/api/reservation'
import { listGroupApplications, type GroupApplicationVo } from '@/api/group'
import { listReviews } from '@/api/review'
import { listUsers } from '@/api/user'
import { hasRole, session } from '@/auth/session'
import TrendChart from '@/components/TrendChart.vue'
import type { TrendPoint } from '@/types/chart'

interface StatCard {
  label: string
  value: number
  hint: string
  icon: Component
  tone: 'indigo' | 'emerald' | 'amber' | 'rose' | 'sky'
}

interface QuickLink {
  label: string
  description: string
  path: string
  icon: Component
  tone: 'indigo' | 'emerald' | 'amber' | 'rose' | 'sky'
}

const router = useRouter()
const loading = ref(true)
const errors = ref<string[]>([])

const rooms = ref<RoomSummary[]>([])
const roomTotal = ref(0)
const reservations = ref<ReservationVo[]>([])
const reservationTotal = ref(0)
const locks = ref<LockItem[]>([])
const lockTotal = ref(0)
const groupApplications = ref<GroupApplicationVo[]>([])
const pendingApplications = ref<GroupApplicationVo[]>([])
const pendingApplicationTotal = ref(0)
const openReviewTotal = ref(0)
const userTotal = ref(0)
const health = ref<HealthInfo | null>(null)
const healthSettled = ref(false)

const isAdmin = computed(() => hasRole('SYSTEM_ADMIN') || hasRole('ROOM_ADMIN'))
const isSystemAdmin = computed(() => hasRole('SYSTEM_ADMIN'))

const icons = {
  building: markRaw(OfficeBuilding),
  lock: markRaw(Lock),
  documents: markRaw(DocumentChecked),
  finished: markRaw(Finished),
  user: markRaw(UserFilled),
  tickets: markRaw(Tickets),
  clock: markRaw(Clock),
  check: markRaw(CircleCheck),
  calendar: markRaw(Calendar),
  setting: markRaw(Setting),
  magic: markRaw(MagicStick)
}

const displayName = computed(() => session.user?.displayName ?? session.user?.username ?? '同学')
const roleLabel = (role: string) => {
  const labels: Record<string, string> = {
    STUDENT: '学生',
    ROOM_ADMIN: '房间管理员',
    SYSTEM_ADMIN: '系统管理员'
  }
  return labels[role] ?? role
}
const roleText = computed(() => (session.user?.roles ?? []).map(roleLabel).join(' / ') || '校园成员')
const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '夜深了'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})
const todayLabel = computed(() =>
  new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long'
  }).format(new Date())
)

const online = computed(() => health.value?.status?.toUpperCase() === 'UP')
const onlineLabel = computed(() => {
  if (!healthSettled.value) return '状态加载中'
  if (!health.value) return '服务状态未知'
  return online.value ? '系统在线' : '服务异常'
})

const openRoomCount = computed(() => rooms.value.filter((room) => room.status === 'OPEN').length)
const abnormalLockCount = computed(() => locks.value.filter((lock) => lock.status !== 'NORMAL').length)
const pendingCount = computed(() => reservations.value.filter((item) => item.status === 'PENDING').length)
const inUseCount = computed(() => reservations.value.filter((item) => item.status === 'IN_USE').length)
const completedCount = computed(() => reservations.value.filter((item) => item.status === 'COMPLETED').length)

const statCards = computed<StatCard[]>(() => {
  if (isAdmin.value) {
    const cards: StatCard[] = [
      {
        label: '房间总数',
        value: roomTotal.value,
        hint: `其中开放 ${openRoomCount.value} 间`,
        icon: icons.building,
        tone: 'indigo'
      },
      {
        label: '门锁设备',
        value: lockTotal.value,
        hint: `异常 ${abnormalLockCount.value} 台`,
        icon: icons.lock,
        tone: 'emerald'
      },
      {
        label: '待审核申请',
        value: pendingApplicationTotal.value,
        hint: '活动室申请',
        icon: icons.documents,
        tone: 'amber'
      },
      {
        label: '待复核',
        value: openReviewTotal.value,
        hint: '预约异常处理',
        icon: icons.finished,
        tone: 'rose'
      }
    ]
    if (isSystemAdmin.value) {
      cards.push({
        label: '注册用户',
        value: userTotal.value,
        hint: '学生与管理员',
        icon: icons.user,
        tone: 'sky'
      })
    }
    return cards
  }

  return [
    {
      label: '全部预约',
      value: reservationTotal.value,
      hint: '历史与当前',
      icon: icons.tickets,
      tone: 'indigo'
    },
    {
      label: '待使用',
      value: pendingCount.value,
      hint: '等待签到',
      icon: icons.clock,
      tone: 'amber'
    },
    {
      label: '使用中',
      value: inUseCount.value,
      hint: '正在使用',
      icon: icons.check,
      tone: 'emerald'
    },
    {
      label: '已完成',
      value: completedCount.value,
      hint: '按时完成',
      icon: icons.finished,
      tone: 'sky'
    }
  ]
})

const quickLinks = computed<QuickLink[]>(() => {
  if (isAdmin.value) {
    return [
      {
        label: '房间管理',
        description: '维护空间与开放状态',
        path: '/admin/rooms',
        icon: icons.building,
        tone: 'indigo'
      },
      {
        label: '申请审核',
        description: '处理活动室申请',
        path: '/admin/group-applications',
        icon: icons.documents,
        tone: 'amber'
      },
      {
        label: '门锁管理',
        description: '设备与房间绑定',
        path: '/admin/locks',
        icon: icons.lock,
        tone: 'emerald'
      },
      {
        label: '开放规则',
        description: '配置开放时段与例外',
        path: '/admin/room-rules',
        icon: icons.setting,
        tone: 'rose'
      }
    ]
  }

  return [
    {
      label: '预约房间',
      description: '浏览房间与可用时段',
      path: '/rooms',
      icon: icons.calendar,
      tone: 'indigo'
    },
    {
      label: '我的预约',
      description: '查看与取消当前预约',
      path: '/my-reservations',
      icon: icons.tickets,
      tone: 'amber'
    },
    {
      label: 'AI 助手',
      description: '咨询规则与生成预约草稿',
      path: '/ai-assistant',
      icon: icons.magic,
      tone: 'emerald'
    },
    {
      label: '使用记录',
      description: '查看门禁开锁回执',
      path: '/unlock-records',
      icon: icons.clock,
      tone: 'sky'
    }
  ]
})

const heroActions = computed(() =>
  isAdmin.value
    ? [
        { label: '处理申请', path: '/admin/group-applications' },
        { label: '预约复核', path: '/admin/reservation-reviews' }
      ]
    : [
        { label: '去预约房间', path: '/rooms' },
        { label: '打开 AI 助手', path: '/ai-assistant' }
      ]
)

const trendTitle = computed(() => (isAdmin.value ? '近 7 天活动室申请' : '近 7 天我的预约'))
const trendPoints = computed<TrendPoint[]>(() => {
  const now = new Date()
  const days: Array<{ key: string; label: string }> = []
  for (let offset = 6; offset >= 0; offset -= 1) {
    const date = new Date(now)
    date.setDate(now.getDate() - offset)
    const key = `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
    days.push({ key, label: `${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}` })
  }

  const source = isAdmin.value
    ? groupApplications.value.map((item) => item.createdAt)
    : reservations.value
        .filter((item) => item.status !== 'CANCELLED' && item.status !== 'NO_SHOW')
        .map((item) => item.startAt)

  return days.map((day) => ({
    label: day.label,
    value: source.filter((value) => value.slice(0, 10) === day.key).length
  }))
})
const trendTotal = computed(() => trendPoints.value.reduce((sum, point) => sum + point.value, 0))

const recentPending = computed(() =>
  pendingApplications.value
    .filter((item) => item.status === 'PENDING')
    .slice()
    .sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime())
    .slice(0, 4)
)

const upcomingReservations = computed(() =>
  reservations.value
    .filter(
      (item) =>
        item.status === 'IN_USE' ||
        (item.status === 'PENDING' && new Date(item.plannedEndAt).getTime() >= Date.now())
    )
    .slice()
    .sort((a, b) => new Date(a.startAt).getTime() - new Date(b.startAt).getTime())
    .slice(0, 4)
)

const reservationStatusLabel: Record<string, string> = {
  PENDING: '待使用',
  IN_USE: '使用中',
  COMPLETED: '已完成',
  CANCELLED: '已取消',
  NO_SHOW: '未到场',
  REVIEW: '复核中'
}
const reservationStatusType: Record<string, 'warning' | 'success' | 'info' | 'danger'> = {
  PENDING: 'warning',
  IN_USE: 'success',
  COMPLETED: 'info',
  CANCELLED: 'info',
  NO_SHOW: 'danger',
  REVIEW: 'warning'
}

function formatTime(value: string): string {
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', {
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }).format(date)
}

async function safe<T>(label: string, task: Promise<T>): Promise<T | null> {
  try {
    return await task
  } catch (error) {
    const detail = error instanceof ApiError ? error.message : '请求失败'
    errors.value.push(`${label}：${detail}`)
    return null
  }
}

async function load() {
  loading.value = true
  errors.value = []
  const tasks: Array<Promise<unknown>> = []

  tasks.push(
    safe('房间数据', listRooms({ page: 1, pageSize: 100 })).then((data) => {
      if (!data) return
      rooms.value = data.rows
      roomTotal.value = data.total
    })
  )
  tasks.push(
    safe('服务状态', fetchHealth()).then((data) => {
      if (data) health.value = data
      healthSettled.value = true
    })
  )

  if (isAdmin.value) {
    tasks.push(
      safe('活动室申请', listGroupApplications({ page: 1, pageSize: 100 })).then((data) => {
        if (data) groupApplications.value = data.rows
      })
    )
    tasks.push(
      safe('待审核申请', listGroupApplications({ page: 1, pageSize: 4, status: 'PENDING' })).then((data) => {
        if (!data) return
        pendingApplications.value = data.rows
        pendingApplicationTotal.value = data.total
      })
    )
    tasks.push(
      safe('预约复核', listReviews({ page: 1, pageSize: 1, status: 'OPEN' })).then((data) => {
        if (data) openReviewTotal.value = data.total
      })
    )
    tasks.push(
      safe('门锁数据', listLocks({ page: 1, pageSize: 100 })).then((data) => {
        if (!data) return
        locks.value = data.rows
        lockTotal.value = data.total
      })
    )
    if (isSystemAdmin.value) {
      tasks.push(
        safe('用户数据', listUsers({ page: 1, pageSize: 1 })).then((data) => {
          if (data) userTotal.value = data.total
        })
      )
    }
  } else {
    tasks.push(
      safe('预约数据', listReservations({ page: 1, pageSize: 100 })).then((data) => {
        if (!data) return
        reservations.value = data.rows
        reservationTotal.value = data.total
      })
    )
  }

  await Promise.all(tasks)
  loading.value = false
}

onMounted(load)
</script>

<template>
  <div v-loading="loading" class="dashboard page-stack">
    <el-alert
      v-if="errors.length"
      type="warning"
      :closable="false"
      show-icon
      title="部分数据加载失败"
      :description="errors.join('；')"
    />

    <section class="dashboard-hero">
      <div class="hero-copy">
        <div class="hero-eyebrow">{{ roleText }} · {{ todayLabel }}</div>
        <h2 class="hero-title">{{ greeting }}，{{ displayName }}</h2>
        <p class="hero-description">
          {{ isAdmin ? '欢迎回到 Campus Space 管理后台，这里是今天的空间运行概览。' : '欢迎使用 Campus Space，预约空间、查看时段与门禁记录都可以从这里开始。' }}
        </p>
        <div class="hero-actions">
          <el-button
            v-for="(action, index) in heroActions"
            :key="action.path"
            class="hero-button"
            :class="{ 'hero-button-primary': index === 0 }"
            @click="router.push(action.path)"
          >
            <span>{{ action.label }}</span>
            <el-icon><ArrowRight /></el-icon>
          </el-button>
        </div>
      </div>
      <div class="hero-side">
        <div class="hero-status" :class="{ 'is-offline': health && !online }">
          <span class="status-dot" />
          <span>{{ onlineLabel }}</span>
        </div>
        <div class="hero-panel">
          <div class="hero-panel-label">{{ isAdmin ? '待处理事项' : '我的预约' }}</div>
          <div class="hero-panel-value">
            {{ isAdmin ? pendingApplicationTotal + openReviewTotal : reservationTotal }}
          </div>
          <div class="hero-panel-sub">{{ isAdmin ? '申请与复核待处理' : `待使用 ${pendingCount} 条` }}</div>
        </div>
      </div>
    </section>

    <section class="stat-grid">
      <article
        v-for="card in statCards"
        :key="card.label"
        class="stat-card"
        :class="`tone-${card.tone}`"
      >
        <div class="stat-icon">
          <el-icon :size="22"><component :is="card.icon" /></el-icon>
        </div>
        <div class="stat-main">
          <div class="stat-label">{{ card.label }}</div>
          <div class="stat-value">{{ card.value }}</div>
          <div class="stat-hint">{{ card.hint }}</div>
        </div>
      </article>
    </section>

    <section class="dashboard-grid">
      <el-card class="trend-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">{{ trendTitle }}</div>
              <div class="card-subtitle">按日期统计，共 {{ trendTotal }} 条</div>
            </div>
            <span class="chart-badge">近 7 天</span>
          </div>
        </template>
        <TrendChart :points="trendPoints" :height="260" />
      </el-card>

      <el-card class="list-card">
        <template #header>
          <div class="card-header">
            <div>
              <div class="card-title">{{ isAdmin ? '待处理申请' : '即将开始' }}</div>
              <div class="card-subtitle">
                {{ isAdmin ? '最新的活动室申请' : '你最近的待使用与使用中预约' }}
              </div>
            </div>
            <button
              class="text-link"
              type="button"
              @click="router.push(isAdmin ? '/admin/group-applications' : '/my-reservations')"
            >
              查看全部
            </button>
          </div>
        </template>

        <template v-if="isAdmin">
          <div v-if="recentPending.length" class="item-list">
            <button
              v-for="item in recentPending"
              :key="item.id"
              class="list-item"
              type="button"
              @click="router.push('/admin/group-applications')"
            >
              <span class="list-item-mark">{{ item.groupName.slice(0, 1) }}</span>
              <span class="list-item-main">
                <span class="list-item-title">{{ item.eventName }}</span>
                <span class="list-item-meta">
                  {{ item.roomName ?? '活动室' }} · {{ formatTime(item.startAt) }}
                </span>
              </span>
              <el-tag type="warning" size="small">待审核</el-tag>
            </button>
          </div>
          <el-empty v-else description="暂无待处理申请" :image-size="72" />
        </template>

        <template v-else>
          <div v-if="upcomingReservations.length" class="item-list">
            <button
              v-for="item in upcomingReservations"
              :key="item.id"
              class="list-item"
              type="button"
              @click="router.push('/my-reservations')"
            >
              <span class="list-item-mark">{{ (item.roomName ?? '空').slice(0, 1) }}</span>
              <span class="list-item-main">
                <span class="list-item-title">{{ item.roomName ?? '未命名房间' }}</span>
                <span class="list-item-meta">
                  {{ formatTime(item.startAt) }} — {{ formatTime(item.plannedEndAt) }}
                </span>
              </span>
              <el-tag :type="reservationStatusType[item.status] ?? 'info'" size="small">
                {{ reservationStatusLabel[item.status] ?? item.status }}
              </el-tag>
            </button>
          </div>
          <el-empty v-else description="暂无即将开始的预约" :image-size="72" />
        </template>
      </el-card>
    </section>

    <section class="quick-grid">
      <button
        v-for="link in quickLinks"
        :key="link.path"
        class="quick-card"
        :class="`tone-${link.tone}`"
        type="button"
        @click="router.push(link.path)"
      >
        <span class="quick-icon">
          <el-icon :size="20"><component :is="link.icon" /></el-icon>
        </span>
        <span class="quick-copy">
          <span class="quick-title">{{ link.label }}</span>
          <span class="quick-desc">{{ link.description }}</span>
        </span>
        <el-icon class="quick-arrow"><ArrowRight /></el-icon>
      </button>
    </section>
  </div>
</template>

<style scoped>
.dashboard {
  position: relative;
}

.dashboard-hero {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 28px;
  padding: 30px 34px;
  color: #ffffff;
  background:
    radial-gradient(circle at 80% 20%, rgba(255, 255, 255, 0.18), transparent 32%),
    linear-gradient(135deg, #5b5bd6 0%, #6d5dfc 45%, #8b5cf6 100%);
  border-radius: 24px;
  box-shadow: 0 20px 46px rgba(91, 91, 214, 0.24);
}

.hero-copy {
  min-width: 0;
}

.hero-eyebrow {
  margin-bottom: 12px;
  color: rgba(255, 255, 255, 0.74);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
}

.hero-title {
  margin: 0;
  font-size: clamp(26px, 3vw, 34px);
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 1.2;
}

.hero-description {
  max-width: 560px;
  margin: 12px 0 20px;
  color: rgba(255, 255, 255, 0.78);
  font-size: 14px;
  line-height: 1.7;
}

.hero-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}

.hero-button {
  height: 40px;
  padding: 0 16px;
  color: #3b3b9e !important;
  font-weight: 700;
  background: #ffffff !important;
  border: 1px solid rgba(255, 255, 255, 0.3) !important;
  border-radius: 12px;
  box-shadow: none;
}

.hero-button-primary {
  color: #0b6b4f !important;
  background: #d8fbee !important;
}

.hero-button:hover {
  color: #2f2f80 !important;
  background: #f4f4ff !important;
}

.hero-side {
  display: flex;
  flex: 0 0 220px;
  flex-direction: column;
  justify-content: space-between;
  gap: 16px;
}

.hero-status {
  display: inline-flex;
  align-items: center;
  align-self: flex-start;
  gap: 8px;
  padding: 7px 12px;
  color: #0b6b4f;
  font-size: 12px;
  font-weight: 700;
  background: #d8fbee;
  border-radius: 999px;
}

.hero-status.is-offline {
  color: #7c4a03;
  background: #fff3d6;
}

.status-dot {
  width: 7px;
  height: 7px;
  background: #10b981;
  border-radius: 50%;
  box-shadow: 0 0 0 4px rgba(16, 185, 129, 0.18);
}

.is-offline .status-dot {
  background: #f59e0b;
  box-shadow: 0 0 0 4px rgba(245, 158, 11, 0.18);
}

.hero-panel {
  padding: 18px;
  background: rgba(255, 255, 255, 0.14);
  border: 1px solid rgba(255, 255, 255, 0.18);
  border-radius: 18px;
  backdrop-filter: blur(8px);
}

.hero-panel-label {
  color: rgba(255, 255, 255, 0.72);
  font-size: 11px;
  font-weight: 700;
  letter-spacing: 0.1em;
  text-transform: uppercase;
}

.hero-panel-value {
  margin-top: 10px;
  font-size: 34px;
  font-weight: 800;
  letter-spacing: -0.05em;
  line-height: 1;
}

.hero-panel-sub {
  margin-top: 8px;
  color: rgba(255, 255, 255, 0.74);
  font-size: 12px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
  gap: 16px;
}

.stat-card {
  display: flex;
  align-items: flex-start;
  gap: 16px;
  padding: 20px;
  background: var(--campus-surface);
  border: 1px solid var(--campus-border);
  border-radius: 18px;
  box-shadow: var(--campus-shadow-sm);
  transition: transform 0.18s ease, box-shadow 0.18s ease;
}

.stat-card:hover {
  box-shadow: var(--campus-shadow);
  transform: translateY(-2px);
}

.stat-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 46px;
  height: 46px;
  border-radius: 14px;
}

.stat-label {
  color: #64748b;
  font-size: 12px;
  font-weight: 700;
}

.stat-value {
  margin-top: 6px;
  color: var(--campus-text);
  font-size: 30px;
  font-weight: 800;
  letter-spacing: -0.04em;
  line-height: 1;
}

.stat-hint {
  margin-top: 8px;
  color: #94a3b8;
  font-size: 11px;
}

.tone-indigo .stat-icon,
.quick-card.tone-indigo .quick-icon {
  color: #5b5bd6;
  background: #eef0ff;
}

.tone-emerald .stat-icon,
.quick-card.tone-emerald .quick-icon {
  color: #0d9668;
  background: #d8fbee;
}

.tone-amber .stat-icon,
.quick-card.tone-amber .quick-icon {
  color: #b7790b;
  background: #fff3d6;
}

.tone-rose .stat-icon,
.quick-card.tone-rose .quick-icon {
  color: #c93d4d;
  background: #ffe4e8;
}

.tone-sky .stat-icon,
.quick-card.tone-sky .quick-icon {
  color: #0b82a6;
  background: #dff7ff;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.55fr) minmax(320px, 1fr);
  gap: 20px;
}

.trend-card,
.list-card {
  min-width: 0;
}

.card-title {
  color: var(--campus-text);
  font-size: 16px;
  font-weight: 800;
}

.card-subtitle {
  margin-top: 5px;
  color: #94a3b8;
  font-size: 12px;
  font-weight: 400;
}

.chart-badge {
  flex: 0 0 auto;
  padding: 6px 10px;
  color: #5b5bd6;
  font-size: 11px;
  font-weight: 700;
  background: #eef0ff;
  border-radius: 999px;
}

.text-link {
  flex: 0 0 auto;
  padding: 0;
  color: #5b5bd6;
  font-size: 12px;
  font-weight: 700;
  background: transparent;
  border: 0;
  cursor: pointer;
}

.text-link:hover {
  color: #4a4ac4;
}

.item-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.list-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 11px 12px;
  text-align: left;
  background: #fafbfd;
  border: 1px solid #f0f3f8;
  border-radius: 14px;
  cursor: pointer;
  transition: background 0.16s ease, border-color 0.16s ease;
}

.list-item:hover {
  background: #f5f2ff;
  border-color: #dedbff;
}

.list-item-mark {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  color: #5b5bd6;
  font-size: 13px;
  font-weight: 800;
  background: #eef0ff;
  border-radius: 10px;
}

.list-item-main {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.list-item-title {
  overflow: hidden;
  color: var(--campus-text);
  font-size: 13px;
  font-weight: 700;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.list-item-meta {
  overflow: hidden;
  color: #94a3b8;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.quick-card {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 16px;
  text-align: left;
  background: var(--campus-surface);
  border: 1px solid var(--campus-border);
  border-radius: 16px;
  box-shadow: var(--campus-shadow-sm);
  cursor: pointer;
  transition: transform 0.18s ease, box-shadow 0.18s ease, border-color 0.18s ease;
}

.quick-card:hover {
  border-color: #d9d6ff;
  box-shadow: var(--campus-shadow);
  transform: translateY(-2px);
}

.quick-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 40px;
  height: 40px;
  border-radius: 12px;
}

.quick-copy {
  display: flex;
  flex: 1 1 auto;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}

.quick-title {
  color: var(--campus-text);
  font-size: 13px;
  font-weight: 800;
}

.quick-desc {
  overflow: hidden;
  color: #94a3b8;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.quick-arrow {
  flex: 0 0 auto;
  color: #cbd5e1;
  font-size: 15px;
}

@media (max-width: 1180px) {
  .dashboard-grid {
    grid-template-columns: minmax(0, 1fr);
  }

  .quick-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 760px) {
  .dashboard-hero {
    flex-direction: column;
    padding: 24px;
  }

  .hero-side {
    flex: 0 0 auto;
    flex-direction: row;
    align-items: flex-end;
  }

  .hero-panel {
    flex: 1 1 auto;
    min-width: 0;
  }

  .hero-panel-value {
    font-size: 28px;
  }

  .quick-grid {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>

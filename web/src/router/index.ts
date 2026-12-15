import { createRouter, createWebHistory } from 'vue-router'
import { clearSession, session } from '@/auth/session'
import { me } from '@/api/auth'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    public?: boolean
    roles?: string[]
  }
}

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
      meta: { title: '登录', public: true }
    },
    {
      path: '/',
      component: () => import('@/layouts/MainLayout.vue'),
      redirect: '/rooms',
      children: [
        { path: 'rooms', name: 'rooms', component: () => import('@/views/RoomBrowseView.vue'), meta: { title: '房间与时段' } },
        { path: 'my-reservations', name: 'my-reservations', component: () => import('@/views/MyReservationsView.vue'), meta: { title: '我的预约' } },
        { path: 'unlock-records', name: 'unlock-records', component: () => import('@/views/UnlockRecordsView.vue'), meta: { title: '使用记录' } },
        { path: 'group-applications', name: 'group-applications', component: () => import('@/views/GroupApplicationsView.vue'), meta: { title: '活动室申请' } },
        { path: 'violations', name: 'violations', component: () => import('@/views/ViolationsView.vue'), meta: { title: '违约记录' } },
        { path: 'notifications', name: 'notifications', component: () => import('@/views/NotificationsView.vue'), meta: { title: '消息通知' } },
        { path: 'admin/group-applications', name: 'admin-group-applications', component: () => import('@/views/AdminGroupApplicationsView.vue'), meta: { title: '申请审核', roles: ['ROOM_ADMIN', 'SYSTEM_ADMIN'] } },
        { path: 'ai-assistant', name: 'ai-assistant', component: () => import('@/views/AiAssistantView.vue'), meta: { title: 'AI 助手', roles: ['STUDENT'] } },
        { path: 'admin/reservation-reviews', name: 'admin-reservation-reviews', component: () => import('@/views/AdminReviewsView.vue'), meta: { title: '预约复核', roles: ['ROOM_ADMIN', 'SYSTEM_ADMIN'] } },
        { path: 'home', name: 'home', component: () => import('@/views/HomeView.vue'), meta: { title: '连接自检' } },
        { path: 'admin/users', name: 'admin-users', component: () => import('@/views/UserManagementView.vue'), meta: { title: '用户管理', roles: ['SYSTEM_ADMIN'] } },
        { path: 'admin/buildings', name: 'admin-buildings', component: () => import('@/views/BuildingsView.vue'), meta: { title: '楼栋管理', roles: ['SYSTEM_ADMIN'] } },
        { path: 'admin/rooms', name: 'admin-rooms', component: () => import('@/views/RoomsAdminView.vue'), meta: { title: '房间管理', roles: ['ROOM_ADMIN', 'SYSTEM_ADMIN'] } },
        { path: 'admin/locks', name: 'admin-locks', component: () => import('@/views/LocksAdminView.vue'), meta: { title: '门锁管理', roles: ['ROOM_ADMIN', 'SYSTEM_ADMIN'] } },
        { path: 'admin/room-rules', name: 'admin-room-rules', component: () => import('@/views/RoomRulesView.vue'), meta: { title: '开放规则与例外', roles: ['ROOM_ADMIN', 'SYSTEM_ADMIN'] } }
      ]
    },
    {
      path: '/403',
      name: 'forbidden',
      component: () => import('@/views/ForbiddenView.vue'),
      meta: { title: '无权限', public: true }
    },
    {
      path: '/:pathMatch(.*)*',
      name: 'not-found',
      component: () => import('@/views/NotFoundView.vue'),
      meta: { title: '页面不存在', public: true }
    }
  ]
})

router.beforeEach(async (to) => {
  if (to.meta.public) {
    if (to.name === 'login' && session.token) {
      return '/rooms'
    }
    return true
  }
  if (!session.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (!session.user) {
    try {
      await me()
    } catch {
      clearSession()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }
  const roles = to.meta.roles
  if (roles && roles.length > 0) {
    const owned = session.user?.roles ?? []
    if (!roles.some((role) => owned.includes(role))) {
      return '/403'
    }
  }
  return true
})

router.afterEach((to) => {
  const title = to.meta.title
  document.title = title ? `${title} - 校园空间预约与门禁管理系统` : '校园空间预约与门禁管理系统'
})

export default router

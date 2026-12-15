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
      redirect: '/home',
      children: [
        {
          path: 'home',
          name: 'home',
          component: () => import('@/views/HomeView.vue'),
          meta: { title: '连接自检' }
        },
        {
          path: 'admin/users',
          name: 'admin-users',
          component: () => import('@/views/UserManagementView.vue'),
          meta: { title: '用户管理', roles: ['SYSTEM_ADMIN'] }
        }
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
      return '/home'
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

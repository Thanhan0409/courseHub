import { createRouter, createWebHistory } from 'vue-router'
import type { AccountRole } from '../models/account'
import { useAuthStore } from '../stores/auth'
import { authRoutes } from './auth-router'
import { publicRoutes } from './public-router'
import { quizRoutes } from './quiz-router'
import { studentRoutes } from './student-router'
import { teacherRoutes } from './teacher-router'

declare module 'vue-router' {
  interface RouteMeta {
    requiresAuth?: boolean
    mockPreview?: boolean
    allowedRoles?: AccountRole[]
  }
}

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [...authRoutes, ...studentRoutes, ...teacherRoutes, ...quizRoutes, ...publicRoutes],
})

router.beforeEach(async (to) => {
  if (to.meta.mockPreview) return true

  const auth = useAuthStore()
  const hasValidSession = await auth.ensureValidSession()

  if (to.meta.requiresAuth && !hasValidSession) {
    return { name: 'auth', replace: true }
  }

  if (to.meta.allowedRoles?.length) {
    const role = auth.account?.role
    if (!role || !to.meta.allowedRoles.includes(role)) {
      return { name: 'student-overview', query: { teacherRequired: '1' }, replace: true }
    }
  }

  if (to.name === 'auth' && hasValidSession) {
    return { name: 'student-overview', replace: true }
  }
})

if (typeof window !== 'undefined') {
  window.addEventListener('coursehub:auth-session-expired', () => {
    if (router.currentRoute.value.meta.requiresAuth) {
      void router.replace({ name: 'auth' })
    }
  })

  window.addEventListener('coursehub:auth-session-restored', () => {
    if (router.currentRoute.value.name === 'auth') {
      void router.replace({ name: 'student-overview' })
    }
  })
}

export default router

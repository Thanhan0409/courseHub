import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'
import { authRoutes } from './auth-router'
import { publicRoutes } from './public-router'
import { studentRoutes } from './student-router'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [...authRoutes, ...studentRoutes, ...publicRoutes],
})

router.beforeEach((to) => {
  const hasValidSession = useAuthStore().hasValidSession()

  if (to.meta.requiresAuth && !hasValidSession) {
    return { name: 'auth', replace: true }
  }

  if (to.name === 'auth' && hasValidSession) {
    return { name: 'student-overview', replace: true }
  }
})

export default router

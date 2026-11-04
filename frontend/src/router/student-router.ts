import type { RouteRecordRaw } from 'vue-router'

export const studentRoutes: RouteRecordRaw[] = [
  {
    path: '/student/overview',
    name: 'student-overview',
    component: () => import('../views/student/StudentOverviewView.vue'),
    meta: { requiresAuth: true },
  },
]

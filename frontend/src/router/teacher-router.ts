import type { RouteRecordRaw } from 'vue-router'

export const teacherRoutes: RouteRecordRaw[] = [
  {
    path: '/teacher/courses',
    name: 'teacher-courses-preview',
    component: () => import('../views/teacher/TeacherCoursesView.vue'),
    meta: { mockPreview: true },
  },
  {
    path: '/teacher/courses/:courseId',
    name: 'teacher-course-detail-preview',
    component: () => import('../views/teacher/TeacherCourseDetailView.vue'),
    meta: { mockPreview: true },
  },
]

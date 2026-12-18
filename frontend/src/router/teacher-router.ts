import type { RouteRecordRaw } from 'vue-router'

export const teacherRoutes: RouteRecordRaw[] = [
  {
    path: '/teacher',
    meta: { requiresAuth: true, allowedRoles: ['TEACHER', 'ADMIN'] },
    children: [
      {
        path: 'courses',
        name: 'teacher-courses',
        component: () => import('../views/teacher/TeacherCoursesView.vue'),
      },
      {
        path: 'courses/:courseId',
        name: 'teacher-course-detail',
        component: () => import('../views/teacher/TeacherCourseDetailView.vue'),
      },
      {
        path: 'courses/:courseId/lessons/:lessonId',
        name: 'teacher-lesson-detail-preview',
        component: () => import('../views/teacher/TeacherLessonDetailView.vue'),
      },
    ],
  },
]

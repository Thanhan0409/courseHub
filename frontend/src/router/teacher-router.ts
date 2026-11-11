import type { RouteRecordRaw } from 'vue-router'

export const teacherRoutes: RouteRecordRaw[] = [
  {
    path: '/teacher',
    meta: { mockPreview: true },
    children: [
      {
        path: 'courses',
        name: 'teacher-courses-preview',
        component: () => import('../views/teacher/TeacherCoursesView.vue'),
      },
      {
        path: 'courses/:courseId',
        name: 'teacher-course-detail-preview',
        component: () => import('../views/teacher/TeacherCourseDetailView.vue'),
      },
      {
        path: 'courses/:courseId/lessons/:lessonId',
        name: 'teacher-lesson-detail-preview',
        component: () => import('../views/teacher/TeacherLessonDetailView.vue'),
      }
    ]
  },
]

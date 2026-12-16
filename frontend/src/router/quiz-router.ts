import type { RouteRecordRaw } from 'vue-router'

export const quizRoutes: RouteRecordRaw[] = [
  {
    path: '/quiz',
    meta: { mockPreview: true },
    children: [
      {
        path: '',
        name: 'quiz-hub',
        component: () => import('../views/quiz/QuizHubView.vue'),
      },
      {
        path: 'ai-generator',
        name: 'quiz-ai-generator',
        component: () => import('../views/quiz/QuizAiGeneratorView.vue'),
      },
      {
        path: 'editor/:quizId',
        name: 'quiz-editor',
        component: () => import('../views/quiz/QuizEditorView.vue'),
      },
      {
        path: ':quizId',
        name: 'quiz-detail',
        component: () => import('../views/quiz/QuizDetailView.vue'),
      },
      {
        path: ':quizId/lobby',
        name: 'quiz-lobby',
        component: () => import('../views/quiz/QuizLobbyView.vue'),
      },
      {
        path: ':quizId/play',
        name: 'quiz-play',
        component: () => import('../views/quiz/QuizPlayView.vue'),
      },
    ],
  },
]

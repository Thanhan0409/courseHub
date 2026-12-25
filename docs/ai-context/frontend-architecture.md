# CourseHub — Frontend Architecture

> **Analysis basis**: Full inspection of all files under `frontend/` (`package.json`, Vite/TS/ESLint configs, `src/`).

## 1. Folder Structure and Responsibilities

```text
frontend/
├── .env.example                 # VITE_API_BASE_URL=http://localhost:8000
├── eslint.config.js             # ESLint 10 flat config (JS + TS + Vue essential)
├── index.html                   # lang="vi", mounts #app -> src/main.ts
├── package.json                 # Vue 3.5, TS 5.9, Vite 8.3, Pinia 3, Vue Router 4, Bootstrap 5.3, Lucide
├── tsconfig*.json               # Strict TS (es2023, bundler resolution, erasableSyntaxOnly, noUnused*)
├── vite.config.ts               # Minimal Vite config with @vitejs/plugin-vue (no proxy or path aliases)
└── src/
    ├── main.ts                  # Boots Vue + Pinia + Router; imports ./style.css + bootstrap.min.css
    ├── App.vue                  # Minimal shell rendering <RouterView />
    ├── style.css                # Global base styles, focus-visible ring, starter page styles
    ├── api/                     # Low-level HTTP transport and endpoint wrappers
    │   ├── httpClient.ts        # fetch wrapper, ApiClientError, Bearer header support, base URL resolution
    │   ├── authApi.ts           # Calls /api/auth/{check-email,login,register,refresh,logout}
    │   ├── userApi.ts           # Calls /api/users/me/teacher-registration{/config,}
    │   ├── courseApi.ts         # Calls /api/courses/categories and /api/courses/teacher/**
    │   └── chapterApi.ts        # Calls /api/courses/teacher/{courseId}/{chapters,lessons,media/upload-signature}
    ├── dtos/
    │   ├── auth.dto.ts          # Wire DTO interfaces matching backend/auth JSON contracts (incl. AccountRoleDto)
    │   ├── user.dto.ts          # Wire DTO interfaces matching backend/users teacher registration contracts
    │   ├── course.dto.ts        # Wire DTO interfaces matching backend/courses category/course/page contracts (incl. lessonCount)
    │   └── chapter.dto.ts       # Wire DTO interfaces matching backend/courses chapter/lesson/resource/Cloudinary signature contracts
    ├── mappers/
    │   ├── authMapper.ts        # Converts auth DTOs -> domain models (seconds TTL -> ms epoch timestamps)
    │   ├── userMapper.ts        # Converts teacher registration DTOs <-> domain models
    │   ├── courseMapper.ts      # Converts category/course/page/status/sort DTOs <-> Vietnamese domain models
    │   └── chapterMapper.ts     # Converts chapter/lesson/resource/stats/upload-signature DTOs <-> domain models
    ├── models/                  # Frontend domain TypeScript types
    │   ├── account.ts           # Account, AccountRole ('STUDENT' | 'TEACHER' | 'ADMIN')
    │   ├── authFlow.ts          # AuthNextStep, CheckedEmail
    │   ├── authSession.ts       # AuthSession (tokens + expiresAt/refreshExpiresAt + Account)
    │   ├── teacherRegistration.ts # TeacherRegistrationConfig, TeacherRegistration, TeacherRegistrationInput
    │   ├── course.ts            # Course (incl. lessonCount), CourseStatus, CourseCategory, CourseSummary, CourseFormInput, EnrolledStudent
    │   ├── chapter.ts           # Chapter, Lesson, LessonResource, CourseChaptersData, CloudinaryUploadSignature, UploadedCloudinaryAsset
    │   └── quiz.ts              # QuizItem, QuizSlide (8 types), QuizSettings, QuizLobbyPlayer, QuizAnswerRecord
    ├── utils/
    │   └── lessonMedia.ts       # YouTube URL parser/embed builder, Cloudinary quality URL transformer, file size & provider label helpers
    ├── services/                # Application service layer
    │   ├── authService.ts       # Orchestrates authApi + authMapper
    │   ├── userService.ts       # Orchestrates userApi + userMapper
    │   ├── courseService.ts     # Orchestrates courseApi + courseMapper
    │   ├── chapterService.ts    # Orchestrates chapterApi + chapterMapper
    │   ├── cloudinaryUploadService.ts # Signed Direct Upload via XMLHttpRequest to Cloudinary with real-time % progress
    │   └── sessionService.ts    # Safe localStorage read/save/clear + legacy sessionStorage cleanup
    ├── stores/                  # Pinia setup stores
    │   ├── auth.ts              # Auth state (+ role/isTeacher), proactive & forced token refresh, Web Locks + cross-tab sync
    │   ├── counter.ts           # Starter example store (used only by HomeView.vue)
    │   ├── quiz.ts              # Client-side quiz library (persisted in localStorage, lesson-linked CRUD), editor, lobby, and play state
    │   ├── teacherRegistration.ts # Live teacher registration config & 0 VND role-upgrade store
    │   ├── teacherCourses.ts    # Live server-driven teacher course list, detail, categories, CRUD & lifecycle store
    │   └── teacherChapters.ts   # Live server-driven chapter/lesson/resource CRUD, reorder, duplicate & Cloudinary upload store
    ├── router/                  # Modular route definitions + global navigation guard
    │   ├── index.ts             # Router setup, beforeEach auth + allowedRoles guard, session event listeners
    │   ├── auth-router.ts       # /auth
    │   ├── student-router.ts    # /student/overview (meta.requiresAuth: true)
    │   ├── teacher-router.ts    # /teacher/courses/** (meta.requiresAuth: true, allowedRoles: ['TEACHER', 'ADMIN'])
    │   ├── quiz-router.ts       # /quiz/** (meta.mockPreview: true)
    │   └── public-router.ts     # /, /:pathMatch(.*)*
    ├── composables/
    │   └── useTeacherTheme.ts # Light/dark theme state persisted in localStorage[coursehub.teacher.theme]
    ├── data/
    │   └── mock-quizzes.ts      # Hardcoded quiz categories, demo quizzes, and Calculus lesson demo quiz factory
    ├── styles/                  # Shared non-scoped stylesheets for teacher & quiz pages
    │   ├── quiz.css
    │   ├── teacher-courses.css
    │   ├── teacher-course-detail.css
    │   └── teacher-chapters.css
    ├── views/                   # Route-level page components
    │   ├── HomeView.vue
    │   ├── NotFoundView.vue
    │   ├── auth/AuthView.vue
    │   ├── student/StudentOverviewView.vue
    │   ├── quiz/
    │   │   ├── QuizHubView.vue
    │   │   ├── QuizAiGeneratorView.vue
    │   │   ├── QuizEditorView.vue
    │   │   ├── QuizDetailView.vue
    │   │   ├── QuizLobbyView.vue
    │   │   └── QuizPlayView.vue
    │   └── teacher/
    │       ├── TeacherCoursesView.vue
    │       ├── TeacherCourseDetailView.vue
    │       └── TeacherLessonDetailView.vue
    └── components/              # Reusable UI components grouped by domain
        ├── auth/
        │   ├── AuthBrandPanel.vue
        │   └── ForgotPasswordDialog.vue (placeholder UI)
        ├── quiz/
        │   ├── QuizBrandLogo.vue
        │   ├── QuizPdfUploadModal.vue
        │   ├── QuizSettingsModal.vue
        │   ├── QuizSlideEditorPanel.vue
        │   └── QuizSlideTypePicker.vue
        ├── student/
        │   └── BecomeTeacherDialog.vue (live /api/users/me/teacher-registration* integration)
        └── teacher/
            ├── TeacherSidebar.vue
            ├── TeacherTopbar.vue (switch-to-student pill, light/dark toggle, avatar dropdown menu)
            ├── chapters/
            │   ├── CourseChaptersPanel.vue (live chapter/lesson CRUD, lesson quiz stats/actions, search, drag-drop, review readiness)
            │   ├── ChapterAccordionCard.vue (collapsible chapter card with draggable lessons, nested lesson quiz list & quick actions)
            │   ├── ChapterFormDialog.vue (create/rename chapter dialog with backend validation/submitting states)
            │   ├── LessonFormDialog.vue (create/edit lesson dialog with merged description, preview toggle & live media)
            │   ├── LessonResourceEditor.vue (YouTube/Cloudinary Signed Direct Upload with % progress/External video & document attachments)
            │   └── LessonVideoPlayer.vue (custom YouTube-style video player with Cloudinary adaptive quality & playback speed menus)
            └── courses/
                ├── CourseFormDialog.vue (reusable create/edit course dialog)
                ├── CoursePagination.vue (numbered pagination with first/prev/next/last & ellipsis)
                ├── CoursesSummary.vue
                └── CourseStatusBadge.vue
```

---

## 2. Layer Organization & Data Flow

### 2.1 Auth Feature (Backend-Integrated Architecture)
Follows a clean unidirectional layering:
`AuthView.vue` → `useAuthStore` (`stores/auth.ts`) → `authService` (`services/authService.ts`) → `authApi` (`api/authApi.ts`) + `authMapper` (`mappers/authMapper.ts`) → `httpClient` (`api/httpClient.ts`) → Backend Gateway (`http://localhost:8000`).

- **HTTP Client (`src/api/httpClient.ts`)**:
  - Uses native `fetch` (no Axios).
  - Resolves base URL from `import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000'`.
  - Attaches `Accept: application/json`, optional `Content-Type: application/json`, and optional `Authorization: Bearer <token>`.
  - Converts network failures into `ApiClientError(message, 0, 'NETWORK_ERROR')` and non-2xx responses into `ApiClientError(message, status, code, fieldErrors)`.
  - **Authenticated calls**: `userApi`, `courseApi`, and `chapterApi` invoke `requestJson` with Bearer `accessToken` after `useAuthStore().ensureValidSession()`. `GET /api/auth/me` is not yet consumed by the frontend.

- **Session Persistence (`src/services/sessionService.ts`)**:
  - Stores JSON `AuthSession` under `localStorage['coursehub.auth.session']`.
  - Validates structure with `isAuthSession()` and treats a stored session as readable as long as `refreshExpiresAt > Date.now()` (allowing an expired access token to be refreshed on startup).
  - Cleans up legacy `sessionStorage['coursehub.auth.session']` entries.

- **Token Refresh, Role State & Multi-Tab Sync (`src/stores/auth.ts`)**:
  - Stores `account.role` (`'STUDENT' | 'TEACHER' | 'ADMIN'`) and exposes `isTeacher` computed.
  - Schedules a `setTimeout` refresh **60 seconds before `expiresAt`** (`ACCESS_TOKEN_REFRESH_BUFFER_MS = 60_000`), and supports `refreshSession(force = true)` to immediately obtain a rotated JWT after a role upgrade.
  - Deduplicates concurrent refreshes in-tab via `refreshPromise` and across tabs via `navigator.locks.request('coursehub-auth-token-refresh', ...)`.
  - Before calling `POST /api/auth/refresh`, re-reads `localStorage` inside the lock in case another tab already rotated the token.
  - On `INVALID_REFRESH_TOKEN`, clears local session; on transient network/server errors, retains the refresh token and retries after 30 seconds (`REFRESH_RETRY_DELAY_MS = 30_000`).
  - Listens to `window` `storage` events to mirror sign-in/sign-out across tabs, and dispatches `coursehub:auth-session-expired` / `coursehub:auth-session-restored` events consumed by `src/router/index.ts`.

### 2.2 Router & Access Control (`src/router/index.ts`)
| Route Path | Route Name | Component | Meta / Guard Behavior |
| :--- | :--- | :--- | :--- |
| `/` | `home` | `HomeView.vue` (eager) | Public; still runs `auth.ensureValidSession()` |
| `/auth` | `auth` | `AuthView.vue` (lazy) | Redirects to `student-overview` if valid session exists |
| `/student/overview` | `student-overview` | `StudentOverviewView.vue` (lazy) | `requiresAuth: true` — redirects to `auth` if session invalid |
| `/teacher/courses` | `teacher-courses` | `TeacherCoursesView.vue` (lazy) | `requiresAuth: true`, `allowedRoles: ['TEACHER', 'ADMIN']` — redirects non-teachers to `student-overview?teacherRequired=1` |
| `/teacher/courses/:courseId` | `teacher-course-detail` | `TeacherCourseDetailView.vue` (lazy) | `requiresAuth: true`, `allowedRoles: ['TEACHER', 'ADMIN']` |
| `/teacher/courses/:courseId/lessons/:lessonId` | `teacher-lesson-detail` | `TeacherLessonDetailView.vue` (lazy) | Inherits `requiresAuth: true`, `allowedRoles: ['TEACHER', 'ADMIN']` (reads live course + `useTeacherChaptersStore` chapter/lesson state) |
| `/quiz` | `quiz-hub` | `QuizHubView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/quiz/ai-generator` | `quiz-ai-generator` | `QuizAiGeneratorView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/quiz/editor/:quizId` | `quiz-editor` | `QuizEditorView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/quiz/:quizId` | `quiz-detail` | `QuizDetailView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/quiz/:quizId/lobby` | `quiz-lobby` | `QuizLobbyView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/quiz/:quizId/play` | `quiz-play` | `QuizPlayView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/:pathMatch(.*)*` | `not-found` | `NotFoundView.vue` (eager) | 404 fallback |

---

## 3. Traced User Interaction Flows

### Flow A: Email-First Sign In / Sign Up (`/auth`)
1. User enters email in `AuthView.vue` (`step = 'email'`) and submits → `auth.checkEmail(email.trim())` → `POST /api/auth/check-email`.
2. Backend returns `nextStep: 'LOGIN' | 'REGISTER'` and normalized `email`. `AuthView` updates `email` and switches `step` to `'login'` or `'register'`.
3. **Login branch**: User submits password → `auth.signIn(email, password)` → `POST /api/auth/login` → saves session to `localStorage`, schedules refresh timer → `router.replace('/student/overview')`.
4. **Register branch**: Client-side validates `password === confirmPassword`, length ≥ 8, UTF-8 byte length ≤ 72 (`new TextEncoder().encode(...)`), uppercase (`\p{Lu}`), and punctuation/symbol (`[\p{P}\p{S}]`) before calling `auth.signUp(...)` → `POST /api/auth/register`.
   - On success: saves session immediately (auto-login) → `router.replace('/student/overview')`.
   - On `409 EMAIL_ALREADY_EXISTS`: switches `step` to `'login'` so the user can sign in.
5. **Placeholders on `/auth`**: Clicking *"Tiếp tục với Google"* displays an inline "coming soon" notice; clicking *"Quên mật khẩu?"* opens `ForgotPasswordDialog.vue` whose form submission only sets a local notice string (no API call).

### Flow B: Student Overview, Teacher Registration & Logout (`/student/overview`)
1. Navigation guard ensures valid session (refreshing access token silently if within 60s of expiry or expired while refresh token is valid).
2. `StudentOverviewView.vue` greets `auth.account?.firstName`, provides navigation to `/quiz` and `/`, and displays a role-upgrade notice if redirected from `/teacher/**` (`?teacherRequired=1`).
3. For `STUDENT` accounts, clicking *"Đăng ký trở thành giảng viên"* opens `BecomeTeacherDialog.vue`, which fetches `GET /api/users/me/teacher-registration/config` (showing current 0 VND fee) and submits `expertise` + `motivation` to `POST /api/users/me/teacher-registration`, then calls `auth.refreshSession(true)` so the JWT and `auth.account.role` upgrade to `TEACHER` immediately.
4. For `TEACHER`/`ADMIN` accounts (`auth.isTeacher`), `StudentOverviewView.vue` shows direct CTAs into `/teacher/courses` (*Teacher Studio*).
5. Clicking *"Đăng xuất"* calls `auth.logout()` (clears `localStorage`/timer immediately and fires best-effort `POST /api/auth/logout` with the refresh token) and redirects to `/auth`.

### Flow C: Teacher Course, Chapter & Lesson Management (`/teacher/courses/**` — Live Courses, Chapters, Lessons & Cloudinary Media APIs)
1. **Course List (`TeacherCoursesView.vue`)**: Protected by `requiresAuth: true` and `allowedRoles: ['TEACHER', 'ADMIN']`. Uses `TeacherTopbar.vue` (switch to student view, light/dark mode toggle, avatar dropdown) and `useTeacherCoursesStore` connected to `GET /api/courses/categories` and `GET /api/courses/teacher` (debounced search `q`, status filter, sort, numbered pagination via `CoursePagination.vue`, live `summary` KPIs in `CoursesSummary.vue`). Row action popovers are rendered via `<Teleport to="body">` with fixed viewport positioning to prevent table overflow clipping. Supports creating & editing courses via `CourseFormDialog.vue` (`POST`/`PUT`), deleting drafts (`DELETE`), hiding/unhiding, and checking server-provided `course.lessonCount` against the minimum-2-lessons review readiness rule before submission.
2. **Course Detail (`TeacherCourseDetailView.vue`)**: Uses `TeacherTopbar.vue` and loads live course detail (`GET /api/courses/teacher/{courseId}`) and live chapters (`GET /api/courses/teacher/{courseId}/chapters`) in parallel (survives page reload) with full edit, hide, unhide, and draft deletion. Displays 3 tabs (supports `?tab=content|students` deep link):
   - *Tổng quan*: Concise hero banner + full `pre-line` formatted `description`, category tags, and a 4-item publish readiness checklist dynamically reflecting live `lessonCount` synchronized between `useTeacherCoursesStore` and `useTeacherChaptersStore`.
   - *Nội dung khóa học*: Renders `CourseChaptersPanel.vue` backed by live `useTeacherChaptersStore` (`/api/courses/teacher/{courseId}/chapters/**`, `/lessons/**`, `/media/upload-signature`) and local `useQuizStore` (`localStorage['coursehub.quizzes.v1']`), supporting Chapter CRUD, Lesson CRUD, lesson duplication, optimistic drag-and-drop & up/down reordering with rollback on error (within and across chapters), real Cloudinary Signed Direct Upload with live `%` progress bar (`cloudinaryUploadService.ts`) alongside YouTube/External video & document attachments, creating lesson-linked quizzes (`QuizEditorView.vue`), displaying attached quizzes nested underneath each lesson, search (chapters, lessons, quizzes), expand/collapse all, and read-only lock when `statusCode === 'PENDING'`.
   - *Học viên*: Live empty state (0 students) pending `Enrollment Service`.
3. **Lesson Detail (`TeacherLessonDetailView.vue`)**: Uses `TeacherTopbar.vue` and shared Light/Dark `--ts-*` theme tokens. Loads course metadata from `useTeacherCoursesStore`, live chapter/lesson/resource data from `useTeacherChaptersStore` (`GET /api/courses/teacher/{courseId}/chapters`), and lesson-linked quizzes from `useQuizStore`; renders real YouTube embeds / custom `LessonVideoPlayer.vue` (real Cloudinary adaptive quality `c_limit,h_<height>,q_auto` & playback speed menus), merged `pre-line` description ("Nội dung & Mục tiêu học tập"), attached lesson quizzes (create/preview/edit/delete), downloadable/external documents, chapter-lesson outline navigation (with quiz count badges and prev/next controls), and in-place live editing/creation/deletion via `LessonFormDialog.vue`.
4. **Sidebar (`TeacherSidebar.vue`)**: Displays live `auth.account` name, initials, role, and logout action, plus navigation to `/teacher/courses` and `/quiz`.

### Flow D: Quiz Studio & Player Preview (`/quiz/**` — Client-Side Local Persistence)
1. **Quiz Hub (`QuizHubView.vue`)**: Reads `useQuizStore` (`src/stores/quiz.ts`, persisted in `localStorage['coursehub.quizzes.v1']` and seeded from `src/data/mock-quizzes.ts`). Supports category filtering, search, joining a lobby by PIN, and browsing recent/AI quiz carousels.
2. **Quiz Editor & AI Generator (`QuizEditorView.vue`, `QuizAiGeneratorView.vue`)**: Client-side editor supporting 8 slide types (`buttons`, `checkboxes`, `reorder`, `range`, `location`, `pinpoint`, `type-answer`, `info`), quiz settings (`QuizSettingsModal.vue`), slide picker (`QuizSlideTypePicker.vue`), and mock PDF/AI generation (`QuizPdfUploadModal.vue`). When opened for a lesson-linked quiz (`courseId` / `lessonId` + `returnTo` query), displays the linked lesson badge and returns directly to `TeacherCourseDetailView` (`?tab=content`) or `TeacherLessonDetailView` on completion.
3. **Quiz Detail, Lobby & Live Play (`QuizDetailView.vue`, `QuizLobbyView.vue`, `QuizPlayView.vue`)**: Preview detail page (with contextual back link when opened from a course/lesson), mock multiplayer lobby, and interactive gameplay/scoring loop. **All state is persisted locally in `localStorage` and no quiz backend APIs are called yet.**

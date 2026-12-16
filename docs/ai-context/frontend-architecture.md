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
    │   └── authApi.ts           # Calls /api/auth/{check-email,login,register,refresh,logout}
    ├── dtos/
    │   └── auth.dto.ts          # Wire DTO interfaces matching backend/auth JSON contracts
    ├── mappers/
    │   └── authMapper.ts        # Converts DTOs -> domain models (seconds TTL -> ms epoch timestamps)
    ├── models/                  # Frontend domain TypeScript types
    │   ├── account.ts           # Account
    │   ├── authFlow.ts          # AuthNextStep, CheckedEmail
    │   ├── authSession.ts       # AuthSession (tokens + expiresAt/refreshExpiresAt + Account)
    │   ├── course.ts            # Course, CourseStatus, CourseSection, CourseLesson, EnrolledStudent
    │   └── quiz.ts              # QuizItem, QuizSlide (8 types), QuizSettings, QuizLobbyPlayer, QuizAnswerRecord
    ├── services/                # Application service layer
    │   ├── authService.ts       # Orchestrates authApi + authMapper
    │   └── sessionService.ts    # Safe localStorage read/save/clear + legacy sessionStorage cleanup
    ├── stores/                  # Pinia setup stores
    │   ├── auth.ts              # Auth state, proactive token refresh, Web Locks + cross-tab sync
    │   ├── counter.ts           # Starter example store (used only by HomeView.vue)
    │   ├── quiz.ts              # Client-side mock quiz library, editor, lobby, and play state
    │   └── teacherCourses.ts    # Client-side mock course list filtering, sorting, pagination, status updates
    ├── router/                  # Modular route definitions + global navigation guard
    │   ├── index.ts             # Router setup, beforeEach auth guard, session event listeners
    │   ├── auth-router.ts       # /auth
    │   ├── student-router.ts    # /student/overview (meta.requiresAuth: true)
    │   ├── teacher-router.ts    # /teacher/courses/** (meta.mockPreview: true)
    │   ├── quiz-router.ts       # /quiz/** (meta.mockPreview: true)
    │   └── public-router.ts     # /, /:pathMatch(.*)*
    ├── data/
    │   ├── mock-quizzes.ts         # Hardcoded quiz categories & demo quizzes
    │   └── mock-teacher-courses.ts # 6 hardcoded Vietnamese demo courses
    ├── styles/                  # Shared non-scoped stylesheets for teacher & quiz pages
    │   ├── quiz.css
    │   ├── teacher-courses.css
    │   └── teacher-course-detail.css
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
        │   └── BecomeTeacherDialog.vue (placeholder UI)
        └── teacher/
            ├── TeacherSidebar.vue
            └── courses/
                ├── CoursePagination.vue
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
  - **Observation**: `requestJson` supports `accessToken`, and `GET /api/auth/me` exists on the backend, but no frontend code currently invokes `requestJson` with an `accessToken` or calls `/api/auth/me`.

- **Session Persistence (`src/services/sessionService.ts`)**:
  - Stores JSON `AuthSession` under `localStorage['coursehub.auth.session']`.
  - Validates structure with `isAuthSession()` and treats a stored session as readable as long as `refreshExpiresAt > Date.now()` (allowing an expired access token to be refreshed on startup).
  - Cleans up legacy `sessionStorage['coursehub.auth.session']` entries.

- **Token Refresh & Multi-Tab Sync (`src/stores/auth.ts`)**:
  - Schedules a `setTimeout` refresh **60 seconds before `expiresAt`** (`ACCESS_TOKEN_REFRESH_BUFFER_MS = 60_000`).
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
| `/teacher/courses` | `teacher-courses-preview` | `TeacherCoursesView.vue` (lazy) | `mockPreview: true` — **bypasses `beforeEach` auth check** |
| `/teacher/courses/:courseId` | `teacher-course-detail-preview` | `TeacherCourseDetailView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
| `/teacher/courses/:courseId/lessons/:lessonId` | `teacher-lesson-detail-preview` | `TeacherLessonDetailView.vue` (lazy) | `mockPreview: true` — **bypasses auth check** |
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

### Flow B: Student Overview & Logout (`/student/overview`)
1. Navigation guard ensures valid session (refreshing access token silently if within 60s of expiry or expired while refresh token is valid).
2. `StudentOverviewView.vue` greets `auth.account?.firstName` and provides navigation to `/quiz` and `/`.
3. Clicking *"Đăng ký trở thành giảng viên"* opens `BecomeTeacherDialog.vue` (UI-only preview; displays a notice on submit without calling backend).
4. Clicking *"Đăng xuất"* calls `auth.logout()` (clears `localStorage`/timer immediately and fires best-effort `POST /api/auth/logout` with the refresh token) and redirects to `/auth`.

### Flow C: Teacher Course & Lesson Preview (`/teacher/courses/**` — Mock Only)
1. **Course List (`TeacherCoursesView.vue`)**: Reads `useTeacherCoursesStore` initialized from `src/data/mock-teacher-courses.ts` (6 courses). Supports live Vietnamese locale-aware search, status filtering, sorting, pagination (`CoursePagination.vue`), summary KPIs (`CoursesSummary.vue`), and local status mutations (`submitForReview`, `hideCourse`) via confirmation dialogs. "Create course" and "Edit" dialogs are placeholders.
2. **Course Detail (`TeacherCourseDetailView.vue`)**: Looks up course by `:courseId` from `useTeacherCoursesStore`. Displays 3 tabs:
   - *Tổng quan*: Hardcoded overview copy + computed demo gross revenue (`price * students`).
   - *Nội dung khóa học*: Hardcoded 3-section, 8-lesson curriculum in local component `ref` (supports navigating to lesson detail or deleting a lesson in memory via `window.confirm`).
   - *Học viên*: Hardcoded 8 enrolled students in local `ref` with search and pagination.
3. **Lesson Detail (`TeacherLessonDetailView.vue`)**: Uses hardcoded course/lesson/sections/comments state in local `ref`s. Allows toggling fake video playback, downloading inline `data:text/plain` mock attachments, editing lesson title/description/objectives in memory, replying to mock student comments, and building/inserting a local mock quiz into the outline. **All edits are lost on reload and no API calls occur.**
4. **Sidebar (`TeacherSidebar.vue`)**: Hardcoded user *"Alex Morgan"*; links to `/teacher/courses` and `/quiz` via `<RouterLink>`, while remaining menu items are placeholders (`href="#"` with `@click.prevent`).

### Flow D: Quiz Studio & Player Preview (`/quiz/**` — Mock Only)
1. **Quiz Hub (`QuizHubView.vue`)**: Reads `useQuizStore` (`src/stores/quiz.ts`) seeded from `src/data/mock-quizzes.ts`. Supports category filtering, search, joining a lobby by PIN, and browsing recent/AI quiz carousels.
2. **Quiz Editor & AI Generator (`QuizEditorView.vue`, `QuizAiGeneratorView.vue`)**: Client-side editor supporting 8 slide types (`buttons`, `checkboxes`, `reorder`, `range`, `location`, `pinpoint`, `type-answer`, `info`), quiz settings (`QuizSettingsModal.vue`), slide picker (`QuizSlideTypePicker.vue`), and mock PDF/AI generation (`QuizPdfUploadModal.vue`).
3. **Quiz Detail, Lobby & Live Play (`QuizDetailView.vue`, `QuizLobbyView.vue`, `QuizPlayView.vue`)**: Preview detail page, mock multiplayer lobby, and interactive gameplay/scoring loop. **All state is local Pinia mock data and no backend APIs are called.**

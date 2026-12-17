# CourseHub Frontend

The CourseHub frontend is a **Vue 3 + TypeScript + Vite** Single Page Application (SPA) powered by **Vue Router 4**, **Pinia 3** (Setup Stores), **Bootstrap 5**, and **`lucide-vue-next`**. Components use Composition API with `<script setup lang="ts">`.

---

## 1. Key Application Areas

- **Authentication & Session Management (`/auth`)**: Email-first 3-step login/registration flow, Vietnamese-aware validation, automatic pre-expiry token refresh (60-second buffer), and cross-tab session synchronization via Web Locks API and `storage` events.
- **Student Workspace (`/student/overview`)**: Protected by Vue Router auth guards (`meta.requiresAuth`), providing learning overview, quick entry into courses/quizzes, teacher onboarding request dialog, and session logout.
- **Teacher Studio (`/teacher/courses`, `/teacher/courses/:courseId`, `/teacher/courses/:courseId/lessons/:lessonId`)**: Course catalog management (Vietnamese search, status filters, sorting, pagination, KPI summary, publication/review actions), course curriculum & enrolled-student views, and lesson detail management (video, resources, discussion comments, quiz builder).
- **Quiz Studio & Player (`/quiz`, `/quiz/ai-generator`, `/quiz/editor/:quizId`, `/quiz/:quizId`, `/quiz/:quizId/lobby`, `/quiz/:quizId/play`)**: Interactive quiz discovery, PIN join, AI/PDF quiz generation workflow, 8-slide-type quiz editor, lobby, and live quiz gameplay.

---

## 2. Project Structure & Architecture

The codebase follows a clean layered architecture (`View → Store → Service → Mapper / API Client → DTO / Model`):

```text
frontend/src/
├── api/          # Generic fetch httpClient (Bearer header + JSON parsing) & domain API clients
├── dtos/         # Wire JSON request/response contracts matching backend APIs
├── mappers/      # Bidirectional mapping between wire DTOs and frontend domain models
├── models/       # Strongly typed domain models (account, authSession, course, quiz)
├── services/     # Application services (authService, sessionService)
├── stores/       # Pinia Setup Stores (auth, teacherCourses, quiz)
├── router/       # Domain-modular routes (public, auth, student, teacher, quiz) + auth guards
├── views/        # Role- and domain-organized page components
├── components/   # Reusable UI components grouped by domain (auth, student, teacher, quiz)
├── data/         # Local seed/fixture datasets
└── styles/       # Shared domain stylesheets
```

---

## 3. Running Locally

Requires **Node.js `22.19+`** (Node 22 LTS) and **npm**.

1. Copy the environment template and configure the API Gateway URL:
   ```bash
   cd frontend
   cp .env.example .env
   ```
   ```env
   VITE_API_BASE_URL=http://localhost:8000
   ```

2. Install dependencies and start the Vite development server:
   ```bash
   npm install
   npm run dev
   ```

3. Open **`http://localhost:5173`** in your browser.

---

## 4. Linting, Type Checking & Production Build

Run from the `frontend/` directory:

```bash
npm run lint        # ESLint across JS, TypeScript, and Vue SFCs
npm run type-check  # Strict TypeScript checking with vue-tsc
npm run build       # Type-check and generate production bundle in dist/
npm run preview     # Preview the production build locally
```

> Use `npm ci` in CI environments for reproducible installs from `package-lock.json`. When deploying the built SPA behind a web server, configure fallback routing to `index.html` for Vue Router's HTML5 history mode.

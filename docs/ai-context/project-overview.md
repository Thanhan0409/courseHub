# CourseHub — Project Overview

> **Analysis basis**: Direct inspection of repository source code, build manifests, and configuration files. No source code was modified.

## 1. Project Purpose

CourseHub is an online course platform (Vietnamese UI: *"Nền tảng khóa học trực tuyến"*) structured as a monorepo with a Spring Boot microservices backend and a Vue 3 TypeScript Single Page Application (SPA) frontend.

- Evidence: `README.md`, `frontend/src/views/HomeView.vue`, `frontend/index.html`, `backend/README.md`, `frontend/README.md`.

## 2. Technology Stack and Verified Versions

### Backend (`backend/`)
Verified from `backend/pom.xml`, `backend/api-gateway/pom.xml`, `backend/auth/pom.xml`, `backend/users/pom.xml`, and `backend/courses/pom.xml`:

| Component | Technology | Version | Evidence |
| :--- | :--- | :--- | :--- |
| Language / Runtime | Java | `21` | `<java.version>21</java.version>` in all service `pom.xml` files |
| Build Tool | Apache Maven (multi-module + wrappers `mvnw`/`mvnw.cmd`) | Wrapper per module | `backend/pom.xml`, `backend/*/mvnw` |
| Framework | Spring Boot (`spring-boot-starter-parent`) | `4.1.2` | `backend/*/pom.xml` |
| API Gateway | Spring Cloud (`spring-cloud-dependencies` / `spring-cloud-starter-gateway-server-webmvc`) | `2025.1.4` | `backend/api-gateway/pom.xml` |
| API Documentation | SpringDoc OpenAPI (`springdoc-openapi-starter-webmvc-ui` on gateway; `springdoc-openapi-starter-webmvc-api` on services) | `3.2.0` | `backend/*/pom.xml` |
| Security / JWT | `spring-boot-starter-security-oauth2-resource-server` (Nimbus JOSE/JWT + Spring Security) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Persistence ORM | `spring-boot-starter-data-jpa` (`auth`, `users`, and `courses` persist Oracle JPA entities) | Managed by Spring Boot `4.1.2` | `backend/{auth,users,courses}/pom.xml`, `backend/{auth,users,courses}/src/main/java/com/coursehub/*/model/*.java` |
| Database Driver | Oracle JDBC (`com.oracle.database.jdbc:ojdbc11`) | `23.26.4.0.0` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml`, `backend/db-migration/pom.xml` |
| Database Migrations | Flyway (`flyway-maven-plugin` + `flyway-database-oracle`) | `12.4.0` (managed by Spring Boot `4.1.2`) | `backend/db-migration/pom.xml`, `backend/db-migration/src/main/resources/db/migration/V1__init_coursehub_schema.sql`, `V2__add_auth_refresh_token_and_update_user_account.sql`, `V3__add_teacher_registration_and_seed_categories.sql` |
| Validation | `spring-boot-starter-validation` (Jakarta Bean Validation) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Observability | `spring-boot-starter-actuator` | Managed by Spring Boot `4.1.2` | All 4 service `pom.xml` files |
| JSON Serialization | Jackson 3 (`tools.jackson.databind.json.JsonMapper`) | Managed by Spring Boot `4.1.2` | `backend/auth/src/main/java/com/coursehub/auth/config/SecurityConfig.java` |
| Local Runner & Containers | Windows PowerShell 5.1 runner (`dev.ps1` + `services.json`), Docker multi-stage build (`maven:3.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`), Docker Compose V2 (`compose.yml` + `compose.oracle.yml` with `gvenzl/oracle-free:23-slim`) | Compose Specification | `backend/dev.ps1`, `backend/scripts/services.json`, `backend/Dockerfile`, `backend/compose.yml`, `backend/compose.oracle.yml` |

### Frontend (`frontend/`)
Verified from `frontend/package.json` and `frontend/README.md`:

| Component | Technology | Version Spec (`package.json`) | Evidence |
| :--- | :--- | :--- | :--- |
| Runtime | Node.js | `22.19+` (documented requirement; local runtime version **Unverified**) | `frontend/README.md` |
| Framework | Vue 3 (Composition API, `<script setup lang="ts">`) | `^3.5.0` | `frontend/package.json` |
| Language | TypeScript | `~5.9.3` | `frontend/package.json` |
| Build Tool / Dev Server | Vite (`vite` + `@vitejs/plugin-vue`) | `^8.3.5` / `^6.0.10` | `frontend/package.json`, `frontend/vite.config.ts` |
| Routing | Vue Router (HTML5 history mode) | `^4.0.0` | `frontend/package.json`, `frontend/src/router/index.ts` |
| State Management | Pinia (Setup Stores) | `^3.0.0` | `frontend/package.json`, `frontend/src/stores/*.ts` |
| UI Styling & Icons | Bootstrap CSS (`bootstrap`), `lucide-vue-next`, custom scoped/external CSS | `^5.3.8`, `^1.0.0` | `frontend/package.json`, `frontend/src/main.ts` |
| Linting & Type Checking | ESLint (`^10.13.0`), `eslint-plugin-vue`, `typescript-eslint`, `vue-tsc` (`^3.3.14`) | See `package.json` | `frontend/eslint.config.js`, `frontend/package.json` |

## 3. Major Modules and Responsibilities

### Repository Top-Level Modules
| Path | Responsibility | Status |
| :--- | :--- | :--- |
| `backend/db-migration/` | Centralized Flyway migration module (`V1` + `V2` + `V3` for 26 Oracle tables + 18 seeded categories) + PowerShell helper `migrate.ps1`. | **Implemented** — Flyway `12.4.0` + `ojdbc11`, applied & verified on Oracle `COURSEHUB` schema (`V1`–`V3`) |
| `backend/api-gateway/` | HTTP entry point (port `8000`), path-based reverse proxy to backend services, CORS filter, aggregated Swagger UI (`/api/docs`). | **Implemented** (routing, CORS, Swagger aggregation; no JWT validation at gateway — downstream services verify via JWKS) |
| `backend/auth/` | Email-first authentication, registration, login, RS256 JWT access tokens with `role` claim, public JWKS endpoint (`/.well-known/jwks.json`), opaque refresh token rotation, logout, `/me` profile lookup (port `8081`). | **Implemented (Oracle JPA)** — Persists `USER_ACCOUNT` and hashed `AUTH_REFRESH_TOKEN` rows in Oracle via Spring Data JPA |
| `backend/users/` | User profile lookup (`/me`), teacher registration configuration & 0 VND free upgrade (payment-ready `TEACHER_REGISTRATION` audit flow) (port `8082`). | **Implemented (Oracle JPA + JWKS Resource Server)** — Persists `TEACHER_REGISTRATION` and updates `USER_ACCOUNT.ROLE` in Oracle |
| `backend/courses/` | Public categories lookup, Teacher Course CRUD (search/filter/sort/pagination/summary), and course review/visibility lifecycle (`submit`/`hide`/`unhide`) with RBAC (`ROLE_TEACHER`/`ROLE_ADMIN`) and ownership checks (port `8083`). | **Implemented (Oracle JPA + JWKS Resource Server)** — Persists `COURSE`, `CATEGORY`, `COURSE_CATEGORY`, `COURSE_THUMBNAIL`, `COURSE_REVIEW` |
| `docs/database/` | Oracle relational ERD design in DBML (`docs/database/coursehub.dbml`, synced with Flyway `V1`–`V3` migrations). | **Implemented** (26 tables designed) |
| `frontend/` | Vue 3 SPA for authentication, student overview + teacher registration, live teacher course management, and interactive quiz studio/player preview (Vite default port `5173`). | **Partially implemented** — Auth, Teacher Registration (`users`), and Teacher Course Management (`courses`) are integrated end-to-end with backend; Curriculum/Students detail tabs and Quiz Studio/Player remain mock previews |
| `outputs/`, `tmp/` | Planning documents (`CourseHub_Plan_Vue3_Oracle.docx`, v0 UI prompts) and helper script (`tmp/update_coursehub_plan.py`). | Non-runtime planning artifacts |

## 4. Implementation Status Summary

### Implemented Features
- **API Gateway routing & CORS** (`backend/api-gateway/`): Proxies `/api/auth/**`, `/api/users/**`, `/api/courses/**` preserving method, path, query, and body; allows CORS from `http://localhost:5173`; hosts Swagger UI at `/api/docs`.
- **Auth Backend API (Oracle JPA)** (`backend/auth/`): Email check (`POST /api/auth/check-email`), registration with auto-login (`POST /api/auth/register`), login (`POST /api/auth/login`), single-use atomic refresh token rotation (`POST /api/auth/refresh`), idempotent logout (`POST /api/auth/logout`), current account lookup (`GET /api/auth/me`), public RSA JWKS endpoint (`GET /api/auth/.well-known/jwks.json`), BCrypt hashing, RS256 JWT signing/validation with `role` claim, OpenAPI `bearerAuth`, structured JSON error responses, persisted in Oracle `USER_ACCOUNT` and `AUTH_REFRESH_TOKEN` (SHA-256 hashed).
- **Users Backend API (Oracle JPA + JWKS Resource Server)** (`backend/users/`): Profile lookup (`GET /api/users/me`), teacher registration fee config (`GET /api/users/me/teacher-registration/config`), registration history (`GET /api/users/me/teacher-registration`), and transactional 0 VND student-to-teacher upgrade (`POST /api/users/me/teacher-registration` using pessimistic row lock `FOR UPDATE` + payment-ready `TEACHER_REGISTRATION` audit table).
- **Courses Backend API (Oracle JPA + JWKS Resource Server + RBAC)** (`backend/courses/`): Public category list (`GET /api/courses/categories`), Teacher Course CRUD (`POST/GET/PUT/DELETE /api/courses/teacher/**` with dynamic search/filter/sort/pagination, status summary, batch anti-N+1 mapping, and ownership isolation), and lifecycle workflow (`POST .../submit`, `POST .../hide`, `POST .../unhide` with `COURSE_REVIEW` persistence).
- **Oracle Database Schema & Flyway Migrations** (`backend/db-migration/`, `docs/database/coursehub.dbml`, `backend/CourseHubDB.sql`, `backend/.env.example`): Centralized Flyway `12.4.0` module defining 26 Oracle-compatible tables across `V1`, `V2`, and `V3` (`TEACHER_REGISTRATION` + 18 seeded categories spanning K-12 and professional topics) with `GENERATED BY DEFAULT AS IDENTITY`, `CHECK` constraints, FK indexes, and `migrate.ps1` helper script.
- **Unified Backend Local Runner & Docker Compose Setup** (`backend/dev.ps1`, `backend/scripts/services.json`, `backend/Dockerfile`, `backend/.dockerignore`, `backend/compose.yml`, `backend/compose.oracle.yml`, `backend/ENVIRONMENT_GUIDE.md`): Hybrid one-command orchestration providing a Windows PowerShell JVM runner (`up`/`down`/`restart`/`status`/`logs`/`build`/`migrate*`, `-Only`/`-Exclude` filtering, ordered startup & healthchecks) and a shared multi-stage Dockerfile + Docker Compose stack (automatic one-shot Flyway `db-migrate`, host-Oracle default via `compose.yml`, optional containerized Oracle Free 23 overlay via `compose.oracle.yml`).
- **Frontend Auth, Role Guard & Teacher Registration** (`frontend/src/views/auth/AuthView.vue`, `frontend/src/views/student/StudentOverviewView.vue`, `frontend/src/components/student/BecomeTeacherDialog.vue`, `frontend/src/stores/auth.ts`, `frontend/src/stores/teacherRegistration.ts`, `frontend/src/router/index.ts`): Email-first 3-step UI, `localStorage` session persistence with `Account.role`, automatic pre-expiry refresh (60s buffer) + forced refresh on role upgrade, multi-tab locking via Web Locks API + `storage` sync, auth & `allowedRoles` route guards, and live 0 VND student-to-teacher registration via `/api/users/me/teacher-registration*`.
- **Frontend Teacher Course Management** (`frontend/src/views/teacher/TeacherCoursesView.vue`, `frontend/src/views/teacher/TeacherCourseDetailView.vue`, `frontend/src/components/teacher/courses/CourseFormDialog.vue`, `frontend/src/stores/teacherCourses.ts`, `frontend/src/api/courseApi.ts`): Live server-driven course listing (debounced search, status filter, sorting, pagination, Oracle KPI summary), reusable create/edit course dialog loading 18 categories from `/api/courses/categories`, course detail lookup, draft deletion, and lifecycle actions (`submit`, `hide`, `unhide`) protected by `ROLE_TEACHER`/`ROLE_ADMIN`.
- **Root Repository Documentation** (`README.md`): Synthesizes the product plan, current microservices/frontend architecture, Oracle schema overview, local setup, and roadmap.

### Partially Implemented Features
- **Teacher Course Detail Curriculum/Students & Lesson Editor** (`frontend/src/views/teacher/TeacherCourseDetailView.vue`, `frontend/src/views/teacher/TeacherLessonDetailView.vue`): Course metadata, description, categories, thumbnail, edit, and lifecycle actions are live via `backend/courses`, while the *Nội dung khóa học* tab, *Học viên* tab, and lesson detail editor remain local preview placeholders pending `Content` and `Enrollment` services.
- **Quiz Studio & Player Preview** (`frontend/src/views/quiz/*.vue`, `frontend/src/components/quiz/*.vue`, `frontend/src/stores/quiz.ts`, `frontend/src/data/mock-quizzes.ts`, `frontend/src/router/quiz-router.ts`): Interactive mock UI covering Quiz Hub (`/quiz`), AI/PDF generator preview (`/quiz/ai-generator`), 8-slide-type editor (`/quiz/editor/:quizId`), detail (`/quiz/:quizId`), lobby (`/quiz/:quizId/lobby`), and live gameplay (`/quiz/:quizId/play`). All state is local mock data with `meta: { mockPreview: true }`.
- **Home Page** (`frontend/src/views/HomeView.vue`, `frontend/src/stores/counter.ts`): Starter placeholder page with links to `/auth`, `/quiz`, and `/teacher/courses`, plus a counter store.

### Planned or Missing Features
- **Public Course Catalog & Admin Review APIs**: Public student catalog endpoints (`GET /api/courses`, `GET /api/courses/{id}`) and admin course approval/rejection endpoints are not implemented yet; admin user management in `users` is not implemented yet.
- **11 additional microservices documented in `backend/README.md`**: `Content` (`8084`), `Enrollment` (`8085`), `Payment` (`8086`), `Learning` (`8087`), `Q&A` (`8088`), `Live Class` (`8089`), `Media` (`8090`), `Notification` (`8091`), `Analytics` (`8092`), `Review` (`8093`), and `Search` (`8094`) do not exist in source.
- **Auth features**: Persistent RSA signing keys across restarts, email OTP verification, password reset API (`ForgotPasswordDialog.vue` is UI-only), Google OAuth (`AuthView.vue` button shows a placeholder notice).
- **Gateway JWT verification**: Gateway forwards requests without validating JWTs (verification is enforced by downstream Resource Servers `auth`, `users`, and `courses` via JWKS).
- **Deployment & CI/CD**: Backend local Docker orchestration is implemented (`backend/Dockerfile`, `backend/compose.yml`, `backend/compose.oracle.yml`), while frontend containerization, production deployment manifests (e.g., Kubernetes), and CI/CD pipelines (`.github/workflows/`) do not exist yet (**Missing**).
- **Frontend automated tests**: No test runner (e.g., Vitest, Playwright) or test files exist in `frontend/`.

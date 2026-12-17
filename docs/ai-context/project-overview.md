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
| Security / JWT | `spring-boot-starter-security-oauth2-resource-server` (Nimbus JOSE/JWT + Spring Security) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml` |
| Persistence ORM | `spring-boot-starter-data-jpa` (`auth` persists `UserAccount` & `AuthRefreshToken` in Oracle; `users`/`courses` have no entities yet) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml`, `backend/auth/src/main/java/com/coursehub/auth/model/*.java`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Database Driver | Oracle JDBC (`com.oracle.database.jdbc:ojdbc11`) | `23.26.4.0.0` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml`, `backend/db-migration/pom.xml` |
| Database Migrations | Flyway (`flyway-maven-plugin` + `flyway-database-oracle`) | `12.4.0` (managed by Spring Boot `4.1.2`) | `backend/db-migration/pom.xml`, `backend/db-migration/src/main/resources/db/migration/V1__init_coursehub_schema.sql`, `V2__add_auth_refresh_token_and_update_user_account.sql` |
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
| `backend/db-migration/` | Centralized Flyway migration module (`V1__init_coursehub_schema.sql` + `V2__add_auth_refresh_token_and_update_user_account.sql` for 25 Oracle tables) + PowerShell helper `migrate.ps1`. | **Implemented** — Flyway `12.4.0` + `ojdbc11`, applied & verified on Oracle `COURSEHUB` schema (`V1` + `V2`) |
| `backend/api-gateway/` | HTTP entry point (port `8000`), path-based reverse proxy to backend services, CORS filter, aggregated Swagger UI (`/api/docs`). | **Implemented** (routing, CORS, Swagger aggregation; no JWT validation yet) |
| `backend/auth/` | Email-first authentication, registration, login, RS256 JWT access tokens, opaque refresh token rotation, logout, `/me` profile lookup (port `8081`). | **Implemented (Oracle JPA)** — Persists `USER_ACCOUNT` and hashed `AUTH_REFRESH_TOKEN` rows in Oracle via Spring Data JPA |
| `backend/users/` | Intended for user profiles, account status, and admin user management (port `8082`). | **Scaffold only** — Spring Boot main class, OpenAPI annotation, Oracle datasource config (`ddl-auto=none`), context test; no controllers/entities/services |
| `backend/courses/` | Intended for courses, categories, submission, and admin review (port `8083`). | **Scaffold only** — Spring Boot main class, OpenAPI annotation, Oracle datasource config (`ddl-auto=none`), context test; no controllers/entities/services |
| `docs/database/` | Oracle relational ERD design in DBML (`docs/database/coursehub.dbml`, synced with Flyway `V1` + `V2` migrations). | **Implemented** (25 tables designed) |
| `frontend/` | Vue 3 SPA for authentication, student overview, teacher studio preview, and interactive quiz studio/player preview (Vite default port `5173`). | **Partially implemented** — Auth + session lifecycle integrated with backend; Teacher Studio and Quiz Studio/Player are mock-data previews |
| `outputs/`, `tmp/` | Planning documents (`CourseHub_Plan_Vue3_Oracle.docx`, v0 UI prompts) and helper script (`tmp/update_coursehub_plan.py`). | Non-runtime planning artifacts |

## 4. Implementation Status Summary

### Implemented Features
- **API Gateway routing & CORS** (`backend/api-gateway/`): Proxies `/api/auth/**`, `/api/users/**`, `/api/courses/**` preserving method, path, query, and body; allows CORS from `http://localhost:5173`; hosts Swagger UI at `/api/docs`.
- **Auth Backend API (Oracle JPA)** (`backend/auth/`): Email check (`POST /api/auth/check-email`), registration with auto-login (`POST /api/auth/register`), login (`POST /api/auth/login`), single-use atomic refresh token rotation (`POST /api/auth/refresh`), idempotent logout (`POST /api/auth/logout`), current account lookup (`GET /api/auth/me`), BCrypt hashing, RS256 JWT signing/validation, structured JSON error responses, persisted in Oracle `USER_ACCOUNT` and `AUTH_REFRESH_TOKEN` (SHA-256 hashed).
- **Oracle Database Schema & Flyway Migrations** (`backend/db-migration/`, `docs/database/coursehub.dbml`, `backend/CourseHubDB.sql`, `backend/.env.example`): Centralized Flyway `12.4.0` module defining 25 Oracle-compatible tables across `V1__init_coursehub_schema.sql` and `V2__add_auth_refresh_token_and_update_user_account.sql` (`USER_ACCOUNT` with `ROLE`/`PHONE`/`AVATAR_URL`, `AUTH_REFRESH_TOKEN`, `COURSE`, `CHAPTER`, `LESSON`, `COURSE_ORDER`, `PAYMENT`, `PAYMENT_EVENT`, `ENROLLMENT`, `LESSON_PROGRESS`, `COURSE_REVIEW`, `QUIZ`, `QUESTION*`, `QUIZ_ATTEMPT`, `ATTEMPT_*`, etc.) with `GENERATED BY DEFAULT AS IDENTITY`, `CHECK` constraints, FK indexes, and `migrate.ps1` helper script.
- **Unified Backend Local Runner & Docker Compose Setup** (`backend/dev.ps1`, `backend/scripts/services.json`, `backend/Dockerfile`, `backend/.dockerignore`, `backend/compose.yml`, `backend/compose.oracle.yml`, `backend/ENVIRONMENT_GUIDE.md`): Hybrid one-command orchestration providing a Windows PowerShell JVM runner (`up`/`down`/`restart`/`status`/`logs`/`build`/`migrate*`, `-Only`/`-Exclude` filtering, ordered startup & healthchecks) and a shared multi-stage Dockerfile + Docker Compose stack (automatic one-shot Flyway `db-migrate`, host-Oracle default via `compose.yml`, optional containerized Oracle Free 23 overlay via `compose.oracle.yml`).
- **Frontend Auth & Session Lifecycle** (`frontend/src/views/auth/AuthView.vue`, `frontend/src/stores/auth.ts`, `frontend/src/services/sessionService.ts`, `frontend/src/router/index.ts`): Email-first 3-step UI, `localStorage` session persistence, automatic pre-expiry refresh (60s buffer), multi-tab locking via Web Locks API + `storage` sync, auth route guard protecting `/student/overview`.
- **Root Repository Documentation** (`README.md`): Synthesizes the product plan, current microservices/frontend architecture, Oracle schema overview, local setup, and roadmap.

### Partially Implemented Features
- **Oracle JPA Persistence in Services** (`backend/*/pom.xml`, `backend/*/src/main/resources/application.properties`, `backend/.env.example`): Oracle JDBC driver (`ojdbc11`), `spring-boot-starter-data-jpa`, `spring.jpa.hibernate.ddl-auto=none`, and `spring.jpa.open-in-view=false` are configured in `auth`, `users`, and `courses`, and the 25-table schema is provisioned via `backend/db-migration/`. **`backend/auth` actively persists `UserAccount` and `AuthRefreshToken` via Spring Data JPA**, while `users` and `courses` still have zero JPA `@Entity` classes or repositories.
- **Student Overview** (`frontend/src/views/student/StudentOverviewView.vue`): Authenticated welcome screen, navigation to `/quiz`, and logout work; *"Become a Teacher"* modal (`BecomeTeacherDialog.vue`) is a UI preview with no backend submission.
- **Teacher Course & Lesson Management** (`frontend/src/views/teacher/*.vue`, `frontend/src/stores/teacherCourses.ts`, `frontend/src/data/mock-teacher-courses.ts`): Rich interactive UI for course listing/filtering/sorting/pagination, course status transitions (submit for review / hide), course detail tabs (overview, curriculum, enrolled students), and lesson detail editing/comments/quiz builder. All data is local mock state, routes set `meta: { mockPreview: true }` to bypass auth, and no backend APIs are called.
- **Quiz Studio & Player Preview** (`frontend/src/views/quiz/*.vue`, `frontend/src/components/quiz/*.vue`, `frontend/src/stores/quiz.ts`, `frontend/src/data/mock-quizzes.ts`, `frontend/src/router/quiz-router.ts`): Interactive mock UI covering Quiz Hub (`/quiz`), AI/PDF generator preview (`/quiz/ai-generator`), 8-slide-type editor (`/quiz/editor/:quizId`), detail (`/quiz/:quizId`), lobby (`/quiz/:quizId/lobby`), and live gameplay (`/quiz/:quizId/play`). All state is local mock data with `meta: { mockPreview: true }`.
- **Home Page** (`frontend/src/views/HomeView.vue`, `frontend/src/stores/counter.ts`): Starter placeholder page with links to `/auth`, `/quiz`, and `/teacher/courses`, plus a counter store.

### Planned or Missing Features
- **Business logic in `users` and `courses` services**: No controllers, DTOs, services, entities, or repositories exist.
- **11 additional microservices documented in `backend/README.md`**: `Content` (`8084`), `Enrollment` (`8085`), `Payment` (`8086`), `Learning` (`8087`), `Q&A` (`8088`), `Live Class` (`8089`), `Media` (`8090`), `Notification` (`8091`), `Analytics` (`8092`), `Review` (`8093`), and `Search` (`8094`) do not exist in source.
- **Auth features**: Persistent RSA signing keys / JWKS endpoint, role/permission claims in JWT, email OTP verification, password reset API (`ForgotPasswordDialog.vue` is UI-only), Google OAuth (`AuthView.vue` button shows a placeholder notice).
- **Gateway & downstream JWT verification**: Gateway, `users`, and `courses` do not validate JWTs or include Spring Security.
- **Deployment & CI/CD**: Backend local Docker orchestration is implemented (`backend/Dockerfile`, `backend/compose.yml`, `backend/compose.oracle.yml`), while frontend containerization, production deployment manifests (e.g., Kubernetes), and CI/CD pipelines (`.github/workflows/`) do not exist yet (**Missing**).
- **Frontend automated tests**: No test runner (e.g., Vitest, Playwright) or test files exist in `frontend/`.

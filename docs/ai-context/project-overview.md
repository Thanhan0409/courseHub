# CourseHub — Project Overview

> **Analysis basis**: Direct inspection of repository source code, build manifests, and configuration files. No source code was modified.

## 1. Project Purpose

CourseHub is an online course platform (Vietnamese UI: *"Nền tảng khóa học trực tuyến"*) structured as a monorepo with a Spring Boot microservices backend and a Vue 3 TypeScript Single Page Application (SPA) frontend.

- Evidence: `frontend/src/views/HomeView.vue`, `frontend/index.html`, `backend/README.md`, `frontend/README.md`.
- Note: The repository root `README.md` is currently empty (`README.md`, 0 bytes).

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
| Persistence ORM | `spring-boot-starter-data-jpa` (dependency declared; no entities/repositories implemented yet) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Database Driver | Oracle JDBC (`com.oracle.database.jdbc:ojdbc11`) | `23.26.4.0.0` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Validation | `spring-boot-starter-validation` (Jakarta Bean Validation) | Managed by Spring Boot `4.1.2` | `backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml` |
| Observability | `spring-boot-starter-actuator` | Managed by Spring Boot `4.1.2` | All 4 service `pom.xml` files |
| JSON Serialization | Jackson 3 (`tools.jackson.databind.json.JsonMapper`) | Managed by Spring Boot `4.1.2` | `backend/auth/src/main/java/com/coursehub/auth/config/SecurityConfig.java` |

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
| `backend/api-gateway/` | HTTP entry point (port `8000`), path-based reverse proxy to backend services, CORS filter, aggregated Swagger UI (`/api/docs`). | **Implemented** (routing, CORS, Swagger aggregation; no JWT validation yet) |
| `backend/auth/` | Email-first authentication, registration, login, RS256 JWT access tokens, opaque refresh token rotation, logout, `/me` profile lookup (port `8081`). | **Implemented (in-memory)** — Oracle JDBC/JPA dependency wired, but persistence uses `ConcurrentHashMap` |
| `backend/users/` | Intended for user profiles, account status, and admin user management (port `8082`). | **Scaffold only** — Spring Boot main class, OpenAPI annotation, Oracle datasource config, context test; no controllers/entities/services |
| `backend/courses/` | Intended for courses, categories, submission, and admin review (port `8083`). | **Scaffold only** — Spring Boot main class, OpenAPI annotation, Oracle datasource config, context test; no controllers/entities/services |
| `frontend/` | Vue 3 SPA for authentication, student overview, and teacher studio preview (Vite default port `5173`). | **Partially implemented** — Auth + session lifecycle integrated with backend; Teacher Studio is mock-data preview |
| `outputs/`, `tmp/` | Planning documents (`CourseHub_Plan_Vue3_Oracle.docx`, v0 UI prompts) and helper script (`tmp/update_coursehub_plan.py`). | Non-runtime planning artifacts |

## 4. Implementation Status Summary

### Implemented Features
- **API Gateway routing & CORS** (`backend/api-gateway/`): Proxies `/api/auth/**`, `/api/users/**`, `/api/courses/**` preserving method, path, query, and body; allows CORS from `http://localhost:5173`; hosts Swagger UI at `/api/docs`.
- **Auth Backend API (in-memory)** (`backend/auth/`): Email check (`POST /api/auth/check-email`), registration with auto-login (`POST /api/auth/register`), login (`POST /api/auth/login`), single-use refresh token rotation (`POST /api/auth/refresh`), idempotent logout (`POST /api/auth/logout`), current account lookup (`GET /api/auth/me`), BCrypt hashing, RS256 JWT signing/validation, structured JSON error responses.
- **Frontend Auth & Session Lifecycle** (`frontend/src/views/auth/AuthView.vue`, `frontend/src/stores/auth.ts`, `frontend/src/services/sessionService.ts`, `frontend/src/router/index.ts`): Email-first 3-step UI, `localStorage` session persistence, automatic pre-expiry refresh (60s buffer), multi-tab locking via Web Locks API + `storage` sync, auth route guard protecting `/student/overview`.

### Partially Implemented Features
- **Oracle Database Integration** (`backend/*/pom.xml`, `backend/*/src/main/resources/application.properties`, `backend/.env`): Oracle JDBC driver (`ojdbc11`) and `spring-boot-starter-data-jpa` are configured in `auth`, `users`, and `courses`, and `backend/.env` supplies datasource variables. However, **zero JPA entities, repositories, or SQL migrations exist in source**.
- **Student Overview** (`frontend/src/views/student/StudentOverviewView.vue`): Authenticated welcome screen and logout work; *"Become a Teacher"* modal (`BecomeTeacherDialog.vue`) is a UI preview with no backend submission.
- **Teacher Course & Lesson Management** (`frontend/src/views/teacher/*.vue`, `frontend/src/stores/teacherCourses.ts`, `frontend/src/data/mock-teacher-courses.ts`): Rich interactive UI for course listing/filtering/sorting/pagination, course status transitions (submit for review / hide), course detail tabs (overview, curriculum, enrolled students), and lesson detail editing/comments/quiz builder. All data is local mock state, routes set `meta: { mockPreview: true }` to bypass auth, and no backend APIs are called.
- **Home Page** (`frontend/src/views/HomeView.vue`, `frontend/src/stores/counter.ts`): Starter placeholder page with a counter store and link to `/auth`.

### Planned or Missing Features
- **Business logic in `users` and `courses` services**: No controllers, DTOs, services, entities, or repositories exist.
- **11 additional microservices documented in `backend/README.md`**: `Content` (`8084`), `Enrollment` (`8085`), `Payment` (`8086`), `Learning` (`8087`), `Q&A` (`8088`), `Live Class` (`8089`), `Media` (`8090`), `Notification` (`8091`), `Analytics` (`8092`), `Review` (`8093`), and `Search` (`8094`) do not exist in source.
- **Auth features**: Persistent account & refresh-token storage in Oracle, persistent RSA signing keys / JWKS endpoint, role/permission claims in JWT, email OTP verification, password reset API (`ForgotPasswordDialog.vue` is UI-only), Google OAuth (`AuthView.vue` button shows a placeholder notice).
- **Gateway & downstream JWT verification**: Gateway, `users`, and `courses` do not validate JWTs or include Spring Security.
- **Deployment & CI/CD**: No `Dockerfile`, `docker-compose.yml`, Kubernetes manifests, or `.github/workflows/` exist in the repository (**Unknown / Missing**).
- **Frontend automated tests**: No test runner (e.g., Vitest, Playwright) or test files exist in `frontend/`.

# CourseHub — System Architecture Analysis

> **Analysis basis**: Inspected all files in `backend/` and `frontend/`. Planned architecture from `backend/README.md` is explicitly distinguished from implemented architecture.

## 1. Actual Implemented Architecture

CourseHub currently implements a **browser SPA + Servlet API Gateway + Spring Boot microservices (`auth`, `users`, `courses` with Oracle JPA, JWKS-based JWT/RBAC, autonomous per-service Flyway migrations, and RabbitMQ inter-service messaging)** using a **1:1 Schema-per-Service** architecture on a single Oracle Database Server (`FREEPDB1`: `CH_AUTH`, `CH_USERS`, `CH_COURSES`). The Auth, Teacher Registration (`users`), and Teacher Course/Chapter/Lesson (`courses`) APIs are implemented; Auth, Teacher Registration, and Course CRUD are connected end-to-end with the frontend, while Course Chapters/Lessons/Students tabs and Quiz Studio on the frontend remain local previews pending wiring.

```text
+-------------------------------------------------------------------+
| Browser (Vue 3 + TypeScript + Pinia + Vue Router)                 |
| Origin: http://localhost:5173 (Vite dev server)                   |
|                                                                   |
|  [Auth, Student & Teacher]      [Quiz Preview Routes]             |
|  - /auth, /student/overview     - /quiz/**                        |
|  - /teacher/courses/** (RBAC)   - meta.mockPreview = true         |
|  - fetch -> Gateway (+Bearer)   - Local Pinia + static mock data  |
|  - localStorage + Web Locks                                       |
+-----------------------------+-------------------------------------+
                              | HTTP/JSON (CORS allowed for :5173)
                              | Authorization: Bearer <RS256 JWT>
                              v
+-------------------------------------------------------------------+
| backend/api-gateway (Port 8000, Spring Cloud Gateway WebMVC)      |
| - CorsFilter (http://localhost:5173 only)                         |
| - Aggregated Swagger UI at /api/docs                              |
| - Path-based forwarding (preserves full path/query/method/body)   |
| - NO authentication/JWT validation at Gateway                     |
+----------------+------------------------+-------------------------+
                 |                        |                         |
   /api/auth/**  |          /api/users/** |          /api/courses/**|
                 v                        v                         v
+-------------------------+   +-----------------------+   +-----------------------+
| backend/auth (8081)     |   | backend/users (8082)  |   | backend/courses (8083)|
| - Spring Security       |<--+-- JWKS public key ----+---+-- JWKS public key     |
|   OAuth2 Resource Srv   |   | - OAuth2 Resource Srv |   | - OAuth2 Resource Srv |
| - RS256 JWT (+role)     |   |   (JWKS + ROLE_*)     |   |   (JWKS + RBAC)       |
| - /.well-known/jwks.json|   | - /me & Teacher Reg   |   | - Categories, Courses |
| - Flyway V1 (CH_AUTH)   |   | - Flyway V1 (CH_USERS)|   |   Chapters, Lessons,  |
|   AUTH_ACCOUNT (+admin),|   |   USER_PROFILE,       |   |   Cloudinary Upload   |
|   AUTH_REFRESH_TOKEN    |   |   TEACHER_REGISTRATION|   | - Flyway V1(CH_COURSES|
+-----+-------------+-----+   +-----+-----------+-----+   +-----------+-----------+
      |             ^               |           |                     |
      | RabbitMQ    | AMQP RPC      |           |                     |
      | (events)    +--- RabbitMQ --+           |                     |
      v             (user.get / promote)        v                     v
+------------+      +---------------------------------------------------------+
| RabbitMQ   |      | Single Oracle DB Server (FREEPDB1, ojdbc11 23.26.4)     |
| :5672/:15672      | 1:1 Isolated Least-Privilege Schemas (db-bootstrap):    |
| - events   |      |   CH_AUTH (2t)  |  CH_USERS (2t)  |  CH_COURSES (8t)    |
| - dlx/dlq  |      |   (Zero cross-schema DB FKs; logical IDs only)          |
| - rpc      |      +---------------------------------------------------------+
+------------+
```

## 2. Module Dependencies and Communication

### Build-Time Module Structure (`backend/pom.xml`)
- `backend/pom.xml` is an aggregator POM (`<packaging>pom</packaging>`) declaring 4 independent modules: `api-gateway`, `auth`, `users`, `courses` (the legacy centralized `db-migration` module was retired in favor of autonomous per-service Flyway migrations plus one-time DBA scripts in `backend/db-bootstrap/`).
- Each module inherits directly from `org.springframework.boot:spring-boot-starter-parent:4.1.2` (not from the aggregator POM), and **there is no shared library module** (`common`/`shared` does not exist).
- There are **zero compile-time dependencies** between the 4 backend modules.

### Runtime Inter-Service Communication
- **Frontend → API Gateway**: Direct browser `fetch` calls to `VITE_API_BASE_URL` (default `http://localhost:8000`) via `frontend/src/api/httpClient.ts`.
- **API Gateway → Backend Services**: Synchronous HTTP forwarding configured in `backend/api-gateway/src/main/resources/application.properties`:
  - `auth`: `${AUTH_SERVICE_URL:http://localhost:${AUTH_PORT:8081}}` for `Path=/api/auth/**`
  - `users`: `${USERS_SERVICE_URL:http://localhost:${USERS_PORT:8082}}` for `Path=/api/users/**`
  - `courses`: `${COURSES_SERVICE_URL:http://localhost:${COURSES_PORT:8083}}` for `Path=/api/courses/**`
  - Gateway preserves the exact original path, query string, HTTP method, and request body (verified by `GatewayRoutingTests.java`).
  - Under Docker Compose (`backend/compose.yml`), `api-gateway` receives container DNS overrides (`AUTH_SERVICE_URL=http://auth:8081`, `USERS_SERVICE_URL=http://users:8082`, `COURSES_SERVICE_URL=http://courses:8083`) and waits for all downstream services to report `service_healthy`.
- **Service-to-Service Communication**:
  - **JWKS (HTTP)**: `users` and `courses` lazily fetch `auth`'s RSA public key via `GET ${AUTH_SERVICE_URL}/api/auth/.well-known/jwks.json` using Spring Security's `NimbusJwtDecoder.withJwkSetUri(...)` (cached in memory).
  - **RabbitMQ (`spring-boot-starter-amqp`)**: decouples `auth` (`CH_AUTH`) and `users` (`CH_USERS`) without internal HTTP controllers:
    - Async Topic Exchange `coursehub.events` (`auth.user.registered` → `users.auth-user-registered.queue`, backed by DLX `coursehub.dlx` / DLQ `users.auth-user-registered.dlq`) syncs newly registered users into `CH_USERS.USER_PROFILE` idempotently.
    - AMQP Direct RPC Exchange `coursehub.rpc` (`auth.user.get` and `auth.user.promote-teacher`) supports lazy profile backfill and synchronous student-to-teacher promotion in `CH_AUTH` before returning `201 Created`.
  - **Future Streaming**: Apache Kafka is planned for future high-throughput features (Analytics, Search index sync, video heartbeat tracking, Audit log).
- **Service Discovery**: **None implemented** (static URLs / environment variables only; no Eureka/Consul).

### Documentation vs. Implementation Discrepancies Found
1. **Ephemeral JWT Signing Keys**: While `backend/auth` persists accounts (`USER_ACCOUNT`) and hashed refresh tokens (`AUTH_REFRESH_TOKEN`) in Oracle and publishes its public RSA key via `GET /api/auth/.well-known/jwks.json`, `JwtConfig.java` still generates an ephemeral in-memory RSA-2048 keypair at startup (restarting `auth` rotates the `kid` and invalidates active 15-minute access JWTs until clients refresh).
2. **Gateway Security**: `GatewayCorsConfiguration.java` implements CORS for `http://localhost:5173`, while Gateway JWT verification is **not** implemented (JWT signature, issuer, expiration, and RBAC validation run inside each Resource Server: `auth`, `users`, and `courses`).
3. **Remaining Unconsumed Read Endpoints**: `GET /api/auth/me`, `GET /api/users/me`, and `GET /api/users/me/teacher-registration` (history list) are implemented on the backend but not yet consumed by the frontend; Teacher Registration (`config` + `POST`) and all `backend/courses` endpoints are now wired end-to-end.

## 3. Important Design Patterns Identified

### Backend Patterns
1. **API Gateway / Reverse Proxy Pattern** (`backend/api-gateway/`): Single entry point consolidating routing, CORS policy, and OpenAPI documentation (`/api/docs`) across services using Spring Cloud Gateway **WebMVC** (servlet stack, not reactive WebFlux).
2. **Layered Service Architecture (`auth`, `users`, `courses`)**: `Controller` → `Service` → `Repository` (Spring Data `JpaRepository` + `JpaSpecificationExecutor` in `courses`) → `Model` (bounded-context JPA `@Entity` classes mapped 1-to-1 to Oracle tables), with explicit separation of HTTP `dto` records from JPA entities and centralized error mapping via `@RestControllerAdvice`.
3. **Database-Enforced Uniqueness, Pessimistic Locking & Atomic Concurrency**:
   - Duplicate registration races in `auth` are enforced by Oracle's `UX_USER_ACCOUNT_EMAIL` unique constraint (`saveAndFlush` + `DataIntegrityViolationException` → `409 EMAIL_ALREADY_EXISTS`).
   - Concurrent refresh token rotation in `auth` is enforced atomically via a single JPQL `UPDATE ... WHERE tokenHash = :hash AND revokedAt IS NULL AND expiresAt > :now` inside `@Transactional`.
   - Concurrent teacher registration in `users` is guarded by `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`) on `UserAccountRepository.findByIdForUpdate` inside `@Transactional`.
   - Category replacement in `courses` explicitly calls `courseCategoryRepository.flush()` after `deleteByCourseId` before inserting updated links to satisfy Oracle's `UX_COURSE_CATEGORY_PAIR` constraint, and list endpoints batch-load related categories/thumbnails/reviews via `IN (...)` queries to avoid N+1 queries.
4. **Input Normalization in Compact Record Constructors**: Java `record` compact constructors trim/normalize inputs *before* Bean Validation executes across `auth`, `users`, and `courses`.
5. **Stateless RS256 Access JWT (JWKS + RBAC) + Persistent Rotating Opaque Refresh Token**:
   - Short-lived asymmetric RS256 access tokens (15 min) carrying `iss`, `sub`, and `role` claims are signed by `auth`, exposed via `GET /api/auth/.well-known/jwks.json`, and verified independently by `users` and `courses` with `JwtAuthenticationConverter` mapping `role` → `ROLE_*`.
   - After a 0 VND student-to-teacher upgrade in `users`, calling `POST /api/auth/refresh` issues a fresh Access JWT reflecting the new `TEACHER` role from Oracle DB.
   - Single-use 256-bit random refresh tokens (7 days) persisted in Oracle `AUTH_REFRESH_TOKEN` only as SHA-256 Base64URL hashes.
6. **Injectable `Clock` Bean & UTC JDBC Mapping**: Configured across `auth`, `users`, and `courses` with `hibernate.jdbc.time_zone=UTC` and `hibernate.type.preferred_instant_jdbc_type=TIMESTAMP` for Oracle `TIMESTAMP` columns.

### Frontend Patterns
1. **Strict Layered Client Architecture (`auth`, `users`, `courses`)**:
   - `views/` → `stores/` (Pinia) → `services/` → `mappers/` + `api/` (`httpClient.ts`) → `dtos/` / `models/`.
   - Separates wire contracts (`src/dtos/*.dto.ts`) from domain models (`src/models/*.ts`, e.g., seconds TTL → epoch timestamps in `authMapper.ts`; backend status/sort enums and 0-based pages → Vietnamese labels and 1-based pages in `courseMapper.ts`).
2. **Modular Domain Routing + Role Guard & Preview Bypass** (`src/router/*.ts`): Routes are split by domain (`auth-router.ts`, `student-router.ts`, `teacher-router.ts`, `quiz-router.ts`, `public-router.ts`). `router.beforeEach` enforces `meta.requiresAuth` via `auth.ensureValidSession()` and `meta.allowedRoles` (`['TEACHER', 'ADMIN']` on `/teacher/**`), while bypassing auth for `meta.mockPreview` (`/quiz/**`).
3. **Cross-Tab Session Synchronization & Single-Flight Token Refresh** (`src/stores/auth.ts`):
   - In-tab deduplication via shared `refreshPromise` (with `refreshSession(force = true)` used right after student-to-teacher upgrade).
   - Cross-tab mutual exclusion via Web Locks API (`navigator.locks.request('coursehub-auth-token-refresh', ...)`).
   - Cross-tab reactivity via `window.addEventListener('storage', ...)` and custom DOM events (`coursehub:auth-session-expired`, `coursehub:auth-session-restored`) bridging the Pinia store and Vue Router without circular imports.
4. **Mock-First UI Prototyping** (`src/stores/quiz.ts`, `src/data/mock-quizzes.ts`, and preview tabs in `TeacherCourseDetailView.vue` / `TeacherLessonDetailView.vue`): Quiz Studio/Player and course curriculum/students previews remain in-memory until Content, Enrollment, and Quiz backend services exist.

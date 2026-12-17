# CourseHub — System Architecture Analysis

> **Analysis basis**: Inspected all files in `backend/` and `frontend/`. Planned architecture from `backend/README.md` is explicitly distinguished from implemented architecture.

## 1. Actual Implemented Architecture

CourseHub currently implements a **browser SPA + Servlet API Gateway + Spring Boot microservices + centralized Flyway Oracle migration module** architecture where **only the Auth vertical slice is connected end-to-end (including live Oracle persistence)**, while `users` and `courses` are runnable scaffolds, the 25-table Oracle schema is managed by `backend/db-migration`, and Teacher Studio + Quiz Studio run on frontend mock data.

```text
+-------------------------------------------------------------------+
| Browser (Vue 3 + TypeScript + Pinia + Vue Router)                 |
| Origin: http://localhost:5173 (Vite dev server)                   |
|                                                                   |
|  [Auth & Student Routes]        [Teacher & Quiz Preview Routes]   |
|  - /auth, /student/overview     - /teacher/courses/**, /quiz/**   |
|  - Uses fetch -> Gateway        - meta.mockPreview = true         |
|  - localStorage + Web Locks     - Local Pinia + static mock data  |
+-----------------------------+-------------------------------------+
                              | HTTP/JSON (CORS allowed for :5173)
                              | Authorization: Bearer <RS256 JWT> (ready in httpClient)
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
| - Spring Security       |   | - Spring WebMVC       |   | - Spring WebMVC       |
|   OAuth2 Resource Srv   |   | - Spring Data JPA     |   | - Spring Data JPA     |
| - Oracle JPA entities:  |   | - OpenAPI docs only   |   | - OpenAPI docs only   |
|   UserAccount,          |   | - NO controllers yet  |   | - NO controllers yet  |
|   AuthRefreshToken      |   | - NO entities yet     |   | - NO entities yet     |
| - Ephemeral RSA-2048    |   | - Oracle JPA cfg'd    |   | - Oracle JPA cfg'd    |
| - UTC TIMESTAMP config  |   |   (ddl-auto=none)     |   |   (ddl-auto=none)     |
+------------+------------+   +-----------+-----------+   +-----------+-----------+
             |                            |                           |
             +----------------------------+---------------------------+
                                          |
                                          v
             +--------------------------------------------------------+
             | Oracle Database (ojdbc11 23.26.4.0.0)                  |
             | Configured via backend/.env (SPRING_DATASOURCE_*)      |
             | 25 tables managed by backend/db-migration (Flyway 12.4)|
             +----------------------------^---------------------------+
                                          | Flyway CLI / migrate.ps1
             +----------------------------+---------------------------+
             | backend/db-migration (Maven Flyway plugin, non-HTTP)   |
             | V1 (24 tables) + V2 (AUTH_REFRESH_TOKEN + USER_ACCOUNT)|
             +--------------------------------------------------------+
```

## 2. Module Dependencies and Communication

### Build-Time Module Structure (`backend/pom.xml`)
- `backend/pom.xml` is an aggregator POM (`<packaging>pom</packaging>`) declaring 5 independent modules: `db-migration`, `api-gateway`, `auth`, `users`, `courses`.
- Each module inherits directly from `org.springframework.boot:spring-boot-starter-parent:4.1.2` (not from the aggregator POM), and **there is no shared library module** (`common`/`shared` does not exist).
- There are **zero compile-time dependencies** between the 5 backend modules.

### Runtime Inter-Service Communication
- **Frontend → API Gateway**: Direct browser `fetch` calls to `VITE_API_BASE_URL` (default `http://localhost:8000`) via `frontend/src/api/httpClient.ts`.
- **API Gateway → Backend Services**: Synchronous HTTP forwarding configured in `backend/api-gateway/src/main/resources/application.properties`:
  - `auth`: `${AUTH_SERVICE_URL:http://localhost:${AUTH_PORT:8081}}` for `Path=/api/auth/**`
  - `users`: `${USERS_SERVICE_URL:http://localhost:${USERS_PORT:8082}}` for `Path=/api/users/**`
  - `courses`: `${COURSES_SERVICE_URL:http://localhost:${COURSES_PORT:8083}}` for `Path=/api/courses/**`
  - Gateway preserves the exact original path, query string, HTTP method, and request body (verified by `GatewayRoutingTests.java`).
  - Under Docker Compose (`backend/compose.yml`), `api-gateway` receives container DNS overrides (`AUTH_SERVICE_URL=http://auth:8081`, `USERS_SERVICE_URL=http://users:8082`, `COURSES_SERVICE_URL=http://courses:8083`) and waits for all downstream services to report `service_healthy`.
- **Service-to-Service Communication**: **None implemented**. No REST client (`RestClient`, `WebClient`, OpenFeign), gRPC, or message broker (Kafka/RabbitMQ) exists in any `pom.xml` or Java source file.
- **Service Discovery**: **None implemented** (static URLs / environment variables only; no Eureka/Consul).

### Documentation vs. Implementation Discrepancies Found
1. **Ephemeral JWT Signing Keys**: While `backend/auth` now persists accounts (`USER_ACCOUNT`) and hashed refresh tokens (`AUTH_REFRESH_TOKEN`) in Oracle so accounts and refresh tokens survive service restarts, `JwtConfig.java` still generates an ephemeral in-memory RSA-2048 keypair at startup (restarting `auth` invalidates active 15-minute access JWTs until clients refresh).
2. **Gateway Security**: `GatewayCorsConfiguration.java` implements CORS for `http://localhost:5173`, while Gateway JWT verification is **not** implemented yet (JWT verification currently runs only in `backend/auth`).
3. **Auth `/me` Endpoint Usage**: `backend/auth` implements `GET /api/auth/me`, but the frontend does not currently call `/api/auth/me` (user account info is taken from `AuthResponse` and persisted in `localStorage`).

## 3. Important Design Patterns Identified

### Backend Patterns
1. **API Gateway / Reverse Proxy Pattern** (`backend/api-gateway/`): Single entry point consolidating routing, CORS policy, and OpenAPI documentation (`/api/docs`) across services using Spring Cloud Gateway **WebMVC** (servlet stack, not reactive WebFlux).
2. **Layered Service Architecture (in `auth`)**: `Controller` → `Service` → `Repository` (Spring Data `JpaRepository`) → `Model` (JPA `@Entity` classes mapped 1-to-1 to Oracle tables `UserAccount`, `AuthRefreshToken`), with explicit separation of HTTP `dto` records from JPA entities and centralized error mapping via `@RestControllerAdvice` (`AuthExceptionHandler`).
3. **Database-Enforced Uniqueness & Atomic Concurrency** (`AuthService.register`, `RefreshTokenRepository.consumeByTokenHash`):
   - Duplicate registration races are enforced by Oracle's `UX_USER_ACCOUNT_EMAIL` unique constraint (`saveAndFlush` + `DataIntegrityViolationException` → `409 EMAIL_ALREADY_EXISTS`).
   - Concurrent refresh token rotation is enforced atomically via a single JPQL `UPDATE ... SET revokedAt = :now WHERE tokenHash = :hash AND revokedAt IS NULL AND expiresAt > :now`, wrapped in `@Transactional` on `AuthService.refresh(...)`.
4. **Input Normalization in Compact Record Constructors** (`CheckEmailRequest`, `LoginRequest`, `RegisterRequest`): Java `record` compact constructors trim/lowercase inputs *before* Bean Validation executes.
5. **Stateless Access JWT + Persistent Rotating Opaque Refresh Token** (`JwtConfig`, `JwtService`, `RefreshTokenService`):
   - Short-lived asymmetric RS256 access tokens (15 min) validated via Spring Security OAuth2 Resource Server.
   - Single-use 256-bit random refresh tokens (7 days) persisted in Oracle `AUTH_REFRESH_TOKEN` only as SHA-256 Base64URL hashes, with atomic single-use rotation and idempotent logout revocation (`REVOKED_AT`).
6. **Injectable `Clock` Bean & UTC JDBC Mapping** (`JwtConfig.clock()`, `backend/auth/src/main/resources/application.properties`): Enables deterministic UTC timestamp handling with `hibernate.jdbc.time_zone=UTC` and `hibernate.type.preferred_instant_jdbc_type=TIMESTAMP` for Oracle `TIMESTAMP` columns.

### Frontend Patterns
1. **Strict Layered Client Architecture (Auth slice)**:
   - `views/` → `stores/` (Pinia) → `services/` → `mappers/` + `api/` (`httpClient.ts`) → `dtos/` / `models/`.
   - Separates wire contracts (`src/dtos/auth.dto.ts`) from domain models (`src/models/*.ts`, where `expiresIn` seconds are converted to epoch timestamps `expiresAt` / `refreshExpiresAt` by `src/mappers/authMapper.ts`).
2. **Modular Domain Routing + Guard Bypass for Mock Previews** (`src/router/*.ts`): Routes are split by domain (`auth-router.ts`, `student-router.ts`, `teacher-router.ts`, `quiz-router.ts`, `public-router.ts`). `router.beforeEach` enforces `meta.requiresAuth` via `auth.ensureValidSession()`, while explicitly bypassing auth for `meta.mockPreview`.
3. **Cross-Tab Session Synchronization & Single-Flight Token Refresh** (`src/stores/auth.ts`):
   - In-tab deduplication via shared `refreshPromise`.
   - Cross-tab mutual exclusion via Web Locks API (`navigator.locks.request('coursehub-auth-token-refresh', ...)`).
   - Cross-tab reactivity via `window.addEventListener('storage', ...)` and custom DOM events (`coursehub:auth-session-expired`, `coursehub:auth-session-restored`) bridging the Pinia store and Vue Router without circular imports.
4. **Mock-First UI Prototyping** (`src/stores/teacherCourses.ts`, `src/data/mock-teacher-courses.ts`, `src/stores/quiz.ts`, `src/data/mock-quizzes.ts`): Teacher Studio and Quiz Studio/Player views operate directly against in-memory reactive Pinia state without an API/service layer yet.

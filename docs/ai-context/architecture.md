# CourseHub — System Architecture Analysis

> **Analysis basis**: Inspected all files in `backend/` and `frontend/`. Planned architecture from `backend/README.md` is explicitly distinguished from implemented architecture.

## 1. Actual Implemented Architecture

CourseHub currently implements a **browser SPA + Servlet API Gateway + Spring Boot microservices** architecture where **only the Auth vertical slice is connected end-to-end**, while `users` and `courses` are runnable scaffolds and Teacher Studio runs on frontend mock data.

```text
+-------------------------------------------------------------------+
| Browser (Vue 3 + TypeScript + Pinia + Vue Router)                 |
| Origin: http://localhost:5173 (Vite dev server)                   |
|                                                                   |
|  [Auth & Student Routes]        [Teacher Preview Routes]          |
|  - /auth, /student/overview     - /teacher/courses/**             |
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
| - In-memory accounts    |   | - OpenAPI docs only   |   | - OpenAPI docs only   |
| - In-memory refresh reg |   | - NO controllers yet  |   | - NO controllers yet  |
| - Ephemeral RSA-2048    |   | - NO entities yet     |   | - NO entities yet     |
| - Oracle JPA configured |   | - Oracle JPA cfg'd    |   | - Oracle JPA cfg'd    |
|   (unused by code)      |   |   (unused by code)    |   |   (unused by code)    |
+------------+------------+   +-----------+-----------+   +-----------+-----------+
             |                            |                           |
             +----------------------------+---------------------------+
                                          |
                                          v
             +--------------------------------------------------------+
             | Oracle Database (ojdbc11 23.26.4.0.0)                  |
             | Configured via backend/.env (SPRING_DATASOURCE_*)      |
             | Schema/tables NOT defined in repository source         |
             +--------------------------------------------------------+
```

## 2. Module Dependencies and Communication

### Build-Time Module Structure (`backend/pom.xml`)
- `backend/pom.xml` is an aggregator POM (`<packaging>pom</packaging>`) declaring 4 independent modules: `api-gateway`, `auth`, `users`, `courses`.
- Each service inherits directly from `org.springframework.boot:spring-boot-starter-parent:4.1.2` (not from the aggregator POM), and **there is no shared library module** (`common`/`shared` does not exist).
- There are **zero compile-time dependencies** between the 4 backend modules.

### Runtime Inter-Service Communication
- **Frontend → API Gateway**: Direct browser `fetch` calls to `VITE_API_BASE_URL` (default `http://localhost:8000`) via `frontend/src/api/httpClient.ts`.
- **API Gateway → Backend Services**: Synchronous HTTP forwarding configured in `backend/api-gateway/src/main/resources/application.properties`:
  - `auth`: `${AUTH_SERVICE_URL:http://localhost:${AUTH_PORT:8081}}` for `Path=/api/auth/**`
  - `users`: `${USERS_SERVICE_URL:http://localhost:${USERS_PORT:8082}}` for `Path=/api/users/**`
  - `courses`: `${COURSES_SERVICE_URL:http://localhost:${COURSES_PORT:8083}}` for `Path=/api/courses/**`
  - Gateway preserves the exact original path, query string, HTTP method, and request body (verified by `GatewayRoutingTests.java`).
- **Service-to-Service Communication**: **None implemented**. No REST client (`RestClient`, `WebClient`, OpenFeign), gRPC, or message broker (Kafka/RabbitMQ) exists in any `pom.xml` or Java source file.
- **Service Discovery**: **None implemented** (static URLs / environment variables only; no Eureka/Consul).

### Documentation vs. Implementation Discrepancies Found
1. **Database Engine**: `backend/README.md` (lines 63–69) documents PostgreSQL (`jdbc:postgresql://...`), whereas actual `pom.xml` and `application.properties` in `auth`, `users`, and `courses` configure **Oracle Database** (`com.oracle.database.jdbc:ojdbc11`, `oracle.jdbc.OracleDriver`).
2. **Auth Database Dependency**: `backend/auth/README.md` (line 186) states *"Chưa có database"*, and runtime storage is indeed in-memory (`InMemoryAccountRepository`), **but** `backend/auth/pom.xml` and `backend/auth/src/main/resources/application.properties` now include `spring-boot-starter-data-jpa`, `ojdbc11`, and Oracle datasource properties loaded from `backend/.env`.
3. **Gateway Security**: `backend/README.md` (line 4) mentions the Gateway *"can perform initial JWT checks"*, and line 92 says CORS is outside setup. In actual code, `GatewayCorsConfiguration.java` **is** implemented, while Gateway JWT verification is **not** implemented.
4. **Auth `/me` Endpoint Usage**: `backend/auth` implements `GET /api/auth/me`, but the frontend does not currently call `/api/auth/me` (user account info is taken from `AuthResponse` and persisted in `localStorage`).

## 3. Important Design Patterns Identified

### Backend Patterns
1. **API Gateway / Reverse Proxy Pattern** (`backend/api-gateway/`): Single entry point consolidating routing, CORS policy, and OpenAPI documentation (`/api/docs`) across services using Spring Cloud Gateway **WebMVC** (servlet stack, not reactive WebFlux).
2. **Layered Service Architecture (in `auth`)**: `Controller` → `Service` → `Repository` with explicit separation of HTTP `dto` records from internal `model` (`Account`) and centralized error mapping via `@RestControllerAdvice` (`AuthExceptionHandler`).
3. **Repository Interface Abstraction** (`backend/auth/src/main/java/com/coursehub/auth/repository/AccountRepository.java`): Decouples `AuthService` from storage (`InMemoryAccountRepository`), designed to be swapped for a persistent Oracle/JPA implementation later.
4. **Input Normalization in Compact Record Constructors** (`CheckEmailRequest`, `LoginRequest`, `RegisterRequest`): Java `record` compact constructors trim/lowercase inputs *before* Bean Validation executes.
5. **Stateless Access JWT + Rotating Opaque Refresh Token** (`JwtConfig`, `JwtService`, `RefreshTokenService`):
   - Short-lived asymmetric RS256 access tokens (15 min) validated via Spring Security OAuth2 Resource Server.
   - Single-use 256-bit random refresh tokens (7 days) stored only as SHA-256 hashes; atomic `ConcurrentHashMap.remove(...)` prevents concurrent double-rotation.
6. **Injectable `Clock` Bean** (`JwtConfig.clock()`): Enables deterministic time-based token issuance and expiration validation.

### Frontend Patterns
1. **Strict Layered Client Architecture (Auth slice)**:
   - `views/` → `stores/` (Pinia) → `services/` → `mappers/` + `api/` (`httpClient.ts`) → `dtos/` / `models/`.
   - Separates wire contracts (`src/dtos/auth.dto.ts`) from domain models (`src/models/*.ts`, where `expiresIn` seconds are converted to epoch timestamps `expiresAt` / `refreshExpiresAt` by `src/mappers/authMapper.ts`).
2. **Modular Domain Routing + Guard Bypass for Mock Previews** (`src/router/*.ts`): Routes are split by domain (`auth-router.ts`, `student-router.ts`, `teacher-router.ts`, `public-router.ts`). `router.beforeEach` enforces `meta.requiresAuth` via `auth.ensureValidSession()`, while explicitly bypassing auth for `meta.mockPreview`.
3. **Cross-Tab Session Synchronization & Single-Flight Token Refresh** (`src/stores/auth.ts`):
   - In-tab deduplication via shared `refreshPromise`.
   - Cross-tab mutual exclusion via Web Locks API (`navigator.locks.request('coursehub-auth-token-refresh', ...)`).
   - Cross-tab reactivity via `window.addEventListener('storage', ...)` and custom DOM events (`coursehub:auth-session-expired`, `coursehub:auth-session-restored`) bridging the Pinia store and Vue Router without circular imports.
4. **Mock-First UI Prototyping** (`src/stores/teacherCourses.ts`, `src/data/mock-teacher-courses.ts`): Teacher views operate directly against in-memory reactive state without an API/service layer yet.

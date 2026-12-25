# CourseHub — Backend Architecture

> **Analysis basis**: Full inspection of all Java source files, `pom.xml` files, `application.properties`, `db-bootstrap/`, per-service Flyway migrations, orchestration scripts (`dev.ps1`, `scripts/services.json`), Docker definitions (`Dockerfile`, `.dockerignore`, `compose.yml`, `compose.oracle.yml`), and test suites across `backend/api-gateway`, `backend/auth`, `backend/users`, and `backend/courses`.

## 1. Backend Modules Overview

| Module | Artifact | Default Port | Oracle Schema / Env Overrides | Status |
| :--- | :--- | :---: | :--- | :--- |
| `backend/api-gateway` | `com.coursehub:api-gateway` | `8000` | None (`GATEWAY_PORT`, `AUTH_PORT`, `USERS_PORT`, `COURSES_PORT`, `*_SERVICE_URL`) | **Implemented** (routing, CORS, unified Swagger UI) |
| `backend/auth` | `com.coursehub:auth` | `8081` | `CH_AUTH` (`AUTH_PORT`, `ORACLE_DATASOURCE_URL`, `AUTH_DB_*`, `RABBITMQ_*`, `FLYWAY_ENABLED`) | **Implemented (Oracle JPA + Flyway V1 + JWKS + RabbitMQ events/RPC)** |
| `backend/users` | `com.coursehub:users` | `8082` | `CH_USERS` (`USERS_PORT`, `ORACLE_DATASOURCE_URL`, `USERS_DB_*`, `RABBITMQ_*`, `AUTH_SERVICE_URL`, `TEACHER_REGISTRATION_FEE`) | **Implemented (Oracle JPA + Flyway V1 + JWKS + RabbitMQ consumer/RPC)** |
| `backend/courses` | `com.coursehub:courses` | `8083` | `CH_COURSES` (`COURSES_PORT`, `ORACLE_DATASOURCE_URL`, `COURSES_DB_*`, `AUTH_SERVICE_URL`, `CLOUDINARY_*`) | **Implemented (Oracle JPA + Flyway V1 + JWKS + RBAC + Chapters/Lessons/Cloudinary)** |
| `backend/db-bootstrap` | DBA scripts (non-Maven) | N/A | `01-create-schemas.sql`/`.sh`, `02-migrate-legacy-data.sql`, `bootstrap-local.ps1` | **Implemented** (one-time Oracle user/schema provisioning & optional legacy migration) |

---

## 2. Service-by-Service Analysis

### 2.1 `backend/api-gateway`
**Package root**: `com.coursehub.api_gateway`

- **Files**:
  - `ApiGatewayApplication.java` — Standard `@SpringBootApplication` entrypoint.
  - `config/GatewayCorsConfiguration.java` — Registers a `CorsFilter` bean on `/**`:
    - Allowed origin: `http://localhost:5173` only.
    - Allowed methods: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`.
    - Allowed headers: `Authorization`, `Content-Type`.
    - `allowCredentials`: `false`; `maxAge`: `3600L`.
  - `controller/AggregatedOpenApiController.java` — Exposes unified `GET /api/v3/api-docs` merging `tags`, `paths`, `components.schemas`, and `components.securitySchemes` (`bearerAuth`) from `auth`, `users`, and `courses` (gracefully skipping unavailable upstreams).
  - `src/main/resources/application.properties` — Configures Spring Cloud Gateway **WebMVC** routes (`spring.cloud.gateway.server.webmvc.routes[0..2]`) and single-page unified Swagger UI at `/api/docs` (`url=/api/v3/api-docs`, `persist-authorization=true`).
- **Security**: No Spring Security dependency; does **not** validate JWTs.
- **Health**: Exposes `/actuator/health` for the Gateway itself; does not proxy backend actuator endpoints.
- **Tests**:
  - `ApiGatewayApplicationTests.java` — Spring context load test.
  - `GatewayRoutingTests.java` — Spins up 3 embedded `com.sun.net.httpserver.HttpServer` fake upstreams and verifies:
    - Forwarding for `GET`/`POST` across `/api/auth/**`, `/api/users/**`, `/api/courses/**` preserving path, query string, method, and body.
    - Full URL (`AUTH_SERVICE_URL`) precedence over port override (`AUTH_PORT`), and nested port placeholders (`USERS_PORT`, `COURSES_PORT`).
    - Unmatched paths (`/api/unknown/probe`, `/api/users-other/probe`) return `404` and `/actuator/health` returns `200` without calling upstreams.
    - CORS preflight accepts `http://localhost:5173` (`200`) and rejects `http://localhost:5174` (`403`).
    - Single-page Swagger UI (`/api/docs`), `/v3/api-docs/swagger-config` (`url=/api/v3/api-docs`, `persistAuthorization=true`), unified `/api/v3/api-docs`, and proxied `/api/<service>/v3/api-docs`.

---

### 2.2 `backend/auth`
**Package root**: `com.coursehub.auth`

#### Package Structure & Responsibilities
| Package | Classes | Responsibility |
| :--- | :--- | :--- |
| `(root)` | `AuthApplication.java` | `@SpringBootApplication` + `@OpenAPIDefinition(servers = @Server(url = "/"))` + `@SecurityScheme(name = "bearerAuth", ...)` (enables Swagger Authorize button via Gateway). |
| `config` | `SecurityConfig.java`, `JwtConfig.java`, `AuthRabbitConfig.java` | Stateless Spring Security filter chain, BCrypt encoder, UTC `Clock`, ephemeral RSA-2048 `KeyPair`, shared `RSAKey` + `JWKSet` beans, Nimbus `JwtEncoder` & `JwtDecoder`, and RabbitMQ exchanges/RPC queues (`coursehub.events`, `coursehub.rpc`, `auth.rpc.user-get.queue`, `auth.rpc.user-promote-teacher.queue`). |
| `messaging` | `AuthEventPublisher`, `RabbitAuthEventPublisher`, `AuthRpcListener`, `UserRegisteredEvent`, `AuthUserRpcRequest`, `AuthUserSnapshotReply`, `PromoteTeacherReply` | Publishes persistent UTF-8 JSON `auth.user.registered` events to `coursehub.events` (best-effort) and handles RabbitMQ RPC commands (`auth.user.get`, `auth.user.promote-teacher`). |
| `controller` | `AuthController.java`, `JwksController.java` | `@RestController` mapped to `/api/auth`; handles 6 auth endpoints + public `GET /api/auth/.well-known/jwks.json`. |
| `dto` | `CheckEmailRequest`, `CheckEmailResponse`, `RegisterRequest`, `LoginRequest`, `RefreshTokenRequest`, `AuthResponse`, `AccountResponse`, `ApiError` | Immutable Java `record` HTTP contracts; input normalization and Jakarta Bean Validation constraints live on request records. |
| `service` | `AuthService.java`, `JwtService.java`, `RefreshTokenService.java` | Business logic (account lookup/creation, event publication, RPC snapshot & role promotion, active status & password checks, session issuance), RS256 JWT generation, Oracle-backed opaque refresh token issuance/atomic rotation/idempotent revocation. |
| `repository` | `AccountRepository.java`, `RefreshTokenRepository.java` | Spring Data `JpaRepository` interfaces for `UserAccount` (`findByEmail`, `findByIdForUpdate`) and `AuthRefreshToken` (`findByTokenHash`, `findByUserId`, atomic `@Modifying` `consumeByTokenHash`, `revokeByTokenHash`, `deleteExpiredByUserId`). |
| `model` | `UserAccount.java`, `AuthRefreshToken.java` | JPA `@Entity` classes mapped 1-to-1 to `CH_AUTH.AUTH_ACCOUNT` (omitting profile-only `PHONE`/`AVATAR_URL`) and `CH_AUTH.AUTH_REFRESH_TOKEN`. |
| `exception` | `AuthExceptionHandler.java`, `DuplicateEmailException`, `InvalidCredentialsException`, `InvalidRefreshTokenException` | `@RestControllerAdvice` mapping domain, validation, and malformed JSON exceptions into uniform `ApiError` responses. |

#### Traced Request Flows

1. **Email Check (`POST /api/auth/check-email`)**
   - `SecurityFilterChain` permits unauthenticated `POST /api/auth/check-email`.
   - Jackson deserializes `CheckEmailRequest` → compact constructor trims and lowercases `email` (`Locale.ROOT`) → `@Valid` validates `@NotBlank @Email @Size(max = 254)`.
   - `AuthController.checkEmail()` → `AuthService.checkEmail()` → `AccountRepository.findByEmail(email)` (Oracle `USER_ACCOUNT`).
   - Returns `200 OK` with `CheckEmailResponse(email, LOGIN | REGISTER)`. Never creates an account.

2. **Registration (`POST /api/auth/register`)**
   - `SecurityFilterChain` permits unauthenticated request.
   - `RegisterRequest` compact constructor trims/lowercases `email`, trims `firstName` and `lastName` (does **not** trim `password`) → `@Valid` validates lengths, password regex (≥1 Unicode uppercase `\p{Lu}` and ≥1 punctuation/symbol `[\p{P}\p{S}]`), and `@AssertTrue isPasswordWithinByteLimit()` (≤72 UTF-8 bytes for BCrypt).
   - `AuthController.register()` (`@ResponseStatus(CREATED)`) → `AuthService.register()`:
     - Checks `accountRepository.findByEmail(email)` first, then creates `UserAccount` with `Role.STUDENT`, `Status.ACTIVE`, BCrypt password hash, and UTC `createdAt`, persisting via `accountRepository.saveAndFlush(account)` so Oracle generates `USER_ID` (`GenerationType.IDENTITY`).
     - Concurrent duplicate registrations hit Oracle `UX_USER_ACCOUNT_EMAIL` (`DataIntegrityViolationException`), which is translated to `DuplicateEmailException` → `409 EMAIL_ALREADY_EXISTS`.
     - Calls `authenticate(saved)`: issues opaque refresh token via `RefreshTokenService.issue(saved.getId())` (persisted in `AUTH_REFRESH_TOKEN` as SHA-256 hash) and signed RS256 JWT via `JwtService.authenticate(...)`.
   - Returns `201 Created` with `AuthResponse`.

3. **Login (`POST /api/auth/login`)**
   - `LoginRequest` normalizes `email` and validates non-blank password ≤72 UTF-8 bytes.
   - `AuthService.login()` looks up `UserAccount` by email in Oracle and verifies `account.isActive()` and `passwordEncoder.matches(raw, hash)`. Unknown email, inactive account, and wrong password all throw `InvalidCredentialsException` → identical `401 INVALID_CREDENTIALS` response.
   - Calls `authenticate(account)` → returns `200 OK` with `AuthResponse`.

4. **Token Refresh (`POST /api/auth/refresh`)**
   - `RefreshTokenRequest` validates `@NotBlank @Size(max = 256)`.
   - `AuthService.refresh()` (`@Transactional`) calls `RefreshTokenService.consume(rawToken)`:
     - Computes SHA-256 Base64URL hash and executes atomic JPQL `UPDATE AuthRefreshToken t SET t.revokedAt = :now WHERE t.tokenHash = :tokenHash AND t.revokedAt IS NULL AND t.expiresAt > :now` (`RefreshTokenRepository.consumeByTokenHash`).
     - Rejects if `0` rows updated (missing, expired, or already revoked/rotated) → `401 INVALID_REFRESH_TOKEN`.
     - Reads `userId` from the consumed row and verifies the `UserAccount` still exists and `isActive()`.
   - Issues brand new hashed refresh token + access JWT inside the same transaction → returns `200 OK` with `AuthResponse`.

5. **Logout (`POST /api/auth/logout`)**
   - Validates `RefreshTokenRequest` → `AuthService.logout()` → `RefreshTokenService.revoke(rawToken)` (`RefreshTokenRepository.revokeByTokenHash`, setting `REVOKED_AT = :now` where `REVOKED_AT IS NULL`).
   - Always returns `204 No Content` (idempotent even if token does not exist or is already revoked). Note: Already-issued access JWTs remain valid until their 15-minute expiry (stateless).

6. **Current Account (`GET /api/auth/me`)**
   - `SecurityFilterChain` requires `Authorization: Bearer <token>`.
   - `NimbusJwtDecoder` verifies RS256 signature with the in-memory RSA public key, validates `exp`/`nbf` with `Duration.ZERO` clock skew using injected `Clock`, and validates `iss == "coursehub-auth"`. Failure returns `401 UNAUTHORIZED` with `WWW-Authenticate: Bearer` header.
   - `AuthController.me(@AuthenticationPrincipal Jwt jwt)` passes `jwt.getSubject()` to `AuthService.currentAccount()`.
   - Parses `Long.parseLong(subject)` and queries `accountRepository.findById(id).filter(UserAccount::isActive)`. Missing/non-numeric subject, missing account, or banned account throws `InvalidCredentialsException` (`401 INVALID_CREDENTIALS`).
   - Returns `200 OK` with `AccountResponse` (stringified `USER_ID`, email, firstName, lastName; no `passwordHash`).

#### Authentication & Authorization Details (`backend/auth`)
- **Authentication**: Stateless Bearer JWT (`SessionCreationPolicy.STATELESS`); CSRF, HTTP Basic, form login, and Spring Security logout are explicitly disabled (`SecurityConfig.java`).
- **Signing Keys**: Generated at startup via `KeyPairGenerator.getInstance("RSA")` (2048-bit) in `JwtConfig.java`. Accounts and refresh tokens survive `auth` restarts in Oracle, while restarting `auth` invalidates active 15-minute access JWTs until clients refresh.
- **JWT Claims** (`JwtService.java`): `iss` (`coursehub-auth`), `sub` (stringified numeric `USER_ACCOUNT.USER_ID`), `role` (`STUDENT`, `TEACHER`, or `ADMIN`), `iat`, `exp` (`iat + 15 minutes`), `jti` (random UUID), and `kid` header matching the JWK published at `GET /api/auth/.well-known/jwks.json`. `AccountResponse` also returns `role`.
- **Authorization**: Public endpoints: `POST /api/auth/{register,check-email,login,refresh,logout}`, `GET /api/auth/v3/api-docs`, and `GET /api/auth/.well-known/jwks.json`. Everything else (including `/api/auth/me` and `/actuator/health`) requires a valid Bearer JWT.
- **Database Configuration**: `backend/auth/src/main/resources/application.properties` configures Oracle JDBC (`ojdbc11`), `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`, `spring.jpa.properties.hibernate.jdbc.time_zone=UTC`, and `spring.jpa.properties.hibernate.type.preferred_instant_jdbc_type=TIMESTAMP` (required so Hibernate 7 maps Java `Instant` cleanly onto Oracle `TIMESTAMP` columns without `ORA-18716`).

---

### 2.3 `backend/users` (Implemented — Oracle `CH_USERS` + Flyway V1 + JWKS + RabbitMQ)
- **Package root**: `com.coursehub.users`
- **Package Structure & Responsibilities**:
  - `(root)` `UsersApplication.java`: `@SpringBootApplication`, `@OpenAPIDefinition(servers = @Server(url = "/"))`, `@SecurityScheme(name = "bearerAuth", ...)`.
  - `config`: `JwtConfig.java` (JWKS `JwtDecoder` + `role` → `ROLE_*`), `SecurityConfig.java`, `UsersRabbitConfig.java` (`coursehub.events`, `coursehub.dlx`, `users.auth-user-registered.queue` + DLQ `users.auth-user-registered.dlq`, `coursehub.rpc`).
  - `messaging`: `UserRegisteredEventListener` (consumes `auth.user.registered`), `UserProfileSyncService` (idempotent upsert into `CH_USERS.USER_PROFILE`), `AuthRpcClient` / `RabbitAuthRpcClient` (sends UTF-8 JSON RabbitMQ RPC to `auth.user.get` & `auth.user.promote-teacher`).
  - `controller`: `UsersController.java` (`/api/users`, `@SecurityRequirement(name = "bearerAuth")`): `GET /me`, `GET /me/teacher-registration/config`, `GET /me/teacher-registration`, `POST /me/teacher-registration`.
  - `service`: `TeacherRegistrationService.java` — ensures `USER_PROFILE` exists (lazy RPC backfill via `auth.user.get` if missing), acquires pessimistic row lock (`findByIdForUpdate`) inside `@Transactional`, rejects banned (`403`), already-teacher (`409`), or fee > 0 (`501`), calls `authRpcClient.promoteToTeacher(userId)` over RabbitMQ RPC (rolling back with `503 AUTH_SERVICE_UNAVAILABLE` if broker/auth is unavailable), inserts `TEACHER_REGISTRATION` (`FREE_WAIVED` / `COMPLETED`), and updates `USER_PROFILE.ROLE = 'TEACHER'`.
  - `model` / `repository`: `UserProfile` (`CH_USERS.USER_PROFILE`, assigned PK `USER_ID`), `TeacherRegistration` (`CH_USERS.TEACHER_REGISTRATION`), `UserProfileRepository` (`findByIdForUpdate`), `TeacherRegistrationRepository`.
  - `dto` / `exception`: `TeacherRegistrationRequest`, `TeacherRegistrationResponse`, `TeacherRegistrationConfigResponse`, `UserProfileResponse`, `ApiError`, `UsersExceptionHandler` (includes `503 AUTH_SERVICE_UNAVAILABLE`).
- **Tests**: `UsersApplicationTests.java` + `TeacherRegistrationTests.java` (8 tests verifying `401`, seeded admin profile `100000`, RabbitMQ RPC teacher upgrade + duplicate `409`, idempotent event consumer + lazy RPC backfill, `503` rollback on RPC outage, validation `400`, banned `403`).

---

### 2.4 `backend/courses` (Implemented — Oracle JPA + JWKS Resource Server + RBAC + Chapters/Lessons/Cloudinary)
- **Package root**: `com.coursehub.courses`
- **Package Structure & Responsibilities**:
  - `(root)` `CoursesApplication.java`: `@SpringBootApplication`, `@EnableConfigurationProperties(CloudinaryProperties.class)`, `@OpenAPIDefinition(servers = @Server(url = "/"))`, `@SecurityScheme(name = "bearerAuth", ...)`.
  - `config`: `JwtConfig.java` (JWKS `JwtDecoder` + `role` → `ROLE_*` converter), `SecurityConfig.java` (`permitAll` on `GET /api/courses/v3/api-docs`, `GET /actuator/health`, `GET /api/courses/categories`; `.hasAnyRole("TEACHER", "ADMIN")` on `/api/courses/teacher/**`), `CloudinaryProperties.java` (`coursehub.cloudinary.*`).
  - `controller`:
    - `CategoryController.java` (`GET /api/courses/categories`)
    - `TeacherCourseController.java` (`/api/courses/teacher`, `@SecurityRequirement(name = "bearerAuth")`): `POST`, `GET` (list with `q`, `status`, `sort`, `page`, `size` + `summary`), `GET /{courseId}`, `PUT /{courseId}`, `DELETE /{courseId}`, `POST /{courseId}/submit`, `POST /{courseId}/hide`, `POST /{courseId}/unhide`.
    - `TeacherChapterController.java` (`/api/courses/teacher/{courseId}/chapters`): `GET`, `POST`, `PUT /{chapterId}`, `DELETE /{chapterId}`, `PUT /reorder`.
    - `TeacherLessonController.java` (`/api/courses/teacher/{courseId}`): `GET /lessons/{lessonId}`, `POST /chapters/{chapterId}/lessons`, `PUT /lessons/{lessonId}`, `POST /lessons/{lessonId}/duplicate`, `DELETE /lessons/{lessonId}`, `PUT /lessons/{lessonId}/reorder`.
    - `TeacherMediaController.java` (`/api/courses/teacher/{courseId}/media`): `POST /upload-signature` (Cloudinary Signed Direct Upload).
  - `service`:
    - `CategoryService.java`, `TeacherCourseService.java` — enforces strict ownership (`findByIdAndTeacherId` → `404 COURSE_NOT_FOUND` on foreign courses), validates & deduplicates `categoryIds`, uses `JpaSpecificationExecutor` + batch `IN (...)` mapping (no N+1) + `GROUP BY` projections for summary & `lessonCount`, flushes `deleteByCourseId` before re-inserting `COURSE_CATEGORY` on `PUT`, deletes child `LESSON_RESOURCE → LESSON → CHAPTER → COURSE_CATEGORY/COURSE_REVIEW/COURSE_THUMBNAIL` in FK order on `DRAFT`-only `DELETE`, and enforces the `COURSE.STATUS` state machine (`DRAFT`/`REJECTED` → `PENDING` + `COURSE_REVIEW` insert on `/submit`, requiring `lessonCount >= 2`; `PUBLISHED` ↔ `HIDDEN` on `/hide`/`/unhide`).
    - `TeacherChapterService.java` — batch-loads `CHAPTER → LESSON → LESSON_RESOURCE` in ≤ 3 queries (zero N+1) with stats, enforces `PENDING` read-only lock, full permutation validation on `reorder`, and contiguous `displayOrder` normalization on delete.
    - `TeacherLessonService.java` — CRUD, cross-chapter move & reorder, duplicate (cloning resources & inserting immediately after source), resource validation (≤ 1 `VIDEO` per lesson, `YOUTUBE` only for `VIDEO`, valid `http(s)` URLs), and best-effort Cloudinary cleanup when an unreferenced `CLOUDINARY` asset is removed/replaced.
    - `CloudinaryMediaService.java` — generates Cloudinary SHA-1 upload signatures (`video`/`raw`/`image` folders scoped by `courseId`) using JDK `MessageDigest` + `HexFormat` without exposing `CLOUDINARY_API_SECRET`, plus best-effort `/destroy` via `RestClient`.
  - `model` / `repository`: `Category`, `Course` (`@Lob` description), `CourseThumbnail` (shared PK `COURSE_ID`), `CourseCategory`, `CourseReview`, `Chapter`, `Lesson` (`NumericBooleanConverter` for Oracle `NUMBER(1)` `IS_PREVIEW`), `LessonResource`, plus 8 Spring Data repositories.
  - `dto` / `exception`: Course, Chapter, Lesson, LessonResource, Reorder, Cloudinary signature records, `ApiError`, `CoursesExceptionHandler` (`COURSE_NOT_FOUND`, `CHAPTER_NOT_FOUND`, `LESSON_NOT_FOUND`, `INVALID_CATEGORY`, `INVALID_LESSON_RESOURCE`, `INVALID_COURSE_STATE`, `CLOUDINARY_NOT_CONFIGURED`).
- **Tests**: `CoursesApplicationTests.java` + `TeacherCourseTests.java` + `TeacherChapterLessonTests.java` + `CloudinaryMediaServiceTests.java` (11 tests total verifying public categories, `401`/`403` RBAC, CRUD/search/filter/sort/pagination/summary/IDOR isolation, `>= 2` lessons submit guard, Chapter/Lesson CRUD + duplicate + intra/cross-chapter reorder + draft cascade delete, `PENDING` write lock, resource validation, and deterministic Cloudinary SHA-1 signature & `503` unconfigured handling).

---

### 2.5 `backend/db-bootstrap` & Per-Service Flyway Migrations
- **DBA Provisioning (`backend/db-bootstrap/`)**: Replaces the legacy single-schema `backend/db-migration` module with one-time DBA scripts:
  - `01-create-schemas.sql` & `bootstrap-local.ps1`: Creates isolated least-privilege Oracle users/schemas (`CH_AUTH`, `CH_USERS`, `CH_COURSES`) on `FREEPDB1` for local Oracle setups.
  - `01-create-schemas.sh`: Mounted into `/container-entrypoint-initdb.d/` in `compose.oracle.yml` to provision the 3 users automatically on first container startup using passwords from `backend/.env`.
  - `02-migrate-legacy-data.sql`: Optional idempotent script to copy existing local dev data from legacy `COURSEHUB` schema into `CH_AUTH`, `CH_USERS`, and `CH_COURSES` and resynchronize Oracle `IDENTITY` sequences.
- **Autonomous Per-Service Flyway (`12.4.0`)**: Each DB-backed service embeds `spring-boot-starter-flyway` + `flyway-database-oracle` (auto-migrating on boot via `spring.flyway.enabled=${FLYWAY_ENABLED:true}`) plus `flyway-maven-plugin` for CLI execution via `.\dev.ps1 migrate [-Only auth,users,courses]`:
  - `backend/auth/src/main/resources/db/migration/V1__init_auth_schema.sql` (`AUTH_ACCOUNT` + seeded admin `admin@coursehub.vn`, `AUTH_REFRESH_TOKEN`).
  - `backend/users/src/main/resources/db/migration/V1__init_users_schema.sql` (`USER_PROFILE` + matching admin `100000`, `TEACHER_REGISTRATION`).
  - `backend/courses/src/main/resources/db/migration/V1__init_courses_schema.sql` (8 course/chapter/lesson tables + 18 seeded categories, zero cross-schema FKs).

---

## 3. Local Orchestration & Containerization

Detailed usage instructions live in `backend/ENVIRONMENT_GUIDE.md`. Two complementary workflows are implemented:

### 3.1 Local JVM Runner (`backend/dev.ps1` + `backend/scripts/services.json`)
- **Declarative Registry** (`backend/scripts/services.json`): Lists `auth` (`8081`, `CH_AUTH`), `users` (`8082`, `CH_USERS`), `courses` (`8083`, `CH_COURSES`) with per-service `dbUrlEnv`/`dbUserEnv`/`dbPassEnv` metadata, and `api-gateway` (`8000`, `startOrder: 2`, `requiresDb: false`).
- **Commands & Lifecycle**: `up`, `down`, `restart`, `status`, `logs <service>`, `build`, `migrate`, `migrate-info`, `migrate-validate` with `-Only`, `-Exclude`, `-Build`, `-Migrate`, `-Tail`, `-Follow`, `-Err`. Flyway commands iterate over selected DB-backed services using each service's own `pom.xml` and Oracle schema user.

### 3.2 Docker Compose (`backend/Dockerfile`, `backend/.dockerignore`, `backend/compose.yml`, `backend/compose.oracle.yml`)
- **Shared Multi-Stage `backend/Dockerfile`**: `builder` (`maven:3.9-eclipse-temurin-21`) packages any module JAR (including its Flyway migrations) and `runtime` (`eclipse-temurin:21-jre-alpine`) runs `/app/app.jar` as non-root `appuser`.
- **Default Stack (`backend/compose.yml`, project `coursehub-backend`)**: Includes `rabbitmq` (`rabbitmq:4-management-alpine`, ports `5672` & `15672`, volume `rabbitmq_data`), plus `auth`, `users`, `courses`, and `api-gateway`. Each DB service connects to host Oracle via `DOCKER_ORACLE_DATASOURCE_URL` using its own least-privilege credentials (`AUTH_DB_*`, `USERS_DB_*`, `COURSES_DB_*`) and auto-runs its own Flyway migrations on startup. `auth` and `users` wait on `rabbitmq` `service_healthy`.
- **Containerized Oracle Overlay (`backend/compose.oracle.yml`)**: Adds `oracle` (`gvenzl/oracle-free:23-slim`), mounts `backend/db-bootstrap/01-create-schemas.sh` to auto-create `CH_AUTH`, `CH_USERS`, and `CH_COURSES`, overrides `ORACLE_DATASOURCE_URL` to `jdbc:oracle:thin:@//oracle:1521/FREEPDB1`, and gates `auth`/`users`/`courses` on `oracle` `service_healthy`.

# CourseHub — Backend Architecture

> **Analysis basis**: Full inspection of all Java source files, `pom.xml` files, `application.properties`, `db-migration/`, orchestration scripts (`dev.ps1`, `scripts/services.json`), Docker definitions (`Dockerfile`, `.dockerignore`, `compose.yml`, `compose.oracle.yml`), and test suites across `backend/db-migration`, `backend/api-gateway`, `backend/auth`, `backend/users`, and `backend/courses`.

## 1. Backend Modules Overview

| Module | Artifact | Default Port | Env Overrides | Status |
| :--- | :--- | :--- | :--- | :--- |
| `backend/db-migration` | `com.coursehub:db-migration` | N/A (CLI / Maven) | `SPRING_DATASOURCE_*` (via `backend/.env`) | **Implemented** (Flyway `12.4.0` Oracle migrations: `V1__init_coursehub_schema.sql`, `V2__add_auth_refresh_token_and_update_user_account.sql`, `migrate.ps1`) |
| `backend/api-gateway` | `com.coursehub:api-gateway` | `8000` | `GATEWAY_PORT`, `AUTH_PORT`, `USERS_PORT`, `COURSES_PORT`, `AUTH_SERVICE_URL`, `USERS_SERVICE_URL`, `COURSES_SERVICE_URL` | **Implemented** (routing, CORS, Swagger UI) |
| `backend/auth` | `com.coursehub:auth` | `8081` | `AUTH_PORT`, `SPRING_DATASOURCE_*` (via `../.env`) | **Implemented (Oracle JPA)** |
| `backend/users` | `com.coursehub:users` | `8082` | `USERS_PORT`, `SPRING_DATASOURCE_*` (via `../.env`) | **Scaffold only** |
| `backend/courses` | `com.coursehub:courses` | `8083` | `COURSES_PORT`, `SPRING_DATASOURCE_*` (via `../.env`) | **Scaffold only** |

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
  - `src/main/resources/application.properties` — Configures Spring Cloud Gateway **WebMVC** routes (`spring.cloud.gateway.server.webmvc.routes[0..2]`) and aggregated SpringDoc Swagger UI at `/api/docs` with primary spec `Auth`.
- **Security**: No Spring Security dependency; does **not** validate JWTs.
- **Health**: Exposes `/actuator/health` for the Gateway itself; does not proxy backend actuator endpoints.
- **Tests**:
  - `ApiGatewayApplicationTests.java` — Spring context load test.
  - `GatewayRoutingTests.java` — Spins up 3 embedded `com.sun.net.httpserver.HttpServer` fake upstreams and verifies:
    - Forwarding for `GET`/`POST` across `/api/auth/**`, `/api/users/**`, `/api/courses/**` preserving path, query string, method, and body.
    - Full URL (`AUTH_SERVICE_URL`) precedence over port override (`AUTH_PORT`), and nested port placeholders (`USERS_PORT`, `COURSES_PORT`).
    - Unmatched paths (`/api/unknown/probe`, `/api/users-other/probe`) return `404` and `/actuator/health` returns `200` without calling upstreams.
    - CORS preflight accepts `http://localhost:5173` (`200`) and rejects `http://localhost:5174` (`403`).
    - Shared Swagger UI (`/api/docs`), `/v3/api-docs/swagger-config`, and proxied `/api/<service>/v3/api-docs`.

---

### 2.2 `backend/auth`
**Package root**: `com.coursehub.auth`

#### Package Structure & Responsibilities
| Package | Classes | Responsibility |
| :--- | :--- | :--- |
| `(root)` | `AuthApplication.java` | `@SpringBootApplication` + `@OpenAPIDefinition(servers = @Server(url = "/"))` (ensures Swagger requests route through Gateway relative root). |
| `config` | `SecurityConfig.java`, `JwtConfig.java` | Stateless Spring Security filter chain, BCrypt encoder, UTC `Clock`, ephemeral RSA-2048 `KeyPair`, Nimbus `JwtEncoder` & `JwtDecoder`. |
| `controller` | `AuthController.java` | `@RestController` mapped to `/api/auth`; handles 6 endpoints with `@Valid` request binding. |
| `dto` | `CheckEmailRequest`, `CheckEmailResponse`, `RegisterRequest`, `LoginRequest`, `RefreshTokenRequest`, `AuthResponse`, `AccountResponse`, `ApiError` | Immutable Java `record` HTTP contracts; input normalization and Jakarta Bean Validation constraints live on request records. |
| `service` | `AuthService.java`, `JwtService.java`, `RefreshTokenService.java` | Business logic (account lookup/creation, active status & password checks, session issuance), RS256 JWT generation, Oracle-backed opaque refresh token issuance/atomic rotation/idempotent revocation. |
| `repository` | `AccountRepository.java`, `RefreshTokenRepository.java` | Spring Data `JpaRepository` interfaces for `UserAccount` (`findByEmail`) and `AuthRefreshToken` (`findByTokenHash`, `findByUserId`, atomic `@Modifying` `consumeByTokenHash`, `revokeByTokenHash`, `deleteExpiredByUserId`). |
| `model` | `UserAccount.java`, `AuthRefreshToken.java` | JPA `@Entity` classes mapped 1-to-1 to Oracle `USER_ACCOUNT` (with nested `Role` and `Status` enums) and `AUTH_REFRESH_TOKEN`. |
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
- **JWT Claims** (`JwtService.java`): `iss` (`coursehub-auth`), `sub` (stringified numeric `USER_ACCOUNT.USER_ID`), `iat`, `exp` (`iat + 15 minutes`), `jti` (random UUID). **No roles/authorities/permissions claims are currently issued** (even though `USER_ACCOUNT.ROLE` is persisted in Oracle).
- **Authorization**: Binary authenticated vs. `permitAll()` only. Public endpoints: `POST /api/auth/{register,check-email,login,refresh,logout}` and `GET /api/auth/v3/api-docs`. Everything else (including `/api/auth/me` and `/actuator/health`) requires a valid Bearer JWT. There is **no RBAC (`ROLE_STUDENT`, `ROLE_TEACHER`, `ROLE_ADMIN`) enforcement in Spring Security yet**.
- **Database Configuration**: `backend/auth/src/main/resources/application.properties` configures Oracle JDBC (`ojdbc11`), `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`, `spring.jpa.properties.hibernate.jdbc.time_zone=UTC`, and `spring.jpa.properties.hibernate.type.preferred_instant_jdbc_type=TIMESTAMP` (required so Hibernate 7 maps Java `Instant` cleanly onto Oracle `TIMESTAMP` columns without `ORA-18716`).

---

### 2.3 `backend/users` (Scaffold Only)
- **Package root**: `com.coursehub.users`
- **Implemented files**:
  - `UsersApplication.java`: `@OpenAPIDefinition(servers = @Server(url = "/"))` + `@SpringBootApplication`.
  - `application.properties`: `server.port=${USERS_PORT:8082}`, `springdoc.api-docs.path=/api/users/v3/api-docs`, Oracle datasource imported from `../.env`, `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`.
  - `UsersApplicationTests.java`: Empty `contextLoads()` test.
- **Missing**: Controllers, services, DTOs, entities, repositories, security/JWT validation.

---

### 2.4 `backend/courses` (Scaffold Only)
- **Package root**: `com.coursehub.courses`
- **Implemented files**:
  - `CoursesApplication.java`: `@OpenAPIDefinition(servers = @Server(url = "/"))` + `@SpringBootApplication`.
  - `application.properties`: `server.port=${COURSES_PORT:8083}`, `springdoc.api-docs.path=/api/courses/v3/api-docs`, Oracle datasource imported from `../.env`, `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`.
  - `CoursesApplicationTests.java`: Empty `contextLoads()` test.
- **Missing**: Controllers, services, DTOs, entities, repositories, security/JWT validation.

---

### 2.5 `backend/db-migration` (Centralized Flyway Module)
- **Type**: Non-HTTP Maven module (`packaging: jar`, no Spring Boot main class) shared across all services using the `COURSEHUB` Oracle schema.
- **Implemented files**:
  - `pom.xml`: Configures `org.flywaydb:flyway-maven-plugin` (`12.4.0`) with `flyway-database-oracle` and `ojdbc11:23.26.4.0.0`, `validateMigrationNaming=true`, `baselineOnMigrate=false`, `cleanDisabled=true`.
  - `src/main/resources/db/migration/V1__init_coursehub_schema.sql`: Initial Oracle migration creating 24 tables, PK/FK/UNIQUE/CHECK constraints, 25 FK indexes, and column comments.
  - `src/main/resources/db/migration/V2__add_auth_refresh_token_and_update_user_account.sql`: V2 migration adding `PHONE`, `AVATAR_URL`, and `ROLE` (`STUDENT`, `TEACHER`, `ADMIN`) to `USER_ACCOUNT` (migrating and dropping legacy `IS_ADMIN`/`IS_TEACHER`), and creating `AUTH_REFRESH_TOKEN` with `UNIQUE(TOKEN_HASH)`, `FK -> USER_ACCOUNT(USER_ID) ON DELETE CASCADE`, and indexes on `USER_ID` and `EXPIRES_AT`.
  - `migrate.ps1`: PowerShell helper supporting `migrate`, `info`, `validate`, `repair`, `baseline`; loads `backend/.env` (see `backend/.env.example`) and resolves Maven automatically from `PATH` or `~/.m2/wrapper/dists`.

---

## 3. Local Orchestration & Containerization

Detailed usage instructions live in `backend/ENVIRONMENT_GUIDE.md`. Two complementary workflows are implemented:

### 3.1 Local JVM Runner (`backend/dev.ps1` + `backend/scripts/services.json`)
- **Declarative Registry** (`backend/scripts/services.json`): Lists `auth` (`8081`, `startOrder: 1`, `requiresDb: true`), `users` (`8082`, `startOrder: 1`, `requiresDb: true`), `courses` (`8083`, `startOrder: 1`, `requiresDb: true`), and `api-gateway` (`8000`, `startOrder: 2`, `requiresDb: false`). Adding future microservices (`8084`–`8094`) only requires adding an entry here.
- **Healthcheck Endpoints**:
  - `auth` uses `GET /api/auth/v3/api-docs` (public OpenAPI endpoint) because `/actuator/health` requires Bearer JWT authentication (`SecurityConfig.java`, verified by `RegistrationTests#keepsOtherEndpointsProtected`).
  - `users`, `courses`, and `api-gateway` use `GET /actuator/health`.
- **Commands & Lifecycle**: `up`, `down`, `restart`, `status`, `logs <service>`, `build`, `migrate`, `migrate-info`, `migrate-validate` with `-Only`, `-Exclude`, `-Build`, `-Migrate`, `-Tail`, `-Follow`, `-Err`. Loads `backend/.env` (preserving terminal overrides), launches packaged `java -jar` processes in parallel per `startOrder` batch, tracks Java PIDs and stdout/stderr logs under gitignored `backend/.run/`.

### 3.2 Docker Compose (`backend/Dockerfile`, `backend/.dockerignore`, `backend/compose.yml`, `backend/compose.oracle.yml`)
- **Shared Multi-Stage `backend/Dockerfile`**:
  - `builder` (`maven:3.9-eclipse-temurin-21`) parameterized with `ARG MODULE_NAME` packages any Spring Boot module JAR with dependency layer caching.
  - `runtime` (`eclipse-temurin:21-jre-alpine`) runs `/app/app.jar` under a non-root `appuser` and provides `wget` for container `HEALTHCHECK` probes.
  - `db-migrate` (`maven:3.9-eclipse-temurin-21`) pre-resolves Flyway `12.4.0` + `ojdbc11` plugins at build time and executes one-shot `flyway:migrate` at startup.
- **Build Context Security** (`backend/.dockerignore`): Excludes `.env`, `.env.*`, `**/target/`, `.run/`, local scripts, and IDE folders from Docker build contexts.
- **Default Stack (`backend/compose.yml`, project `coursehub-backend`)**: Connects to the host's local Oracle Database via `DOCKER_DATASOURCE_URL` (default `jdbc:oracle:thin:@//host.docker.internal:1521/FREEPDB1`, `extra_hosts: host.docker.internal:host-gateway`) using required credentials from `backend/.env`. Enforces startup ordering: `db-migrate` (`service_completed_successfully`) → `auth`, `users`, `courses` (`service_healthy`) → `api-gateway` (routes via Docker DNS `http://auth:8081`, `http://users:8082`, `http://courses:8083`).
- **Containerized Oracle Overlay (`backend/compose.oracle.yml`)**: Adds `oracle` (`gvenzl/oracle-free:23-slim`, `ORACLE_RANDOM_PASSWORD=true`, `APP_USER`/`APP_USER_PASSWORD` from `backend/.env`, host port `${ORACLE_DOCKER_PORT:-1522}:1521`, named volume `oracle_data`, `healthcheck.sh`), overrides `SPRING_DATASOURCE_URL` to `jdbc:oracle:thin:@//oracle:1521/FREEPDB1` for `db-migrate` and all DB services, and gates `db-migrate` on `oracle` `service_healthy`.

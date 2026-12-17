# CourseHub — Coding, Validation, Testing & Git Conventions

> **Analysis basis**: Direct inspection of all backend Java files, frontend TS/Vue/ESLint/TSConfig files, `backend/AGENTS.md`, `git_convention.pdf`, and recent `git log`.

## 1. Naming Conventions

### Backend (Java 21 / Spring Boot 4.1.2)
- **Base package**: `com.coursehub.<service>` (note underscore in `com.coursehub.api_gateway` because Maven artifact is `api-gateway`).
- **Sub-packages** (observed in `backend/auth` and `backend/api-gateway`):
  - `config` (`*Config.java` or `*Configuration.java`)
  - `controller` (`*Controller.java`)
  - `dto` (`*Request.java`, `*Response.java`, `ApiError.java`)
  - `service` (`*Service.java`)
  - `repository` (`*Repository.java` extending Spring Data `JpaRepository`)
  - `model` (JPA `@Entity` classes mapped 1-to-1 to Oracle tables: `UserAccount.java`, `AuthRefreshToken.java`)
  - `exception` (`*Exception.java`, `*ExceptionHandler.java`)
- **Java language style**:
  - Immutable `record` classes for all HTTP DTOs and internal value records (`IssuedToken`); mutable JPA `@Entity` classes with protected no-arg constructors under `model/` (never returned directly from controllers).
  - **Constructor injection** exclusively (no field `@Autowired` in production code; `@Autowired` is used only in `@SpringBootTest` test classes).
  - `var` used frequently for local variables in services, configs, and tests.
  - Indentation note: Spring Initializr-generated files (`*Application.java`, `pom.xml`, `*ApplicationTests.java`) use tabs; newly authored classes (`AuthController`, `AuthService`, `GatewayCorsConfiguration`, etc.) use 4 spaces.

### Frontend (Vue 3 / TypeScript 5.9)
- **File naming**:
  - Vue components & views: `PascalCase.vue` (`AuthView.vue`, `CourseStatusBadge.vue`, `TeacherCoursesView.vue`).
  - Stores, services, mappers, models, API clients: `camelCase.ts` (`authApi.ts`, `httpClient.ts`, `authMapper.ts`, `authService.ts`, `sessionService.ts`, `teacherCourses.ts`).
  - DTO files: `<domain>.dto.ts` (`auth.dto.ts`).
  - Routers, mock data, CSS files: `kebab-case` (`auth-router.ts`, `student-router.ts`, `teacher-router.ts`, `public-router.ts`, `mock-teacher-courses.ts`, `teacher-courses.css`).
- **Symbol naming**:
  - Pinia stores: `use<Domain>Store` (`useAuthStore`, `useTeacherCoursesStore`, `useCounterStore`) using **Composition API Setup Store** syntax `defineStore('id', () => { ... })`.
  - DTO types suffixed with `Dto` (`AuthResponseDto`, `ApiErrorDto`); domain models unsuffixed (`Account`, `AuthSession`, `Course`).
  - Mapper functions prefixed with `to*` (`toCheckedEmail`, `toAuthSession`).
  - Custom browser events namespaced with `coursehub:` (`coursehub:auth-session-expired`, `coursehub:auth-session-restored`); storage keys prefixed with `coursehub.` (`coursehub.auth.session`).
- **UI Language & Formatting**:
  - All user-facing UI text, error messages in `httpClient.ts`/`stores/auth.ts`, and date/currency formatting use Vietnamese (`vi-VN`, `'vi'` locale for `localeCompare` and `toLocaleLowerCase`).
  - Code identifiers, backend error codes, and backend validation messages are in English.
- **Formatting / Linting (`frontend/eslint.config.js`, `frontend/tsconfig.app.json`)**:
  - Single quotes, no semicolons, 2-space indentation in `.ts`/`.vue` files.
  - Strict TypeScript enabled: `strict: true`, `noUnusedLocals: true`, `noUnusedParameters: true`, `verbatimModuleSyntax: true` (requires `import type` for types), `erasableSyntaxOnly: true` (disallows TS-only runtime syntax like `enum` or parameter properties), `noFallthroughCasesInSwitch: true`.
  - ESLint 10 flat config extending `@eslint/js` recommended, `typescript-eslint` recommended, and `eslint-plugin-vue` `flat/essential`.

---

## 2. Error-Handling Patterns

### Backend (`backend/auth`)
- **Domain exceptions**: Dedicated unchecked `RuntimeException` subclasses (`DuplicateEmailException`, `InvalidCredentialsException`, `InvalidRefreshTokenException`) with fixed human-readable messages.
- **Centralized translation**: `@RestControllerAdvice` (`AuthExceptionHandler`) converts domain exceptions, `MethodArgumentNotValidException`, and `HttpMessageNotReadableException` into `ResponseEntity<ApiError>`.
- **Security-layer errors**: `SecurityConfig` handles `401 UNAUTHORIZED` and `403 FORBIDDEN` directly in `AuthenticationEntryPoint` and `AccessDeniedHandler`, writing the same `ApiError` JSON shape via Jackson 3 `JsonMapper`.
- **Anti-enumeration practice**: `login` returns identical `401 INVALID_CREDENTIALS` for both unknown email and wrong password (whereas `check-email` intentionally exposes existence per the email-first UX spec).
- **Gap**: No catch-all fallback handler (`Exception.class`) exists in `AuthExceptionHandler`; `users` and `courses` have no exception handlers yet.

### Frontend (`frontend/src/`)
- **Typed API error**: `ApiClientError` (`src/api/httpClient.ts`) wraps HTTP `status`, backend `code`, `message`, and `fieldErrors`, and uses `status = 0, code = 'NETWORK_ERROR'` on `fetch` rejection.
- **Store-level error state**: `useAuthStore` exposes reactive `error`, `errorCode`, and `fieldErrors`, plus `clearError()`. Store actions return `boolean` or `T | null` rather than throwing to Vue views.
- **Resilient storage & logout**: `sessionService` wraps `localStorage`/`sessionStorage` access in `try/catch`; `auth.logout()` clears local state immediately and ignores API revocation errors.

---

## 3. Validation Conventions

- **Backend**:
  - Input normalization occurs inside Java `record` compact constructors **before** Jakarta Validation runs (`CheckEmailRequest`, `LoginRequest`, `RegisterRequest`).
  - Passwords are **never trimmed** and are validated against both character count and BCrypt's **72 UTF-8 byte** limit via `@AssertTrue isPasswordWithinByteLimit()`, with `AuthExceptionHandler` remapping the method-derived field key `passwordWithinByteLimit` → `password`.
  - Unicode-aware regexes (`\p{Lu}`, `[\p{P}\p{S}]`) support Vietnamese characters.
- **Frontend**:
  - HTML5 constraints (`required`, `type="email"`, `maxlength`) combined with explicit JS checks in `AuthView.vue` mirroring backend password rules (`TextEncoder().encode(password).length <= 72`, `/\p{Lu}/u`, `/[\p{P}\p{S}]/u`), plus displaying backend `auth.fieldErrors.<field>` inline.

---

## 4. Testing Conventions

### Backend
- **Framework**: JUnit 5 (`org.junit.jupiter.api.Test`) + Spring Boot Test (`@SpringBootTest(webEnvironment = RANDOM_PORT)`).
- **HTTP testing style**: Uses JDK `java.net.http.HttpClient` against the live random-port server (rather than `MockMvc`), reading the bound port via `environment.getRequiredProperty("local.server.port")`.
- **Concurrency testing**: Uses Java 21 virtual threads (`Executors.newVirtualThreadPerTaskExecutor()`) + `CountDownLatch` in `AuthFlowTests` (concurrent registration against Oracle `UX_USER_ACCOUNT_EMAIL` and concurrent refresh token rotation against Oracle row locking).
- **Database test hygiene**: `AuthFlowTests` and `RegistrationTests` run against the live Oracle `COURSEHUB` schema, track all generated test emails in a `ConcurrentHashMap.newKeySet()`, and delete only test-created `USER_ACCOUNT` rows in `@AfterEach` (cascading to `AUTH_REFRESH_TOKEN` via `ON DELETE CASCADE`) without touching developer accounts.
- **Gateway isolation testing**: Uses `com.sun.net.httpserver.HttpServer` fake upstreams wired via `@DynamicPropertySource` (`GatewayRoutingTests`).
- **Observed Coverage & Gaps**:
  - `api-gateway`: Routing, URL/port precedence, unmatched paths, `/actuator/health`, CORS preflight, Swagger UI & proxied specs (`GatewayRoutingTests`, `ApiGatewayApplicationTests` — 5 tests).
  - `auth`: Registration validation/normalization/BCrypt/role+status defaults (`RegistrationTests` — 10 tests), email-first flow + refresh token SHA-256 storage/rotation/reuse rejection/concurrent refresh + idempotent logout + JWT claims/tampering/expiry/issuer/nbf + OpenAPI spec + concurrent registration (`AuthFlowTests` — 15 tests), context load (`AuthApplicationTests` — 1 test). Total: 26 Oracle-backed integration tests.
  - `users` & `courses`: Only generated empty `contextLoads()` tests (`UsersApplicationTests`, `CoursesApplicationTests`).

### Frontend
- **Automated tests**: **None configured** (no Vitest, Jest, Cypress, or Playwright in `frontend/package.json`).
- **Verification commands** (`frontend/package.json`):
  - `npm run lint` (`eslint .`)
  - `npm run type-check` (`vue-tsc -b`)
  - `npm run build` (`npm run type-check && vite build`)

---

## 5. Code Organization & Workflow Practices

- **Frontend CSS strategy**: Mix of Bootstrap 5 utility/base CSS (imported globally in `main.ts`), `<style scoped>` blocks inside `.vue` SFCs (`AuthView`, `StudentOverviewView`, `TeacherLessonDetailView`, dialogs), and shared external CSS files under `src/styles/` (`teacher-courses.css`, `teacher-course-detail.css`) imported directly by views.
- **Backend learning workflow rule**: `backend/AGENTS.md` defines an explicit pair-programming workflow for Spring Boot work (inspect and explain before editing, small steps, explain changed files & request flow, run relevant tests).
- **Git Branch & Commit Conventions**:
  - **Documented policy (`git_convention.pdf`)**: Base branch `develop`; branch prefixes `feat/`, `bugfix/`, `hotfix/`, `improve/`, `docs/`, `chore/`; Conventional Commits `<type>[optional scope]: <description>` (`feat`, `fix`, `improve`, `perf`, `refactor`, `docs`, `chore`, `reformat`, `test`, `revert`, `ci`, `build`, `db`); PR title `feat/bugfix/hotfix({ID}): description`.
  - **Observed actual git history (`git log -n 10`)**: Branches follow `feat/CH-<num>-<FE|BE>-<short-desc>` (e.g., `feat/CH-80-Build-AI-skills`), while commit messages frequently use `[FE] CH-<num>: ...` or `[BE] CH-<num>: ...`.

# CourseHub — API Conventions & Implemented Endpoints

> **Analysis basis**: Direct inspection of `backend/api-gateway`, `backend/auth/src/main/java/com/coursehub/auth/controller/AuthController.java`, `SecurityConfig.java`, `AuthExceptionHandler.java`, DTO records, and `frontend/src/api/`.

## 1. Gateway Routing & Base URL Conventions

Verified from `backend/api-gateway/src/main/resources/application.properties` and `GatewayCorsConfiguration.java`:

- **Gateway base URL (local)**: `http://localhost:8000` (configured on frontend via `VITE_API_BASE_URL` in `frontend/.env.example`).
- **Path-prefix routing (full path preserved)**:
  - `/api/auth/**` → `auth` service (default `http://localhost:8081`)
  - `/api/users/**` → `users` service (default `http://localhost:8082`) — *no business endpoints implemented yet*
  - `/api/courses/**` → `courses` service (default `http://localhost:8083`) — *no business endpoints implemented yet*
- **CORS Policy (Gateway)**:
  - Allowed origin: `http://localhost:5173`
  - Allowed methods: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`
  - Allowed headers: `Authorization`, `Content-Type`
  - Credentials (`cookies`): `false`
- **OpenAPI / Swagger Endpoints**:
  - Gateway Swagger UI: `GET /api/docs`
  - Service specs (proxied via Gateway):
    - `GET /api/auth/v3/api-docs` (public)
    - `GET /api/users/v3/api-docs` (public; no business operations yet)
    - `GET /api/courses/v3/api-docs` (public; no business operations yet)
- **Health Endpoints**:
  - Gateway: `GET http://localhost:8000/actuator/health` (public; not forwarded upstream).
  - Direct service actuator endpoints (`8081`/`8082`/`8083`): Note that `auth`'s `/actuator/health` requires Bearer authentication (`RegistrationTests#keepsOtherEndpointsProtected`), whereas `users` and `courses` have no Spring Security starter yet.

---

## 2. Implemented Business Endpoints (`backend/auth`)

Base path: `/api/auth` (`backend/auth/src/main/java/com/coursehub/auth/controller/AuthController.java`).
All JSON POST endpoints expect `Content-Type: application/json`.

| Method | Path | Auth Required | Request DTO | Success Status & Response DTO | Frontend Consumed? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/check-email` | None (`permitAll`) | `CheckEmailRequest` | `200 OK` → `CheckEmailResponse` | Yes (`authApi.checkEmail`) |
| `POST` | `/api/auth/register` | None (`permitAll`) | `RegisterRequest` | `201 Created` → `AuthResponse` | Yes (`authApi.register`) |
| `POST` | `/api/auth/login` | None (`permitAll`) | `LoginRequest` | `200 OK` → `AuthResponse` | Yes (`authApi.login`) |
| `POST` | `/api/auth/refresh` | None (`permitAll`) | `RefreshTokenRequest` | `200 OK` → `AuthResponse` | Yes (`authApi.refresh`) |
| `POST` | `/api/auth/logout` | None (`permitAll`) | `RefreshTokenRequest` | `204 No Content` (empty body) | Yes (`authApi.logout`) |
| `GET` | `/api/auth/me` | `Authorization: Bearer <RS256 JWT>` | None | `200 OK` → `AccountResponse` | **No** (implemented on backend only) |

---

## 3. Request & Response DTO Contracts

### Request DTOs (`backend/auth/src/main/java/com/coursehub/auth/dto/`)

1. **`CheckEmailRequest`** (`CheckEmailRequest.java`)
   ```json
   { "email": "student@example.com" }
   ```
   - Normalization: `email.trim().toLowerCase(Locale.ROOT)`.
   - Validation: `@NotBlank`, `@Email`, `@Size(max = 254)`.

2. **`RegisterRequest`** (`RegisterRequest.java`)
   ```json
   {
     "email": "student@example.com",
     "firstName": "An",
     "lastName": "Nguyễn",
     "password": "LearnSpring123!"
   }
   ```
   - Normalization: `email` trimmed + lowercased (`Locale.ROOT`); `firstName` and `lastName` trimmed; `password` is **NOT trimmed**.
   - Validation:
     - `email`: `@NotBlank`, `@Email`, `@Size(max = 254)`
     - `firstName`, `lastName`: `@NotBlank`, `@Size(max = 100)` (Unicode/Vietnamese supported)
     - `password`: `@NotBlank`, `@Size(min = 8, max = 72)`, regex `^(?=.*\p{Lu})(?=.*[\p{P}\p{S}])[\s\S]+$` (≥1 uppercase letter and ≥1 punctuation/symbol), plus `@AssertTrue` UTF-8 byte length `<= 72` (BCrypt limit).

3. **`LoginRequest`** (`LoginRequest.java`)
   ```json
   { "email": "student@example.com", "password": "LearnSpring123!" }
   ```
   - Normalization: `email` trimmed + lowercased; `password` **NOT trimmed**.
   - Validation: `email` (`@NotBlank @Email @Size(max = 254)`), `password` (`@NotBlank @Size(max = 72)` + UTF-8 byte length `<= 72`).

4. **`RefreshTokenRequest`** (`RefreshTokenRequest.java`)
   ```json
   { "refreshToken": "<opaque-base64url-token>" }
   ```
   - Validation: `@NotBlank`, `@Size(max = 256)`.

### Response DTOs

1. **`CheckEmailResponse`** (`CheckEmailResponse.java`)
   ```json
   { "email": "student@example.com", "nextStep": "LOGIN" }
   ```
   - `nextStep`: enum `"LOGIN"` or `"REGISTER"`.

2. **`AccountResponse`** (`AccountResponse.java`)
   ```json
   {
     "id": "1",
     "email": "student@example.com",
     "firstName": "An",
     "lastName": "Nguyễn"
   }
   ```
   - `id` is the stringified numeric `USER_ACCOUNT.USER_ID` from Oracle (`String`).
   - Never includes `password` or `passwordHash`.

3. **`AuthResponse`** (`AuthResponse.java`)
   ```json
   {
     "accessToken": "<RS256-JWT>",
     "refreshToken": "<opaque-random-token>",
     "tokenType": "Bearer",
     "expiresIn": 900,
     "refreshTokenExpiresIn": 604800,
     "account": {
       "id": "1",
       "email": "student@example.com",
       "firstName": "An",
       "lastName": "Nguyễn"
     }
   }
   ```
   - Access token TTL: `900` seconds (15 minutes).
   - Refresh token TTL: `604800` seconds (7 days); single-use (rotated on every `/refresh`).

---

## 4. Standard Error Contract

Verified from `ApiError.java`, `AuthExceptionHandler.java`, `SecurityConfig.java`, and `frontend/src/dtos/auth.dto.ts` (`ApiErrorDto`):

```json
{
  "status": 400,
  "code": "VALIDATION_FAILED",
  "message": "Invalid request data",
  "fieldErrors": {
    "email": "must be a well-formed email address"
  }
}
```

### Verified Error Codes (`backend/auth`)
| HTTP Status | `code` | Source | Trigger Condition |
| :--- | :--- | :--- | :--- |
| `400` | `VALIDATION_FAILED` | `AuthExceptionHandler.handleValidation` | `@Valid` constraint failure; `fieldErrors` maps field name → first message (`passwordWithinByteLimit` is remapped to `password`) |
| `400` | `INVALID_JSON` | `AuthExceptionHandler.handleInvalidJson` | Malformed or missing JSON request body (`HttpMessageNotReadableException`) |
| `401` | `INVALID_CREDENTIALS` | `AuthExceptionHandler.handleInvalidCredentials` | Wrong email/password or banned account on `/login`, or JWT `sub` not matching an existing active numeric `USER_ID` on `/me` |
| `401` | `INVALID_REFRESH_TOKEN` | `AuthExceptionHandler.handleInvalidRefreshToken` | Unknown, expired, revoked, or already-rotated refresh token on `/refresh` |
| `401` | `UNAUTHORIZED` | `SecurityConfig.unauthorized` | Missing, malformed, expired, future `nbf`, bad signature, or wrong-issuer Bearer token (sets `WWW-Authenticate: Bearer`) |
| `403` | `FORBIDDEN` | `SecurityConfig` accessDeniedHandler | Authenticated request denied access |
| `409` | `EMAIL_ALREADY_EXISTS` | `AuthExceptionHandler.handleDuplicateEmail` | Duplicate normalized email on `/register` (including concurrent race) |

### Missing / Unimplemented APIs Referenced by Frontend Placeholders
- Password reset request & confirm endpoints (`ForgotPasswordDialog.vue` — not implemented).
- Google OAuth login endpoint (`AuthView.vue` — not implemented).
- Become-a-teacher application / role upgrade endpoints (`BecomeTeacherDialog.vue` — not implemented).
- Users and Courses CRUD/review/enrollment/lesson/quiz APIs (`backend/users`, `backend/courses` — not implemented).

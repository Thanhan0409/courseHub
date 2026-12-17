# CourseHub Auth Service (`backend/auth`)

The Auth Service (`:8081`, routed via API Gateway at `/api/auth/**`) handles CourseHub's **email-first authentication flow**, password hashing, short-lived **RS256 JWT access tokens**, and **rotating opaque refresh tokens**.

---

## 1. Authentication Flow

1. The client submits an email address to `POST /api/auth/check-email`.
2. Auth responds with `nextStep: LOGIN` if an account already exists, or `nextStep: REGISTER` if the email is new.
3. The client renders either the login password step or the registration form (`firstName`, `lastName`, `password`).
4. Both registration and login return a fresh access JWT and refresh token (registration signs the user in immediately).
5. Before or upon access token expiry, the client exchanges the refresh token at `POST /api/auth/refresh` for a new token pair; the previous refresh token is revoked immediately (single-use rotation).
6. Logout (`POST /api/auth/logout`) revokes the submitted refresh token idempotently.

`check-email` is strictly read-only and never creates an account or session. `login` and `register` validate inputs independently and can be called directly.

---

## 2. HTTP Contract (`/api/auth`)

All `POST` endpoints accept `Content-Type: application/json` and are public; `GET /api/auth/me` requires `Authorization: Bearer <accessToken>`.

| Endpoint | Request | Success Response |
| :--- | :--- | :--- |
| `POST /api/auth/check-email` | `{ email }` | `200 OK`: `{ email, nextStep: "LOGIN" \| "REGISTER" }` |
| `POST /api/auth/register` | `{ email, firstName, lastName, password }` | `201 Created`: `AuthResponse` |
| `POST /api/auth/login` | `{ email, password }` | `200 OK`: `AuthResponse` |
| `POST /api/auth/refresh` | `{ refreshToken }` | `200 OK`: rotated `AuthResponse` |
| `POST /api/auth/logout` | `{ refreshToken }` | `204 No Content` (idempotent) |
| `GET /api/auth/me` | `Authorization: Bearer <token>` | `200 OK`: `AccountResponse` |

### `AuthResponse` Shape

```json
{
  "accessToken": "<signed-rs256-jwt>",
  "refreshToken": "<opaque-random-token>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "refreshTokenExpiresIn": 604800,
  "account": {
    "id": "1a5150aa-dad8-4d19-a6e7-848f938503cb",
    "email": "student@example.com",
    "firstName": "An",
    "lastName": "Nguyễn"
  }
}
```

### Validation & Security Rules

- **Email**: required, trimmed, lowercased (`Locale.ROOT`), valid email format, max 254 characters.
- **`firstName` / `lastName`**: required, trimmed, non-blank, max 100 characters (full Unicode / Vietnamese support).
- **Password**: not trimmed; registration requires ≥ 8 characters, at least 1 Unicode uppercase letter (`\p{Lu}`), at least 1 punctuation/symbol (`[\p{P}\p{S}]`), and ≤ 72 UTF-8 bytes (BCrypt limit). Login validates non-blank and ≤ 72 UTF-8 bytes.
- **Passwords & Tokens**: Passwords are stored exclusively as **BCrypt** hashes. Access JWTs use **RS256** (15-minute TTL, `iss: coursehub-auth`, `sub`, `iat`, `exp`, `jti`). Refresh tokens are 256-bit random opaque strings (7-day TTL) stored only as **SHA-256** hashes and rotated on every refresh.
- **Stateless Security**: HTTP Basic, form login, sessions, and CSRF cookies are disabled. All non-public endpoints require a valid Bearer JWT.

### Uniform Error Format (`ApiError`)

All errors return `{ status, code, message, fieldErrors }`:

| HTTP | Error Code | Meaning |
| :---: | :--- | :--- |
| `400` | `VALIDATION_FAILED` | Missing or invalid input fields (`fieldErrors` maps field → message) |
| `400` | `INVALID_JSON` | Malformed or missing JSON request body |
| `401` | `INVALID_CREDENTIALS` | Invalid email/password, or token subject does not match an existing account |
| `401` | `INVALID_REFRESH_TOKEN` | Refresh token is invalid, expired, or already consumed |
| `401` | `UNAUTHORIZED` | Missing, malformed, expired, or untrusted Bearer JWT |
| `403` | `FORBIDDEN` | Authenticated caller lacks required access |
| `409` | `EMAIL_ALREADY_EXISTS` | Email is already registered |

---

## 3. Package Layout

- `config/` — `SecurityConfig` (stateless Bearer security filter chain, BCrypt encoder) and `JwtConfig` (RSA key pair, Nimbus `JwtEncoder`/`JwtDecoder`, injectable UTC `Clock`).
- `controller/` — `AuthController` (`/api/auth` endpoints with `@Valid` binding).
- `dto/` — Immutable Java `record` contracts with input normalization in compact constructors.
- `service/` — `AuthService`, `JwtService`, `RefreshTokenService`.
- `repository/` — `AccountRepository` abstraction and repository implementation.
- `model/` — Internal `Account` domain model.
- `exception/` — Domain exceptions and `@RestControllerAdvice` (`AuthExceptionHandler`).

---

## 4. Running & Testing

Run as part of the full backend stack using `.\dev.ps1` or `docker compose` (see [../ENVIRONMENT_GUIDE.md](../ENVIRONMENT_GUIDE.md)), or run the Auth module directly from `backend/`:

```powershell
# Run Auth Service standalone on port 8081
mvn -f auth/pom.xml spring-boot:run

# Run automated test suite (RegistrationTests, AuthFlowTests, InMemoryAccountRepositoryTests, AuthApplicationTests)
mvn -f auth/pom.xml test
```

### End-to-End Smoke Test (PowerShell)

```powershell
$baseUrl = 'http://localhost:8000/api/auth' # Uses API Gateway (or :8081 directly)
$email = "student-$([guid]::NewGuid())@example.com"

Invoke-RestMethod -Method Post -Uri "$baseUrl/check-email" -ContentType 'application/json' `
  -Body (@{ email = $email } | ConvertTo-Json)

$auth = Invoke-RestMethod -Method Post -Uri "$baseUrl/register" -ContentType 'application/json' `
  -Body (@{ email = $email; firstName = 'An'; lastName = 'Nguyen'; password = 'LearnSpring123!' } | ConvertTo-Json)

Invoke-RestMethod -Uri "$baseUrl/me" -Headers @{ Authorization = "Bearer $($auth.accessToken)" }

$auth = Invoke-RestMethod -Method Post -Uri "$baseUrl/refresh" -ContentType 'application/json' `
  -Body (@{ refreshToken = $auth.refreshToken } | ConvertTo-Json)

Invoke-WebRequest -Method Post -Uri "$baseUrl/logout" -ContentType 'application/json' `
  -Body (@{ refreshToken = $auth.refreshToken } | ConvertTo-Json)
```

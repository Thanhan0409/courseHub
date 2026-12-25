# CourseHub — API Conventions & Implemented Endpoints

> **Analysis basis**: Direct inspection of `backend/api-gateway`, `backend/auth/src/main/java/com/coursehub/auth/controller/AuthController.java`, `SecurityConfig.java`, `AuthExceptionHandler.java`, DTO records, and `frontend/src/api/`.

## 1. Gateway Routing & Base URL Conventions

Verified from `backend/api-gateway/src/main/resources/application.properties` and `GatewayCorsConfiguration.java`:

- **Gateway base URL (local)**: `http://localhost:8000` (configured on frontend via `VITE_API_BASE_URL` in `frontend/.env.example`).
- **Path-prefix routing (full path preserved)**:
  - `/api/auth/**` → `auth` service (default `http://localhost:8081`)
  - `/api/users/**` → `users` service (default `http://localhost:8082`)
  - `/api/courses/**` → `courses` service (default `http://localhost:8083`)
- **CORS Policy (Gateway)**:
  - Allowed origin: `http://localhost:5173`
  - Allowed methods: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`
  - Allowed headers: `Authorization`, `Content-Type`
  - Credentials (`cookies`): `false`
- **OpenAPI / Swagger Endpoints**:
  - Gateway Unified Swagger UI: `GET /api/docs` (single-page unified view backed by `GET /api/v3/api-docs` with `persist-authorization=true` and shared HTTP Bearer JWT `bearerAuth` across `Auth`, `Users`, `Courses - Categories`, and `Courses - Teacher`)
  - Unified OpenAPI spec (merged by `AggregatedOpenApiController`): `GET /api/v3/api-docs`
  - Individual service specs (still proxied via Gateway):
    - `GET /api/auth/v3/api-docs` (public)
    - `GET /api/users/v3/api-docs` (public)
    - `GET /api/courses/v3/api-docs` (public)
- **Health Endpoints**:
  - Gateway: `GET http://localhost:8000/actuator/health` (public; not forwarded upstream).
  - Direct service actuator endpoints (`8081`/`8082`/`8083`): `auth`'s `/actuator/health` requires Bearer authentication (`RegistrationTests#keepsOtherEndpointsProtected`); `users` and `courses` explicitly permit `GET /actuator/health` in `SecurityConfig` for orchestrator/Docker healthchecks.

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
| `GET` | `/api/auth/.well-known/jwks.json` | None (`permitAll`) | None | `200 OK` → RSA Public JWK Set JSON | Consumed by `users` & `courses` Resource Servers |

---

## 2B. Implemented Business Endpoints (`backend/users`)

Base path: `/api/users` (`backend/users/src/main/java/com/coursehub/users/controller/UsersController.java`). All business endpoints require a valid Bearer JWT verified via `auth` JWKS.

| Method | Path | Auth Required | Request DTO | Success Status & Response DTO | Frontend Consumed? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/users/me` | Bearer JWT (any role) | None | `200 OK` → `UserProfileResponse` | **No** |
| `GET` | `/api/users/me/teacher-registration/config` | Bearer JWT (any role) | None | `200 OK` → `TeacherRegistrationConfigResponse` (`feeAmount: 0`, `currency: "VND"`, `paymentRequired`, `currentRole`, `eligible`) | Yes (`userApi.getTeacherRegistrationConfig`) |
| `GET` | `/api/users/me/teacher-registration` | Bearer JWT (any role) | None | `200 OK` → `List<TeacherRegistrationResponse>` | **No** |
| `POST` | `/api/users/me/teacher-registration` | Bearer JWT (`STUDENT`, `ACTIVE`) | `TeacherRegistrationRequest` (`expertise`, `motivation`) | `201 Created` → `TeacherRegistrationResponse` (`status: "COMPLETED"`, `paymentStatus: "FREE_WAIVED"`, `newRole: "TEACHER"`); client then calls `POST /api/auth/refresh` for updated JWT role | Yes (`userApi.registerTeacher` + forced `auth.refreshSession(true)`) |

---

## 2C. Implemented Business Endpoints (`backend/courses`)

Base paths: `/api/courses/categories` (`CategoryController.java`), `/api/courses/teacher` (`TeacherCourseController.java`), `/api/courses/teacher/{courseId}/chapters` (`TeacherChapterController.java`), `/api/courses/teacher/{courseId}` (`TeacherLessonController.java`), and `/api/courses/teacher/{courseId}/media` (`TeacherMediaController.java`).

| Method | Path | Auth Required | Request DTO / Query Params | Success Status & Response DTO | Frontend Consumed? |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/courses/categories` | None (`permitAll`) | None | `200 OK` → `List<CategoryResponse>` (18 seeded categories) | Yes (`courseApi.listCategories`) |
| `POST` | `/api/courses/teacher` | Bearer JWT (`TEACHER` or `ADMIN`) | `CourseRequest` (`courseName`, `description`, `price >= 0`, `categoryIds`, optional `thumbnail`) | `201 Created` → `CourseResponse` (`status: "DRAFT"`, `lessonCount: 0`) | Yes (`courseApi.createTeacherCourse`) |
| `GET` | `/api/courses/teacher` | Bearer JWT (`TEACHER` or `ADMIN`) | Query: `q`, `status`, `sort` (`updated_desc` \| `updated_asc` \| `name_asc`), `page` (0-based), `size` (1–50) | `200 OK` → `TeacherCoursePageResponse` (`items` with `lessonCount`, pagination, `summary`) | Yes (`courseApi.listTeacherCourses`) |
| `GET` | `/api/courses/teacher/{courseId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only) | Path: `courseId` | `200 OK` → `CourseResponse` (includes `lessonCount`, `categories`, `thumbnail`, `latestReview`) | Yes (`courseApi.getTeacherCourse`) |
| `PUT` | `/api/courses/teacher/{courseId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `CourseRequest` | `200 OK` → `CourseResponse` | Yes (`courseApi.updateTeacherCourse`) |
| `DELETE` | `/api/courses/teacher/{courseId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; `DRAFT` only) | Path: `courseId` | `204 No Content` (cascades `LESSON_RESOURCE → LESSON → CHAPTER → COURSE`) | Yes (`courseApi.deleteTeacherCourse`) |
| `POST` | `/api/courses/teacher/{courseId}/submit` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; `DRAFT`/`REJECTED` only; requires `lessonCount >= 2`) | Path: `courseId` | `200 OK` → `CourseResponse` (`status: "PENDING"`, inserts `COURSE_REVIEW`) | Yes (`courseApi.submitTeacherCourse`) |
| `POST` | `/api/courses/teacher/{courseId}/hide` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; `PUBLISHED` only) | Path: `courseId` | `200 OK` → `CourseResponse` (`status: "HIDDEN"`) | Yes (`courseApi.hideTeacherCourse`) |
| `POST` | `/api/courses/teacher/{courseId}/unhide` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; `HIDDEN` only) | Path: `courseId` | `200 OK` → `CourseResponse` (`status: "PUBLISHED"`) | Yes (`courseApi.unhideTeacherCourse`) |
| `GET` | `/api/courses/teacher/{courseId}/chapters` | Bearer JWT (`TEACHER` or `ADMIN`, owner only) | Path: `courseId` | `200 OK` → `CourseChaptersResponse` (`stats` + ordered `chapters` → `lessons` → `resources`) | Yes (`chapterApi.getCourseChapters`) |
| `POST` | `/api/courses/teacher/{courseId}/chapters` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `ChapterRequest` (`chapterName`) | `201 Created` → `ChapterResponse` | Yes (`chapterApi.createChapter`) |
| `PUT` | `/api/courses/teacher/{courseId}/chapters/{chapterId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `ChapterRequest` (`chapterName`) | `200 OK` → `ChapterResponse` | Yes (`chapterApi.updateChapter`) |
| `DELETE` | `/api/courses/teacher/{courseId}/chapters/{chapterId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | Path: `courseId`, `chapterId` | `204 No Content` | Yes (`chapterApi.deleteChapter`) |
| `PUT` | `/api/courses/teacher/{courseId}/chapters/reorder` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `ReorderChaptersRequest` (`orderedChapterIds`) | `200 OK` → `CourseChaptersResponse` | Yes (`chapterApi.reorderChapters`) |
| `GET` | `/api/courses/teacher/{courseId}/lessons/{lessonId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only) | Path: `courseId`, `lessonId` | `200 OK` → `LessonResponse` | **No** (defined in `chapterApi.getLesson`; FE loads full course tree via `getCourseChapters`) |
| `POST` | `/api/courses/teacher/{courseId}/chapters/{chapterId}/lessons` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `LessonRequest` (`lessonName`, `description`, `isPreview`, `resources`) | `201 Created` → `LessonResponse` | Yes (`chapterApi.createLesson`) |
| `PUT` | `/api/courses/teacher/{courseId}/lessons/{lessonId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `LessonRequest` (optional `chapterId` to move across chapters) | `200 OK` → `LessonResponse` | Yes (`chapterApi.updateLesson`) |
| `POST` | `/api/courses/teacher/{courseId}/lessons/{lessonId}/duplicate` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | Path: `courseId`, `lessonId` | `201 Created` → `LessonResponse` | Yes (`chapterApi.duplicateLesson`) |
| `DELETE` | `/api/courses/teacher/{courseId}/lessons/{lessonId}` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | Path: `courseId`, `lessonId` | `204 No Content` | Yes (`chapterApi.deleteLesson`) |
| `PUT` | `/api/courses/teacher/{courseId}/lessons/{lessonId}/reorder` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `ReorderLessonRequest` (`targetChapterId`, `targetIndex`) | `200 OK` → `LessonResponse` | Yes (`chapterApi.reorderLesson`) |
| `POST` | `/api/courses/teacher/{courseId}/media/upload-signature` | Bearer JWT (`TEACHER` or `ADMIN`, owner only; blocked while `PENDING`) | `CloudinaryUploadSignatureRequest` (`purpose`: `LESSON_VIDEO` \| `LESSON_DOCUMENT` \| `COURSE_THUMBNAIL`) | `200 OK` → `CloudinaryUploadSignatureResponse` (`cloudName`, `apiKey`, `timestamp`, `folder`, `resourceType`, `signature`, `uploadUrl`, `maxFileSizeBytes`) | Yes (`chapterApi.createUploadSignature` + `cloudinaryUploadService.uploadFile`) |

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
     "lastName": "Nguyễn",
     "role": "STUDENT"
   }
   ```
   - `id` is the stringified numeric `USER_ACCOUNT.USER_ID` from Oracle (`String`).
   - `role` is `"STUDENT"`, `"TEACHER"`, or `"ADMIN"`.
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
       "lastName": "Nguyễn",
       "role": "STUDENT"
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

### Verified Error Codes (`backend/users` & `backend/courses`)
| HTTP Status | `code` | Source | Trigger Condition |
| :--- | :--- | :--- | :--- |
| `400` | `VALIDATION_FAILED` | `UsersExceptionHandler` / `CoursesExceptionHandler` | `@Valid` constraint failure on request DTOs |
| `400` | `INVALID_JSON` | `UsersExceptionHandler` / `CoursesExceptionHandler` | Malformed or missing JSON request body |
| `400` | `INVALID_PARAMETER` | `CoursesExceptionHandler.handleTypeMismatch` | Invalid query/path enum or numeric parameter (e.g., invalid `status` or `courseId`) |
| `400` | `INVALID_CATEGORY` | `CoursesExceptionHandler.handleInvalidCategory` | One or more `categoryIds` do not exist in `CATEGORY` |
| `400` | `INVALID_LESSON_RESOURCE` | `CoursesExceptionHandler.handleInvalidLessonResource` | Invalid chapter reorder permutation, >1 `VIDEO` resource, `YOUTUBE` on `DOCUMENT`, or invalid `http(s)` resource URL |
| `401` | `UNAUTHORIZED` | `SecurityConfig.unauthorized` | Missing, malformed, expired, bad signature, or wrong-issuer Bearer JWT |
| `403` | `FORBIDDEN` | `SecurityConfig` accessDeniedHandler | Authenticated user lacks required role (e.g. `STUDENT` calling `/api/courses/teacher/**`) |
| `403` | `ACCOUNT_BANNED` | `UsersExceptionHandler.handleUserBanned` | Banned user calling `/api/users/me/**` |
| `404` | `USER_NOT_FOUND` | `UsersExceptionHandler.handleUserNotFound` | JWT `sub` missing/non-numeric or no matching account found in `CH_USERS` / `CH_AUTH` |
| `404` | `COURSE_NOT_FOUND` | `CoursesExceptionHandler.handleNotFound` | Course does not exist or is not owned by the authenticated teacher |
| `404` | `CHAPTER_NOT_FOUND` | `CoursesExceptionHandler.handleChapterNotFound` | Chapter does not exist or does not belong to `courseId` |
| `404` | `LESSON_NOT_FOUND` | `CoursesExceptionHandler.handleLessonNotFound` | Lesson does not exist or does not belong to `courseId` |
| `409` | `ALREADY_A_TEACHER` | `UsersExceptionHandler.handleAlreadyTeacher` | Non-student (`TEACHER` or `ADMIN`) attempting teacher registration |
| `409` | `INVALID_COURSE_STATE` | `CoursesExceptionHandler.handleInvalidState` | Action disallowed in current course status (editing courses/chapters/lessons or requesting Cloudinary upload while `PENDING`, deleting non-`DRAFT`, submitting without description/category or `< 2` lessons, hiding non-`PUBLISHED`, unhiding non-`HIDDEN`) |
| `501` | `PAYMENT_SERVICE_NOT_AVAILABLE` | `UsersExceptionHandler.handlePaymentNotAvailable` | `coursehub.teacher.registration-fee > 0` configured before Payment Service integration |
| `503` | `AUTH_SERVICE_UNAVAILABLE` | `UsersExceptionHandler.handleAuthServiceUnavailable` | RabbitMQ RPC to `auth` (`auth.user.get` or `auth.user.promote-teacher`) timed out or failed |
| `503` | `CLOUDINARY_NOT_CONFIGURED` | `CoursesExceptionHandler.handleCloudinaryNotConfigured` | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, or `CLOUDINARY_API_SECRET` missing when calling `/media/upload-signature` |

### Missing / Unimplemented APIs Referenced by Frontend Placeholders
- Password reset request & confirm endpoints (`ForgotPasswordDialog.vue` — not implemented).
- Google OAuth login endpoint (`AuthView.vue` — not implemented).
- Public student course catalog (`GET /api/courses`), admin course review (`approve`/`reject`), enrollment, payment, and quiz APIs — not implemented yet.

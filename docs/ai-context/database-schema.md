# CourseHub — Database Schema & Persistence Analysis

> **Analysis basis**: Inspected all `pom.xml`, `application.properties`, `backend/db-migration/`, `docs/database/coursehub.dbml`, `backend/CourseHubDB.sql`, `backend/.env.example`, and Java source files.

## 1. Database Configuration (Verified in Code)

### Target RDBMS: Oracle Database
All three business backend modules (`auth`, `users`, `courses`) and the migration module (`db-migration`) target **Oracle Database**:

- **Dependencies**:
  - `org.springframework.boot:spring-boot-starter-data-jpa` (Spring Boot `4.1.2`, in `auth`, `users`, `courses`)
  - `com.oracle.database.jdbc:ojdbc11:23.26.4.0.0` (`runtime` scope in `auth`, `users`, `courses`; plugin dependency in `db-migration`)
  - `org.flywaydb:flyway-maven-plugin` + `org.flywaydb:flyway-database-oracle` (`12.4.0`, in `backend/db-migration/pom.xml`)
- **Spring Datasource & Hibernate Configuration** (`backend/{auth,users,courses}/src/main/resources/application.properties`):
  ```properties
  spring.config.import=optional:file:../.env[.properties]
  spring.datasource.url=${SPRING_DATASOURCE_URL}
  spring.datasource.username=${SPRING_DATASOURCE_USERNAME}
  spring.datasource.password=${SPRING_DATASOURCE_PASSWORD}
  spring.datasource.driver-class-name=oracle.jdbc.OracleDriver
  spring.jpa.hibernate.ddl-auto=none
  spring.jpa.open-in-view=false
  spring.jpa.properties.hibernate.jdbc.time_zone=UTC
  spring.jpa.properties.hibernate.type.preferred_instant_jdbc_type=TIMESTAMP
  ```
  (ensuring Hibernate 7 maps Java `Instant` to Oracle `TIMESTAMP` columns in UTC without `ORA-18716` across `auth`, `users`, and `courses`).
- **Environment Files**:
  - `backend/.env.example` documents the 3 required keys (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`) plus optional Docker, port, teacher fee, and Cloudinary variables (`DOCKER_DATASOURCE_URL`, `ORACLE_DOCKER_PORT`, `GATEWAY_PORT`, `AUTH_PORT`, `USERS_PORT`, `COURSES_PORT`, `TEACHER_REGISTRATION_FEE`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_BASE_FOLDER`).
  - `backend/.env` is local and gitignored via `.gitignore` (values intentionally redacted).
- **Schema Control**: Hibernate DDL auto-mutation is explicitly disabled (`spring.jpa.hibernate.ddl-auto=none`) so schema evolution is managed exclusively by Flyway in `backend/db-migration/`.

---

## 2. Relational Schema, JPA Entities & Runtime Storage

### Relational Oracle Schema (26 Tables — Implemented in Flyway Migrations `V1` + `V2` + `V3` + `V4`)
Defined as the authoritative migrations in `backend/db-migration/src/main/resources/db/migration/V1__init_coursehub_schema.sql`, `V2__add_auth_refresh_token_and_update_user_account.sql`, `V3__add_teacher_registration_and_seed_categories.sql`, and `V4__enrich_chapter_and_lesson_columns.sql` (ERD synced in `docs/database/coursehub.dbml`; `backend/CourseHubDB.sql` retains the V1 baseline reference copy):

| Domain Group | Tables (26 total) | Key Constraints & Relationships |
| :--- | :--- | :--- |
| **Accounts, Auth & Role Upgrades (3)** | `USER_ACCOUNT`, `AUTH_REFRESH_TOKEN`, `TEACHER_REGISTRATION` | `USER_ACCOUNT`: Identity PK `USER_ID`, unique `EMAIL`, `ROLE` (`STUDENT`, `TEACHER`, `ADMIN`, default `'STUDENT'`), `STATUS` (`ACTIVE`, `BANNED`), nullable `PHONE` & `AVATAR_URL`. `AUTH_REFRESH_TOKEN`: Identity PK `TOKEN_ID`, FK `USER_ID` → `USER_ACCOUNT(USER_ID)` `ON DELETE CASCADE`, unique `TOKEN_HASH`, `EXPIRES_AT`, `CREATED_AT`, nullable `REVOKED_AT`. `TEACHER_REGISTRATION`: Identity PK `REGISTRATION_ID`, FK `USER_ID` → `USER_ACCOUNT(USER_ID)` `ON DELETE CASCADE`, `EXPERTISE` (`200 CHAR`), `MOTIVATION` (`1000 CHAR`), `FEE_AMOUNT >= 0` (`NUMBER(14,0)`), `CURRENCY` (`'VND'`), `PAYMENT_STATUS` (`FREE_WAIVED`, `PENDING_PAYMENT`, `PAID`, `FAILED`, `CANCELED`), `STATUS` (`PENDING_PAYMENT`, `COMPLETED`, `CANCELED`, `REJECTED`), nullable unique `PAYMENT_ORDER_REF`, index `IX_TEACHER_REG_USER_ID`. |
| **Courses & Content (8)** | `CATEGORY` (18 seeded rows across K-12 & career domains in `V3`), `COURSE`, `COURSE_THUMBNAIL`, `COURSE_CATEGORY`, `CHAPTER`, `LESSON`, `LESSON_RESOURCE`, `COURSE_REVIEW` | `COURSE.TEACHER_ID` → `USER_ACCOUNT`; `COURSE_THUMBNAIL` shares PK `COURSE_ID` (1-1 with `COURSE`); `COURSE_CATEGORY` unique `(COURSE_ID, CATEGORY_ID)`; `COURSE.STATUS` (`DRAFT`, `PENDING`, `PUBLISHED`, `REJECTED`, `HIDDEN`); `COURSE_REVIEW` tracks `SUBMITTED_BY` / `REVIEWED_BY` (`PENDING`, `APPROVED`, `REJECTED`). |
| **Orders, Payments & Enrollment (4)** | `COURSE_ORDER`, `PAYMENT`, `PAYMENT_EVENT`, `ENROLLMENT` | `COURSE_ORDER.ORDER_REFERENCE` unique, `AMOUNT` `NUMBER(14, 0)`, `CURRENCY` default `'VND'`, `STATUS` (`PENDING_PAYMENT`, `PAID`, `FAILED`, `CANCELED`, `REFUNDED_PARTIAL`, `REFUNDED_FULL`); `PAYMENT` unique `IDEMPOTENCY_KEY` & `MERCHANT_TXN_REF`; `PAYMENT_EVENT` unique `EVENT_FINGERPRINT` & `SIGNATURE_VALID` (`Y`/`N`); `ENROLLMENT` unique `(STUDENT_ID, COURSE_ID)`, nullable unique `ORDER_ID` with FK `ENROLLMENT(ORDER_ID)` → `COURSE_ORDER(ORDER_ID)` (supports free enrollments with `ORDER_ID IS NULL`). |
| **Learning Progress (1)** | `LESSON_PROGRESS` | Unique `(ENROLLMENT_ID, LESSON_ID)`, `STATUS` (`IN_PROGRESS`, `COMPLETED`), `LAST_POSITION_SECONDS >= 0`. |
| **Quizzes & Attempts (10)** | `QUIZ`, `QUESTION`, `QUESTION_OPTION`, `QUESTION_TEXT_ANSWER`, `QUESTION_NUMERIC_RULE`, `QUESTION_REORDER_ITEM`, `QUIZ_ATTEMPT`, `ATTEMPT_ANSWER`, `ATTEMPT_ANSWER_OPTION`, `ATTEMPT_REORDER_ITEM` | `QUESTION.QUESTION_TYPE` (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `REORDER`, `NUMERIC`); `QUESTION_NUMERIC_RULE` shares PK `QUESTION_ID` (1-1); `QUIZ_ATTEMPT` unique `(QUIZ_ID, STUDENT_ID, ATTEMPT_NUMBER)`; composite PKs and composite FKs `(ATTEMPT_ANSWER_ID, QUESTION_ID)` & `(OPTION_ID / REORDER_ITEM_ID, QUESTION_ID)` on `ATTEMPT_ANSWER_OPTION` and `ATTEMPT_REORDER_ITEM` guarantee selected options/items belong to the answered question. |

**Oracle Compatibility & Engineering Conventions in `V1__init_coursehub_schema.sql`**:
- Compatible across **Oracle 19c, 21c XE, and 23ai**: unquoted `UPPER_CASE` identifiers, `NUMBER(1)` with `CHECK (... IN (0, 1))` instead of 23ai-only `BOOLEAN`, `CHAR` length semantics (`VARCHAR2(... CHAR)`) for Vietnamese text, `GENERATED BY DEFAULT AS IDENTITY` on all 20 single-column non-shared PKs, explicit `CHECK` constraints on status/enum/non-negative columns, and 25 explicit FK indexes (`IX_*`) to prevent full-table scans and lock contention.

### JPA Entities & Repositories in Java Source
- **Implemented in `backend/auth`**:
  1. **`UserAccount` (`backend/auth/src/main/java/com/coursehub/auth/model/UserAccount.java`)** → `@Table(name = "USER_ACCOUNT")`, Identity PK `USER_ID` (`Long`), nested enums `Role` (`STUDENT`, `TEACHER`, `ADMIN`) and `Status` (`ACTIVE`, `BANNED`) stored via `@Enumerated(EnumType.STRING)`, plus `PHONE`, `AVATAR_URL`, `CREATED_AT`, `UPDATED_AT`.
     - Repository: `AccountRepository extends JpaRepository<UserAccount, Long>` (`findByEmail`).
  2. **`AuthRefreshToken` (`backend/auth/src/main/java/com/coursehub/auth/model/AuthRefreshToken.java`)** → `@Table(name = "AUTH_REFRESH_TOKEN")`, Identity PK `TOKEN_ID` (`Long`), scalar `USER_ID` (`Long`), unique `TOKEN_HASH` (Base64URL-encoded SHA-256 digest of 32-byte random token), `EXPIRES_AT`, `CREATED_AT`, `REVOKED_AT`.
     - Repository: `RefreshTokenRepository extends JpaRepository<AuthRefreshToken, Long>` (`findByTokenHash`, `findByUserId`, atomic `@Modifying` `consumeByTokenHash`, idempotent `revokeByTokenHash`, `deleteExpiredByUserId`).
- **Implemented in `backend/users`**:
  1. **`UserAccount` (`backend/users/src/main/java/com/coursehub/users/model/UserAccount.java`)** → Bounded-context mapping of `USER_ACCOUNT` omitting `PASSWORD_HASH`, with `promoteToTeacher(Instant)` domain method. Repository: `UserAccountRepository` (`findByIdForUpdate` using `@Lock(LockModeType.PESSIMISTIC_WRITE)`).
  2. **`TeacherRegistration` (`backend/users/src/main/java/com/coursehub/users/model/TeacherRegistration.java`)** → `@Table(name = "TEACHER_REGISTRATION")` with `PaymentStatus` and `Status` enums and `completedFree(...)` factory. Repository: `TeacherRegistrationRepository` (`findByUserIdOrderByCreatedAtDesc`).
- **Implemented in `backend/courses`**:
  1. **`Category` (`CATEGORY`)** → `CategoryRepository` (`findAllByOrderByIdAsc`).
  2. **`Course` (`COURSE`)** → `@Lob` `DESCRIPTION` (`CLOB`), `PRICE` (`long`), `Status` enum (`DRAFT`, `PENDING`, `PUBLISHED`, `REJECTED`, `HIDDEN`), scalar `TEACHER_ID`. Repository: `CourseRepository extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course>` (`findByIdAndTeacherId`, `countByStatusForTeacher` projection).
  3. **`CourseThumbnail` (`COURSE_THUMBNAIL`)** → Shared PK `COURSE_ID`, `Provider` enum (`CLOUDINARY`, `EXTERNAL`). Repository: `CourseThumbnailRepository` (`findByCourseIdIn`).
  4. **`CourseCategory` (`COURSE_CATEGORY`)** → `CourseCategoryRepository` (`findByCourseId`, `findByCourseIdIn`, `deleteByCourseId`).
  5. **`CourseReview` (`COURSE_REVIEW`)** → `ReviewStatus` enum (`PENDING`, `APPROVED`, `REJECTED`), `submitted(...)` factory. Repository: `CourseReviewRepository` (`findTopByCourseIdOrderBySubmittedAtDescIdDesc`, `findByCourseIdInOrderBySubmittedAtDescIdDesc`, `deleteByCourseId`).
  6. **`Chapter` (`CHAPTER`)** → `DISPLAY_ORDER >= 0`, `CREATED_AT`, `UPDATED_AT`. Repository: `ChapterRepository` (`findByCourseIdOrderByDisplayOrderAscIdAsc`, `findByIdAndCourseId`, `countByCourseId`, `deleteByCourseId`).
  7. **`Lesson` (`LESSON`)** → `DESCRIPTION` (`VARCHAR2(2000 CHAR)`), `IS_PREVIEW` (`NUMBER(1)` via Hibernate `NumericBooleanConverter`), `DISPLAY_ORDER >= 0`, `CREATED_AT`, `UPDATED_AT`. Repository: `LessonRepository` (`findByChapterIdOrderByDisplayOrderAscIdAsc`, `findByChapterIdInOrderByDisplayOrderAscIdAsc`, `countByCourseId`, batch `GROUP BY` `countByCourseIdIn`, `deleteByChapterId`, `deleteByChapterIdIn`).
  8. **`LessonResource` (`LESSON_RESOURCE`)** → `MediaKind` (`VIDEO`, `DOCUMENT`), `Provider` (`CLOUDINARY`, `YOUTUBE`, `EXTERNAL`). Repository: `LessonResourceRepository` (`findByLessonIdOrderByIdAsc`, `findByLessonIdInOrderByIdAsc`, `existsByProviderPublicId`, `deleteByLessonId`, `deleteByLessonIdIn`).
- **Missing schema tables for planned future features**: No `QUESTION_THREAD`/`MESSAGE` (Q&A), `LIVE_SESSION`, `NOTIFICATION`, or `AUDIT_LOG` tables yet (to be added in future `V4__...` migrations when those features are implemented).

### Frontend-Only Client-Side Domain Shapes (Not Persisted to Oracle Yet)
- `frontend/src/models/chapter.ts` (`Chapter`, `Lesson`, `LessonResource`) and `frontend/src/models/quiz.ts` (`QuizItem` with optional `courseId`/`lessonId`, `QuizSlide`, `QuizSettings`, `QuizLobbyPlayer`, `QuizAnswerRecord`) are persisted locally in browser `localStorage` (`teacherChapters` & `quiz` Pinia stores) pending Backend Content & Quiz Services.

---

## 3. Migration Tooling & Workflow

- **Tool**: **Flyway `12.4.0`** (`flyway-maven-plugin` + `flyway-database-oracle`) configured centrally in `backend/db-migration/pom.xml`.
- **Migration directory**: `backend/db-migration/src/main/resources/db/migration/`
  - `V1__init_coursehub_schema.sql` — Verified applied on local Oracle `COURSEHUB` schema (24 initial tables + `flyway_schema_history`).
  - `V2__add_auth_refresh_token_and_update_user_account.sql` — Verified applied on local Oracle `COURSEHUB` schema (refines `USER_ACCOUNT` with `PHONE`, `AVATAR_URL`, `ROLE`; drops `IS_ADMIN`/`IS_TEACHER`; creates `AUTH_REFRESH_TOKEN` -> 25 business tables total).
  - `V3__add_teacher_registration_and_seed_categories.sql` — Verified applied on local Oracle `COURSEHUB` schema (creates `TEACHER_REGISTRATION` with `IX_TEACHER_REG_USER_ID`, seeds 18 K-12 and professional categories into `CATEGORY` -> 26 business tables total).
  - `V4__enrich_chapter_and_lesson_columns.sql` — Verified applied on local Oracle `COURSEHUB` schema (adds `DISPLAY_ORDER`, `CREATED_AT`, `UPDATED_AT` to `CHAPTER` and `DESCRIPTION VARCHAR2(2000 CHAR)`, `IS_PREVIEW NUMBER(1)`, `CREATED_AT`, `UPDATED_AT` to `LESSON`).
- **Safety flags**: `validateMigrationNaming=true`, `baselineOnMigrate=false`, `cleanDisabled=true`.
- **Execution helpers**:
  - Local CLI: `backend/db-migration/migrate.ps1` (`info`, `migrate`, `validate`, `repair`, `baseline`) or via `backend/dev.ps1` (`migrate`, `migrate-info`, `migrate-validate`, `up -Migrate`), reading `SPRING_DATASOURCE_*` from `backend/.env` or process environment variables.
  - Docker Compose: One-shot `db-migrate` service in `backend/compose.yml` (targeting host local Oracle via `DOCKER_DATASOURCE_URL`) and `backend/compose.oracle.yml` (targeting containerized `gvenzl/oracle-free:23-slim` after `service_healthy`), automatically running `flyway:migrate` before `auth`, `users`, and `courses` start.
- **Evolution policy**: Already-applied versioned scripts must remain immutable; future schema updates must be added as new `V2__...sql`, `V3__...sql` migrations.

---

## 4. Database Access Patterns & Startup Implications

- **Active access pattern (`backend/auth`)**: Spring Data `JpaRepository` (`AccountRepository`, `RefreshTokenRepository`) with constructor injection into `AuthService` and `RefreshTokenService`. Duplicate email races rely on Oracle `UX_USER_ACCOUNT_EMAIL` (`saveAndFlush` + `DataIntegrityViolationException`), and concurrent refresh token rotation relies on Oracle row-level locking via atomic JPQL `UPDATE ... WHERE tokenHash = :hash AND revokedAt IS NULL AND expiresAt > :now` inside `@Transactional`.
- **Active access pattern (`backend/users`)**: Spring Data `JpaRepository` (`UserAccountRepository`, `TeacherRegistrationRepository`) using `@Lock(LockModeType.PESSIMISTIC_WRITE)` (`SELECT ... FOR UPDATE`) on `USER_ACCOUNT` inside `@Transactional` to prevent duplicate teacher registration races.
- **Active access pattern (`backend/courses`)**: Spring Data `JpaRepository` + `JpaSpecificationExecutor<Course>` for dynamic filtering/sorting/pagination, `GROUP BY` interface projection for status summaries, explicit `flush()` between `deleteByCourseId` and re-insert on `COURSE_CATEGORY` (Oracle `UX_COURSE_CATEGORY_PAIR`), and batch `IN (...)` loading for categories/thumbnails/reviews.
- **Shared Schema Architecture**: `db-migration`, `auth`, `users`, and `courses` all share the same `backend/.env` datasource configuration (`COURSEHUB` Oracle schema). Centralizing Flyway in `backend/db-migration/` avoids multi-service lock contention on `flyway_schema_history`.
- **Boot Requirement**: Because `spring-boot-starter-data-jpa` is on the classpath of `auth`, `users`, and `courses`, Spring Boot auto-configures a `DataSource` at startup (and in `@SpringBootTest`), so a reachable Oracle datasource in `backend/.env` or environment variables is required to boot these services.

# CourseHub — Database Schema & Persistence Analysis

> **Analysis basis**: Inspected all `pom.xml`, `application.properties`, `backend/db-bootstrap/`, per-service Flyway migrations (`backend/{auth,users,courses}/src/main/resources/db/migration/`), per-service DBML diagrams (`docs/database/*.dbml`), `backend/.env.example`, and Java source files.

## 1. Database Configuration (1:1 Schema-per-Service on Single Oracle Server)

### Target RDBMS: Oracle Database (`FREEPDB1`)
All three active business microservices (`auth`, `users`, `courses`) share **one Oracle Database server (`FREEPDB1`)**, with **strict 1:1 Schema-per-Service isolation** (each microservice authenticates with its own least-privilege Oracle user/schema and owns its own Flyway history table):

- **Dependencies** (`backend/{auth,users,courses}/pom.xml`):
  - `org.springframework.boot:spring-boot-starter-data-jpa` (Spring Boot `4.1.2`)
  - `org.springframework.boot:spring-boot-starter-flyway` + `org.flywaydb:flyway-database-oracle` (`12.4.0`, plus `flyway-maven-plugin`)
  - `com.oracle.database.jdbc:ojdbc11:23.26.4.0.0` (`runtime` scope)
- **Per-Service Datasource & Flyway Configuration** (`backend/{auth,users,courses}/src/main/resources/application.properties`):
  - Shared server URL `ORACLE_DATASOURCE_URL` (overridable per service via `AUTH_DB_URL`, `USERS_DB_URL`, `COURSES_DB_URL`), paired with isolated credentials:
    - `auth` → `AUTH_DB_USERNAME` (`CH_AUTH`) / `AUTH_DB_PASSWORD`
    - `users` → `USERS_DB_USERNAME` (`CH_USERS`) / `USERS_DB_PASSWORD`
    - `courses` → `COURSES_DB_USERNAME` (`CH_COURSES`) / `COURSES_DB_PASSWORD`
  - Hibernate settings: `spring.jpa.hibernate.ddl-auto=none`, `spring.jpa.open-in-view=false`, `hibernate.jdbc.time_zone=UTC`, `hibernate.type.preferred_instant_jdbc_type=TIMESTAMP`.
  - Flyway settings: `spring.flyway.enabled=${FLYWAY_ENABLED:true}`, `locations=classpath:db/migration`, `validate-migration-naming=true`, `baseline-on-migrate=false`, `clean-disabled=true`.
- **Environment Files**: `backend/.env.example` documents `ORACLE_DATASOURCE_URL`, `AUTH_DB_*`, `USERS_DB_*`, `COURSES_DB_*`, `RABBITMQ_*`, `CLOUDINARY_*`, `TEACHER_REGISTRATION_FEE`, and port/Docker overrides (`backend/.env` is local and gitignored).

---

## 2. Per-Service Relational Schemas, DBML Diagrams & JPA Entities

All ERD diagrams are split 1:1 by service under `docs/database/` (see `docs/database/README.md`). **Zero cross-schema DB Foreign Keys exist**; cross-service references are stored as indexed logical IDs.

### Active Schemas (Implemented with Autonomous Flyway V1 Migrations)

| Microservice | Oracle Schema / User | DBML Diagram | Tables & Constraints | Seed Data |
| :--- | :--- | :--- | :--- | :--- |
| **`backend/auth`** (`:8081`) | **`CH_AUTH`** | `docs/database/auth.dbml` | **2 tables** (`V1__init_auth_schema.sql`): `AUTH_ACCOUNT` (`USER_ID` identity PK, unique `EMAIL`, `FIRST_NAME`, `LAST_NAME`, `PASSWORD_HASH`, `ROLE`, `STATUS`, `CREATED_AT`, `UPDATED_AT`; no profile-only `PHONE`/`AVATAR_URL`) and `AUTH_REFRESH_TOKEN` (`TOKEN_ID`, FK `USER_ID` → `AUTH_ACCOUNT` `ON DELETE CASCADE`, unique `TOKEN_HASH`, `EXPIRES_AT`, `CREATED_AT`, `REVOKED_AT`). | Default Admin (`USER_ID = 100000`, `admin@coursehub.vn`, `ROLE = 'ADMIN'`) |
| **`backend/users`** (`:8082`) | **`CH_USERS`** | `docs/database/users.dbml` | **2 tables** (`V1__init_users_schema.sql`): `USER_PROFILE` (assigned logical PK `USER_ID` from `CH_AUTH`, unique `EMAIL`, `FIRST_NAME`, `LAST_NAME`, `PHONE`, `AVATAR_URL`, `ROLE`, `STATUS`, `CREATED_AT`, `UPDATED_AT`) and `TEACHER_REGISTRATION` (`REGISTRATION_ID`, FK `USER_ID` → `USER_PROFILE` `ON DELETE CASCADE`, `EXPERTISE`, `MOTIVATION`, `FEE_AMOUNT`, `CURRENCY`, `PAYMENT_STATUS`, `STATUS`, nullable unique `PAYMENT_ORDER_REF`, `IX_TEACHER_REG_USER_ID`). | Matching Admin profile (`USER_ID = 100000`, `admin@coursehub.vn`, `ROLE = 'ADMIN'`) |
| **`backend/courses`** (`:8083`) | **`CH_COURSES`** | `docs/database/courses.dbml` | **8 tables** (`V1__init_courses_schema.sql`): `CATEGORY`, `COURSE` (`TEACHER_ID` indexed logical ref — no DB FK), `COURSE_THUMBNAIL` (shared PK `COURSE_ID`), `COURSE_CATEGORY` (unique `(COURSE_ID, CATEGORY_ID)`), `COURSE_REVIEW` (`SUBMITTED_BY`/`REVIEWED_BY` indexed logical refs — no DB FK), `CHAPTER` (`DISPLAY_ORDER >= 0`, `CREATED_AT`, `UPDATED_AT`), `LESSON` (`DESCRIPTION VARCHAR2(2000 CHAR)`, `IS_PREVIEW NUMBER(1)`, `DISPLAY_ORDER >= 0`, timestamps), `LESSON_RESOURCE`. | 18 K-12 & professional categories in `CATEGORY` |

### Planned Future Schemas (DBML Diagrams Designed, Pending Service Implementation)

| Planned Service | Planned Schema | DBML Diagram | Tables |
| :--- | :--- | :--- | :--- |
| `backend/enrollments` (`:8085`) | **`CH_ENROLLMENTS`** | `docs/database/enrollments.dbml` | `ENROLLMENT`, `LESSON_PROGRESS` (2 tables) |
| `backend/payments` (`:8086`) | **`CH_PAYMENTS`** | `docs/database/payments.dbml` | `COURSE_ORDER`, `PAYMENT`, `PAYMENT_EVENT` (3 tables) |
| `backend/quizzes` (`:8087`) | **`CH_QUIZZES`** | `docs/database/quizzes.dbml` | `QUIZ`, `QUESTION`, `QUESTION_OPTION`, `QUESTION_TEXT_ANSWER`, `QUESTION_NUMERIC_RULE`, `QUESTION_REORDER_ITEM`, `QUIZ_ATTEMPT`, `ATTEMPT_ANSWER`, `ATTEMPT_ANSWER_OPTION`, `ATTEMPT_REORDER_ITEM` (10 tables) |

### JPA Entities & Repositories in Java Source
- **`backend/auth` (`CH_AUTH`)**:
  - `UserAccount` (`@Table(name = "AUTH_ACCOUNT")`) → `AccountRepository` (`findByEmail`, `findByIdForUpdate`).
  - `AuthRefreshToken` (`@Table(name = "AUTH_REFRESH_TOKEN")`) → `RefreshTokenRepository`.
- **`backend/users` (`CH_USERS`)**:
  - `UserProfile` (`@Table(name = "USER_PROFILE")`, assigned PK `USER_ID`, `syncFromAuth`, `promoteToTeacher`) → `UserProfileRepository` (`findByIdForUpdate`).
  - `TeacherRegistration` (`@Table(name = "TEACHER_REGISTRATION")`) → `TeacherRegistrationRepository`.
- **`backend/courses` (`CH_COURSES`)**:
  - `Category`, `Course`, `CourseThumbnail`, `CourseCategory`, `CourseReview`, `Chapter`, `Lesson` (`NumericBooleanConverter`), `LessonResource` + 8 Spring Data repositories.

### Frontend-Only Client-Side Storage (Not Yet Connected to Oracle)
- `frontend/src/models/chapter.ts` (`teacherChapters` store) and `frontend/src/models/quiz.ts` (`quiz` store) remain in browser `localStorage` until frontend chapter/lesson wiring and backend Quiz Service are implemented.

---

## 3. DBA Bootstrap, Legacy Migration & Per-Service Flyway Workflow

- **One-Time DBA Bootstrap (`backend/db-bootstrap/`)**:
  - `01-create-schemas.sql` + `bootstrap-local.ps1` (Local Oracle) and `01-create-schemas.sh` (mounted to `/container-entrypoint-initdb.d/` in `compose.oracle.yml`): provisions `CH_AUTH`, `CH_USERS`, and `CH_COURSES` with minimal schema-local privileges (`CREATE SESSION`, `CREATE TABLE`, `CREATE SEQUENCE`, `CREATE VIEW`, `QUOTA UNLIMITED ON USERS`) and **no cross-schema grants**.
  - `02-migrate-legacy-data.sql`: optional idempotent DBA script to migrate existing local data from the legacy single `COURSEHUB` schema into `CH_AUTH`, `CH_USERS`, and `CH_COURSES` and resync all Oracle `IDENTITY` sequences (`START WITH LIMIT VALUE`).
- **Per-Service Flyway Migrations (`12.4.0`)**:
  - Each service automatically runs its own Flyway migrations on startup (`spring.flyway.enabled=true`) and supports CLI execution via `.\dev.ps1 migrate`, `migrate-info`, `migrate-validate` (with optional `-Only auth,users,courses`).
  - **Evolution policy**: Never modify already-applied versioned SQL scripts; add `V2__...sql`, `V3__...sql` inside the owning microservice's `src/main/resources/db/migration/` directory.

---

## 4. Cross-Schema Data Consistency & Boot Requirements

- **Cross-Service Sync (`auth` ↔ `users`)**: Handled via **RabbitMQ** (`coursehub.events` topic + DLQ for `auth.user.registered`, and `coursehub.rpc` direct exchange for `auth.user.get` lazy backfill & `auth.user.promote-teacher` synchronous role promotion).
- **Courses Independence**: `backend/courses` operates 100% autonomously against `CH_COURSES` without any database dependency on `CH_AUTH` or `CH_USERS` (JWT claims supply `sub` and `role`).
- **Boot Requirement**: Each DB-backed service requires its own provisioned Oracle schema user (`CH_AUTH`, `CH_USERS`, or `CH_COURSES`) in `backend/.env` to boot and run `@SpringBootTest`.

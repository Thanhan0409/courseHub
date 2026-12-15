# CourseHub — Database Schema & Persistence Analysis

> **Analysis basis**: Inspected all `pom.xml`, `application.properties`, Java source files, and repository file tree. No live database connection was queried.

## 1. Database Configuration (Verified in Code)

### Target RDBMS: Oracle Database
All three business backend modules (`auth`, `users`, `courses`) declare the same persistence stack in their Maven POMs and Spring properties:

- **Dependencies** (`backend/auth/pom.xml`, `backend/users/pom.xml`, `backend/courses/pom.xml`):
  - `org.springframework.boot:spring-boot-starter-data-jpa` (Spring Boot `4.1.2`)
  - `com.oracle.database.jdbc:ojdbc11:23.26.4.0.0` (`runtime` scope)
- **Spring Datasource Configuration** (`backend/{auth,users,courses}/src/main/resources/application.properties`):
  ```properties
  spring.config.import=optional:file:../.env[.properties]
  spring.datasource.url=${SPRING_DATASOURCE_URL}
  spring.datasource.username=${SPRING_DATASOURCE_USERNAME}
  spring.datasource.password=${SPRING_DATASOURCE_PASSWORD}
  spring.datasource.driver-class-name=oracle.jdbc.OracleDriver
  ```
- **Local Environment File (`backend/.env`)**:
  - Present locally (gitignored via `.gitignore`) and defines the three keys: `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` (values intentionally redacted).
- **Documentation Discrepancy**:
  - `backend/README.md` (lines 63–69) still references **PostgreSQL** (`jdbc:postgresql://localhost:5432/<database>`). Actual code and recent git history (`80087b4 [BE] CH-74: Init Oracle DB and schema COURSEHUB`) confirm the project uses **Oracle Database**.
- **Hibernate / JPA DDL Properties**:
  - **Not configured** in any `application.properties` (`spring.jpa.hibernate.ddl-auto`, `spring.jpa.show-sql`, `spring.jpa.properties.hibernate.dialect`, etc. are absent).

---

## 2. Entities, Tables, Relationships, and Constraints

### JPA Entities & Relational Tables in Source Code
- **Implemented in repository source**: **None (`0` JPA `@Entity` classes, `0` `@Table` mappings, `0` Spring Data `JpaRepository` interfaces).**
- **Actual Oracle Database Schema (`COURSEHUB`)**: **Unknown / Unverified** from source code. Although git commit `80087b4` references initializing Oracle DB and schema `COURSEHUB`, no DDL scripts, schema exports, or entity definitions exist in the repository.

### Current Runtime Storage (In-Memory Only — `backend/auth`)
The only domain data structures stored at runtime exist in `backend/auth` using thread-safe in-memory maps (wiped on process restart):

1. **`Account` (`backend/auth/src/main/java/com/coursehub/auth/model/Account.java`)**
   - Stored in `InMemoryAccountRepository` (`ConcurrentMap<String, Account> accountsByEmail`, keyed by normalized lowercase email).
   - Fields:
     - `id: UUID` — Generated via `UUID.randomUUID()` on registration.
     - `email: String` — Trimmed, lowercased (`Locale.ROOT`), max 254 chars; unique enforced atomically via `ConcurrentHashMap.putIfAbsent`.
     - `firstName: String` — Trimmed, non-blank, max 100 chars.
     - `lastName: String` — Trimmed, non-blank, max 100 chars.
     - `passwordHash: String` — BCrypt hash produced by `BCryptPasswordEncoder` (default strength).
   - Missing relative to planned platform features: `role` / `roles`, `status`, `createdAt`, `updatedAt`, `emailVerified` do **not** exist yet.

2. **`StoredToken` (`backend/auth/src/main/java/com/coursehub/auth/service/RefreshTokenService.java`)**
   - Stored in `ConcurrentHashMap<String, StoredToken> tokens`, keyed by Base64URL-encoded SHA-256 digest of the raw 32-byte opaque refresh token.
   - Fields:
     - `accountId: UUID` — References `Account.id` (no foreign-key constraint; verified on refresh via `accountRepository.findById`).
     - `expiresAt: Instant` — `now + 7 days`.
   - Cleanup behavior: Expired entries are lazily purged via `tokens.entrySet().removeIf(...)` on `issue(...)`, and individual tokens are atomically removed on `consume(...)` or `revoke(...)`.

### Frontend-Only Mock Domain Shapes (Not Persisted)
- `frontend/src/models/course.ts` defines TypeScript interfaces (`Course`, `CourseSection`, `CourseLesson`, `EnrolledStudent`) used exclusively for mock Teacher Studio views (`frontend/src/data/mock-teacher-courses.ts`). **No corresponding backend tables or entities exist.**

---

## 3. Migration Files

- **Migration tools (Flyway / Liquibase)**: **Not present** in any `pom.xml`.
- **SQL migration scripts (`.sql`)**: **None** exist anywhere in the repository.
- **Schema provisioning method**: **Unknown / Unverified** (appears to be provisioned outside this repository).

---

## 4. Database Access Patterns & Startup Implications

- **Active access pattern (`backend/auth`)**: Interface-based Repository pattern (`AccountRepository` → `InMemoryAccountRepository`) with constructor injection into `AuthService`. `findByEmail` is $O(1)$ map lookup; `findById` is $O(n)$ stream scan over `accountsByEmail.values()`.
- **Active access pattern (`backend/users`, `backend/courses`)**: None implemented yet.
- **Shared Datasource Implication**: All three services (`auth`, `users`, `courses`) currently import the same `backend/.env` keys (`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`). Whether each microservice will eventually use isolated Oracle schemas/users or share one `COURSEHUB` schema is **Unknown / Unverified**.
- **Boot Requirement**: Because `spring-boot-starter-data-jpa` is on the classpath of `auth`, `users`, and `courses`, Spring Boot auto-configures a `DataSource` at startup (and in `@SpringBootTest`), so a reachable Oracle datasource configuration in `backend/.env` or environment variables is required to boot these services even though no queries execute yet.

# CourseHub Backend

The CourseHub backend is built with **Java 21**, **Spring Boot 4.1.2**, **Spring Cloud Gateway (WebMVC)**, **Oracle Database**, and **Flyway**, organized as a multi-module Maven microservices architecture.

---

## 1. Microservices Architecture

| Service | Default Port | Port Variable | Gateway Route | Responsibility |
| :--- | :---: | :--- | :--- | :--- |
| **API Gateway** (`api-gateway`) | `8000` | `GATEWAY_PORT` | Entry point | Single frontend entry point, path-based reverse proxy, CORS policy, and aggregated Swagger UI (`/api/docs`). |
| **Auth Service** (`auth`) | `8081` | `AUTH_PORT` | `/api/auth/**` | Registration, email-first login, RS256 JWT issuance, refresh token rotation, logout, and role/permission claims. |
| **Users Service** (`users`) | `8082` | `USERS_PORT` | `/api/users/**` | User profiles, account status (`ACTIVE`/`BANNED`), and admin user management. |
| **Courses Service** (`courses`) | `8083` | `COURSES_PORT` | `/api/courses/**` | Course catalog, categories, course submission, and admin publication review workflow. |
| **Content Service** | `8084` | — | `/api/content/**` | Chapters, lessons, learning resources, and lecture metadata. |
| **Enrollment Service** | `8085` | — | `/api/enrollments/**` | Course enrollments, enrollment status, and content access authorization. |
| **Payment Service** | `8086` | — | `/api/payments/**` | Orders, VNPay integration, idempotent webhook/IPN verification, and payment provider adapter. |
| **Learning Service** | `8087` | — | `/api/learning/**` | Quizzes, question bank, attempt grading, and lesson completion tracking. |
| **Q&A Service** | `8088` | — | `/api/qa/**` | Student–teacher Q&A threads and AI Q&A via provider adapter (OpenAI Responses API). |
| **Live Class Service** | `8089` | — | `/api/live-classes/**` | Online class schedules and Zoom / Google Meet link integration. |
| **Media Service** | `8090` | — | `/api/media/**` | Media upload handling and metadata management via Cloudinary. |
| **Notification Service** | `8091` | — | `/api/notifications/**` | Email notifications for enrollments, payments, course reviews, and class schedules. |
| **Analytics Service** | `8092` | — | `/api/analytics/**` | Teacher revenue/enrollment dashboards and platform operational metrics. |
| **Review & Search Services** | `8093`–`8094` | — | `/api/reviews/**`, `/api/search/**` | Course ratings/reviews and dedicated search & filtering. |

---

## 2. API Gateway Routing, CORS & OpenAPI

- **Path Preservation**: API Gateway preserves the full request path, query string, HTTP method, and body (e.g., `http://localhost:8000/api/auth/login` forwards to `http://localhost:8081/api/auth/login`). All service controllers follow the `/api/<service>` prefix convention.
- **Upstream Overrides**: Each Gateway route supports both port variables (`AUTH_PORT`, `USERS_PORT`, `COURSES_PORT`) and full-URL overrides (`AUTH_SERVICE_URL`, `USERS_SERVICE_URL`, `COURSES_SERVICE_URL`). Full URLs take precedence over port defaults (used automatically in Docker Compose via Docker internal DNS such as `http://auth:8081`).
- **CORS**: Allows browser requests from the local frontend origin (`http://localhost:5173`) for standard API methods with `Authorization` and `Content-Type` headers.
- **Shared Swagger UI**: Available at `http://localhost:8000/api/docs`, aggregating service OpenAPI specs (`/api/auth/v3/api-docs`, `/api/users/v3/api-docs`, `/api/courses/v3/api-docs`).
- **Health Checks**: Gateway exposes its own health endpoint at `http://localhost:8000/actuator/health` without proxying downstream actuator endpoints.

---

## 3. Oracle Database & Flyway Migrations

Schema evolution is managed centrally in `backend/db-migration/` using **Flyway 12.4.0** (`flyway-maven-plugin` + `flyway-database-oracle`) and Oracle JDBC `ojdbc11`:

- **Schema**: `V1__init_coursehub_schema.sql` provisions the 24-table CourseHub relational schema (compatible with Oracle `19c`, `21c XE`, and `23ai`), aligned with `docs/database/coursehub.dbml`.
- **Safe Schema Governance**: All JPA services configure `spring.jpa.hibernate.ddl-auto=none` and `spring.jpa.open-in-view=false` so Hibernate never mutates tables automatically.
- **Migration Policy**: Never edit an already-applied versioned SQL file. Always add new versioned migrations (`V2__...sql`, `V3__...sql`) under `backend/db-migration/src/main/resources/db/migration/`.

```powershell
# Run from backend/
.\db-migration\migrate.ps1 info      # Check migration status
.\db-migration\migrate.ps1 migrate   # Apply pending migrations
.\db-migration\migrate.ps1 validate  # Verify applied checksums
```

---

## 4. Quick Start & Running Services

Configure `backend/.env` from `backend/.env.example`, then choose one of the two unified workflows (see full instructions, IDE debugging tips, and troubleshooting in [ENVIRONMENT_GUIDE.md](./ENVIRONMENT_GUIDE.md)):

### Option 1 — Local JVM Runner (Windows PowerShell)
```powershell
cd backend
.\dev.ps1 up -Build -Migrate   # Migrate DB, build JARs, start all services in order
.\dev.ps1 status               # Inspect ports, PIDs, and healthchecks
.\dev.ps1 logs auth -Tail 50   # View service logs
.\dev.ps1 down                 # Stop all services cleanly
```

### Option 2 — Docker Compose (Automatic `db-migrate` + Shared `Dockerfile`)
```powershell
cd backend

# Connect to host local Oracle Database (default)
docker compose up -d --build

# Or run with a containerized Oracle Free 23 instance (no local Oracle required)
docker compose -f compose.yml -f compose.oracle.yml up -d --build

docker compose down
```

---

## 5. Build & Automated Tests

From `backend/` (using `mvn` or the included Maven wrappers):

```powershell
# Package all backend modules
mvn -f pom.xml package -DskipTests

# Run API Gateway routing, CORS, and Swagger tests
mvn -f api-gateway/pom.xml test

# Run Auth service security, validation, and JWT/refresh flow tests
mvn -f auth/pom.xml test
```

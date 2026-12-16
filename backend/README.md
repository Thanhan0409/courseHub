## Architecture

This project uses a microservices architecture with the following services:
- **API Gateway** (Port 8000) - Entry point for the frontend; routes requests to backend services and can perform initial JWT checks.
- **Auth Service** (Port 8081) - Registration, login, token issuance, roles, and permissions.
- **Users Service** (Port 8082) - User profiles, account status, and Admin account management.
- **Courses Service** (Port 8083) - Course information, categories, course submission, and Admin review before publication.
- **Content Service** (Port 8084) - Course sections, lessons, learning materials, and lesson metadata.
- **Enrollment Service** (Port 8085) - Course registration, enrollment status, and access checks for enrolled students.
- **Payment Service** (Port 8086) - Payment processing, VNPay integration, payment webhooks, and a provider adapter for future gateways.
- **Learning Service** (Port 8087) - Quiz questions and attempts, learning progress, and completion tracking.
- **Q&A Service** (Port 8088) - Student questions and teacher answers; can add AI Q&A through a provider adapter.
- **Live Class Service** (Port 8089) - Online class schedules and meeting links; can integrate Zoom or Google Meet APIs.
- **Media Service** (Port 8090) - Upload handling and media metadata; integrates with Cloudinary for videos, documents, and thumbnails.
- **Notification Service** (Port 8091) - Email notifications for enrollment, payment, course updates, and class schedules.
- **Analytics Service** (Port 8092) - Teacher dashboard data such as revenue, enrollments, and course activity.
- **Review Service** (Port 8093) - Course ratings and reviews; planned for a later version.
- **Search Service** (Port 8094) - Dedicated course search and filtering; can be added later if Courses Service search becomes insufficient.

## Local configuration and routing

Only API Gateway, Auth, Users, and Courses currently exist in source. Ports 8084–8094 are reserved for the planned services above.

| Service / directory | Default port | Port environment variable | Gateway path |
| --- | --- | --- | --- |
| `api-gateway` | 8000 | `GATEWAY_PORT` | Frontend entry point |
| `auth` | 8081 | `AUTH_PORT` | `/api/auth/**` |
| `users` | 8082 | `USERS_PORT` | `/api/users/**` |
| `courses` | 8083 | `COURSES_PORT` | `/api/courses/**` |

Gateway preserves the complete request path, query, method, and body. For example, `http://localhost:8000/api/users/123` is forwarded to `http://localhost:8082/api/users/123`. Future controllers must use these same `/api/<service>` prefixes. No business controllers exist yet, so a 404 response alone does not verify routing.

Gateway upstream URLs can be overridden independently:

| Environment variable | Default |
| --- | --- |
| `AUTH_SERVICE_URL` | `http://localhost:${AUTH_PORT:8081}` |
| `USERS_SERVICE_URL` | `http://localhost:${USERS_PORT:8082}` |
| `COURSES_SERVICE_URL` | `http://localhost:${COURSES_PORT:8083}` |

### CORS and API documentation

The Gateway allows browser requests from the local frontend origin `http://localhost:5173` with the API methods and `Authorization` / `Content-Type` headers. Add the frontend's deployed origin to the Gateway CORS configuration when deploying the UI elsewhere.

The shared Swagger UI is available at `http://localhost:8000/api/docs`. It lists Auth, Users, and Courses specs at `/api/auth/v3/api-docs`, `/api/users/v3/api-docs`, and `/api/courses/v3/api-docs`. Auth's OpenAPI endpoint is public so Swagger UI can load it; the Auth API's own protected routes still require Bearer authentication. Users and Courses do not have business controllers yet, so their current specs contain no business operations.

The `${VARIABLE:default}` notation uses the variable when set and otherwise its default. Full service URLs take precedence over the port-based defaults. Environment variables belong to each process: when changing a backend port, also set that variable in the Gateway terminal, or provide its full service URL there. Standard Spring Boot overrides such as `SERVER_PORT` or `--server.port` also work; these do not automatically update Gateway upstreams.

### Prerequisites and build

Use Java 21 and either an installed Maven or the included Maven wrappers. Wrapper and dependency downloads require network access on first use. From the backend directory in PowerShell:

If the Windows wrapper fails with `Cannot index into a null array`, use an installed Maven by replacing `.\<service>\mvnw.cmd` with `mvn` in the commands below. That wrapper startup error occurs before Maven runs.

```powershell
# Build all four modules without running context tests that need a database.
.\api-gateway\mvnw.cmd -f pom.xml package -DskipTests

# Run Gateway context and HTTP routing tests against local fake upstreams.
.\api-gateway\mvnw.cmd -f api-gateway/pom.xml test
```

### Oracle Database & Flyway migrations

Auth, Users, and Courses require a reachable Oracle Database and datasource configuration. Copy `backend/.env.example` to `backend/.env` and set your Oracle connection values (or export them in the terminal):

```properties
SPRING_DATASOURCE_URL=jdbc:oracle:thin:@//localhost:1521/FREEPDB1
SPRING_DATASOURCE_USERNAME=COURSEHUB
SPRING_DATASOURCE_PASSWORD=<password>
```

Schema migrations are managed centrally in `backend/db-migration/` using **Flyway** (`V1__init_coursehub_schema.sql` creates all 24 CourseHub tables). From the `backend` directory in PowerShell:

```powershell
# Inspect migration status against Oracle
.\db-migration\migrate.ps1 info

# Apply pending migrations
.\db-migration\migrate.ps1 migrate

# Validate applied migration checksums
.\db-migration\migrate.ps1 validate
```

Never edit an already-applied versioned migration file (such as `V1__init_coursehub_schema.sql`). For future schema changes, add a new versioned file under `backend/db-migration/src/main/resources/db/migration/` (for example, `V2__add_refresh_token_table.sql`). Backend services use `spring.jpa.hibernate.ddl-auto=none` so Hibernate never mutates the schema automatically. Full-module context tests also require working datasource settings.

### Start the services

Open four PowerShell terminals in the backend directory. Start Auth, Users, and Courses first, then Gateway; run one command per terminal:

```powershell
.\auth\mvnw.cmd -f auth/pom.xml spring-boot:run
.\users\mvnw.cmd -f users/pom.xml spring-boot:run
.\courses\mvnw.cmd -f courses/pom.xml spring-boot:run
.\api-gateway\mvnw.cmd -f api-gateway/pom.xml spring-boot:run
```

Example: to move Users to port 8182, set `$env:USERS_PORT = '8182'` in both the Users and Gateway terminals before starting them. Alternatively, set `$env:USERS_SERVICE_URL = 'http://localhost:8182'` only in the Gateway terminal. To move Gateway itself from its default port 8000, set `$env:GATEWAY_PORT = '8180'` in its terminal and point the frontend at that port.

### Verify before deployment

- Confirm startup logs show the intended, distinct ports. If a port is occupied, free it or override that service's port and update Gateway's upstream configuration.
- Check `/actuator/health` directly on each service's port. Gateway, Users, and Courses currently have no security starter; Auth has Spring Security defaults and may require authentication. Keep the existing security behavior.
- Gateway does not publish separate routes for backend Actuator endpoints. Its own `http://localhost:8000/actuator/health` checks Gateway only.
- Gateway routing tests exercise all three routes against fake HTTP upstreams, verify preserved request details, service selection, port-based upstream overrides, and full-URL precedence, and confirm unmatched paths and Gateway health never reach those upstreams. They do not verify business APIs, database readiness, or authentication behavior in the real services.
- Docker, deployment networking, JWT verification, and CORS configuration are outside this setup.

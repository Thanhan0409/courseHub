# CourseHub Backend Environment & Startup Guide (`ENVIRONMENT_GUIDE.md`)

This guide explains the **two standard ways to run the CourseHub backend microservices stack** (`api-gateway`, `auth`, `users`, `courses`, plus **RabbitMQ** and isolated **1:1 Oracle Schemas** `CH_AUTH`, `CH_USERS`, `CH_COURSES`):

1. **Option 1 — Local JVM Runner (`backend/dev.ps1`)**: Runs packaged Spring Boot JARs directly on your local Windows JVM (with local Oracle + RabbitMQ container) — **low RAM overhead, fast startup**, ideal for daily development and IDE debugging.
2. **Option 2 — Docker Compose (`backend/compose.yml` & `backend/compose.oracle.yml`)**: Runs the full containerized stack including **RabbitMQ**, **autonomous per-service Flyway migrations**, and optional **containerized Oracle Free 23** with automatic `db-bootstrap` schema provisioning.

---

## 1. Prerequisites & `.env` Configuration

### Required Tools
- **For Option 1 (`.\dev.ps1`)**:
  - Windows PowerShell 5.1+
  - **Java 21** (`java -version`)
  - Apache Maven (`mvn` on `PATH` or cached via `mvnw`; resolved automatically by `dev.ps1`)
  - A running **local Oracle Database** (e.g., Oracle Free 23 at `localhost:1521/FREEPDB1`)
- **For Option 2 (`docker compose`)**:
  - **Docker Desktop** (Docker Engine + Docker Compose V2)
  - Local Java and Maven are not required (and local Oracle is not required when using `compose.oracle.yml`)

### Create `backend/.env`
Copy `backend/.env.example` to `backend/.env` (`.env` is gitignored — never commit real credentials):

```powershell
cd backend
Copy-Item .env.example .env
```

Fill in your Oracle schema & RabbitMQ connection values in `backend/.env`:

```properties
ORACLE_DATASOURCE_URL=jdbc:oracle:thin:@//localhost:1521/FREEPDB1

AUTH_DB_USERNAME=CH_AUTH
AUTH_DB_PASSWORD=<your_auth_schema_password>

USERS_DB_USERNAME=CH_USERS
USERS_DB_PASSWORD=<your_users_schema_password>

COURSES_DB_USERNAME=CH_COURSES
COURSES_DB_PASSWORD=<your_courses_schema_password>

RABBITMQ_HOST=localhost
RABBITMQ_PORT=5672
RABBITMQ_USERNAME=coursehub
RABBITMQ_PASSWORD=coursehub_dev_pass
```

> **One-time Local Oracle Schema Bootstrap**: Before starting local services the first time, run `.\db-bootstrap\bootstrap-local.ps1` and execute the generated `backend/.run/bootstrap-schemas.generated.sql` once as `SYSTEM`/`SYSDBA` on `FREEPDB1` (see `backend/db-bootstrap/README.md`). When running with `.\dev.ps1`, start RabbitMQ via `docker compose up -d rabbitmq`.

> **Optional environment variables** (do not add them to `.env` unless you want to override defaults):
> - `DOCKER_ORACLE_DATASOURCE_URL`: defaults to `jdbc:oracle:thin:@//host.docker.internal:1521/FREEPDB1` (used by `compose.yml` to reach local Oracle on the host).
> - `ORACLE_DOCKER_PORT`: defaults to `1522` (host port mapped to container port `1521` in `compose.oracle.yml`, avoiding conflicts with local port `1521`).
> - `RABBITMQ_MANAGEMENT_PORT`: defaults to `15672` (RabbitMQ Dashboard at `http://localhost:15672`).
> - `GATEWAY_PORT` (`8000`), `AUTH_PORT` (`8081`), `USERS_PORT` (`8082`), `COURSES_PORT` (`8083`).

---

## 2. Option 1: Local JVM Runner (`.\dev.ps1`)

> **Best for:** Daily development on Windows — especially when working on the Frontend and needing the full Backend running quickly, or when debugging a single service inside IntelliJ IDEA / VS Code while running the remaining services in the background.

Open PowerShell in the `backend/` directory:

```powershell
cd backend
```

### 2.1. Common Commands

```powershell
# First run (or after Java code changes / git pull): package JARs and start all 4 services
.\dev.ps1 up -Build

# Subsequent runs (no Java changes): fast startup (~5-15 seconds)
.\dev.ps1 up

# Run Flyway migrations automatically before starting services
.\dev.ps1 up -Migrate

# Show status table for all services (Port, PID, RUNNING/STOPPED, HEALTHY/DOWN)
.\dev.ps1 status

# View recent logs for a service (default: last 100 lines)
.\dev.ps1 logs auth -Tail 50

# Follow logs in real time (Ctrl+C to exit)
.\dev.ps1 logs auth -Follow

# View stderr logs only
.\dev.ps1 logs auth -Err

# Stop all tracked services cleanly and release ports
.\dev.ps1 down
```

### 2.2. Selective Startup & IDE Debugging Workflow

```powershell
# Start only Auth + API Gateway (saves RAM when working on Auth flows)
.\dev.ps1 up -Only auth,api-gateway

# After editing auth code: rebuild and restart only auth
.\dev.ps1 restart -Only auth -Build

# IDE Debugging tip:
# Start all background services EXCEPT auth, then launch auth in Debug mode inside your IDE
.\dev.ps1 up -Exclude auth
```

### 2.3. Build & Flyway Migration Wrappers

```powershell
# Build JARs only (all modules or selected modules)
.\dev.ps1 build
.\dev.ps1 build -Only auth,api-gateway

# Run per-service Flyway migrations (all DB services, or targeted with -Only)
.\dev.ps1 migrate-info                   # Inspect Flyway history across CH_AUTH, CH_USERS, CH_COURSES
.\dev.ps1 migrate                        # Apply pending migrations to all DB services
.\dev.ps1 migrate -Only auth,users       # Apply migrations only for selected services
.\dev.ps1 migrate-validate               # Validate applied migration checksums
```

### 2.4. How It Works
- Services are declared in a single registry file: `backend/scripts/services.json`.
- Services with `startOrder: 1` (`auth`, `users`, `courses`) start in parallel first; once all report `200 OK` on their `healthPath` (`auth` → `/api/auth/v3/api-docs`, `users`/`courses` → `/actuator/health`), `startOrder: 2` (`api-gateway`) starts.
- Process PIDs and stdout/stderr logs are stored under `backend/.run/` (gitignored).

---

## 3. Option 2: Docker Compose

> **Best for:** Running the full stack in an isolated, deployment-like environment (automatic Flyway `db-migrate`, Docker internal DNS, container healthchecks), demos, or onboarding contributors who do not have Java, Maven, or Oracle installed locally.

Make sure **Docker Desktop** is running and `dev.ps1` is stopped (`.\dev.ps1 down`) so ports `8000, 8081, 8082, 8083` are free. Open PowerShell in `backend/`:

```powershell
cd backend
```

### 3.1. Scenario A — Using Your Local Oracle Database (Default)

Connects containers to the **local Oracle Database running on your host machine** via `host.docker.internal:1521/FREEPDB1` (sharing the same schema/data you inspect in PL/SQL Developer or use with `.\dev.ps1`):

```powershell
# Build images (using the shared backend/Dockerfile) and start the stack in the background
docker compose up -d --build

# Subsequent starts when Java code has not changed
docker compose up -d

# Stop and remove containers (does not affect your local Oracle Database)
docker compose down
```

### 3.2. Scenario B — Machines Without Local Oracle (Containerized Oracle Overlay)

Combine `compose.yml` with `compose.oracle.yml` so Docker automatically provisions an **Oracle Free 23** container (`gvenzl/oracle-free:23-slim`), runs `db-bootstrap/01-create-schemas.sh` to create `CH_AUTH`, `CH_USERS`, and `CH_COURSES`, starts **RabbitMQ**, switches all backend services to `oracle:1521/FREEPDB1`, and lets each service run its own Flyway V1 migration automatically on boot:

```powershell
# Start full stack with containerized Oracle (host port 1522 -> container port 1521)
docker compose -f compose.yml -f compose.oracle.yml up -d --build

# Check container states
docker compose -f compose.yml -f compose.oracle.yml ps -a

# Stop containers (preserves database data in the oracle_data volume)
docker compose -f compose.yml -f compose.oracle.yml down

# Stop containers AND delete the oracle_data volume (fresh empty database)
docker compose -f compose.yml -f compose.oracle.yml down -v
```

### 3.3. Inspecting Containers & Logs

```powershell
# Show all containers, including exited one-shot db-migrate
# Expected: db-migrate -> Exited (0); auth, users, courses, api-gateway -> Up (healthy)
docker compose ps -a

# Inspect Flyway migration output
docker compose logs db-migrate

# Follow live logs for a specific service
docker compose logs -f auth
docker compose logs -f api-gateway

# Validate Compose YAML syntax before starting
docker compose -f compose.yml config --quiet
docker compose -f compose.yml -f compose.oracle.yml config --quiet
```

### 3.4. Startup Dependency Chain
```text
[Oracle DB (host local OR oracle container + db-bootstrap)]   [RabbitMQ (:5672 / UI :15672)]
                        │                                                 │
                        └───────────────────────┬─────────────────────────┘
                                                ▼
1. auth (8081, CH_AUTH) + courses (8083, CH_COURSES)  (each runs its own Flyway on boot)
                        │  auth service_healthy + rabbitmq service_healthy
                        ▼
2. users (8082, CH_USERS)  (runs its own Flyway, subscribes to auth.user.registered)
                        │  all service_healthy
                        ▼
3. api-gateway (8000)  (routes via Docker DNS: http://auth:8081, http://users:8082, http://courses:8083)
```

---

## 4. Quick Smoke Test (Applies to Both Options)

- **Shared Swagger UI**: Open `http://localhost:8000/api/docs` in your browser.
- **PowerShell Probes**:

```powershell
# 1. API Gateway healthcheck -> expected: status : UP
Invoke-RestMethod http://localhost:8000/actuator/health

# 2. Auth API via API Gateway -> expected: action : REGISTER (or LOGIN)
Invoke-RestMethod -Method Post `
  -Uri http://localhost:8000/api/auth/check-email `
  -ContentType 'application/json' `
  -Body '{"email":"smoke-test@example.com"}'
```

---

## 5. Adding Future Microservices (Ports `8084`–`8094`)

When adding a new Spring Boot microservice (e.g., `content` on port `8084`), you do **not** need to modify `dev.ps1` or create a new `Dockerfile`:
1. Add `<module>content</module>` to `backend/pom.xml` and add the `/api/content/**` route to `backend/api-gateway/src/main/resources/application.properties`.
2. Add **one entry** to `backend/scripts/services.json` (for `.\dev.ps1`).
3. Add **one service block** referencing the shared `Dockerfile` (`target: runtime`, `MODULE_NAME: content`) in `backend/compose.yml` (and override `SPRING_DATASOURCE_URL` in `backend/compose.oracle.yml` if the service uses Oracle).

---

## 6. Troubleshooting

| Symptom | Common Cause | Resolution |
| --- | --- | --- |
| `Port 8000/8081 is already in use` | Both `dev.ps1` and `docker compose` (or an IDE instance) are running simultaneously | Stop one side with `.\dev.ps1 down` or `docker compose down`, or override the port in `backend/.env` |
| `Missing Oracle datasource settings` | `backend/.env` has not been created or is missing `SPRING_DATASOURCE_*` keys | Copy `backend/.env.example` to `backend/.env` and fill in URL, username, and password |
| `db-migrate` cannot connect to `host.docker.internal:1521` | Local Oracle service is stopped, or Windows Firewall blocks TCP `1521` from Docker | Verify the local Oracle service is running and allow inbound TCP `1521` from the Docker network if blocked |
| `.\dev.ps1` fails with `running scripts is disabled` | PowerShell execution policy blocks local scripts | Run once: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned` |

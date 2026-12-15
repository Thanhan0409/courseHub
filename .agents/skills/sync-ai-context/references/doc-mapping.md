# CourseHub Documentation Ownership & Sync Mapping

Use this guide when deciding which `docs/ai-context/*.md` files to update and what evidence must be verified before writing.

## 1. File Ownership Matrix

| Target Document | Owns These Facts | Source Paths to Inspect |
| :--- | :--- | :--- |
| `docs/ai-context/project-overview.md` | Project purpose, tech stack & exact versions, module inventory, Implemented / Partially Implemented / Planned status summary | `backend/pom.xml`, `backend/*/pom.xml`, `frontend/package.json`, `backend/README.md`, `frontend/README.md` |
| `docs/ai-context/architecture.md` | High-level system diagram, module dependencies, runtime sync/async communication, CORS/Gateway routing overview, design patterns, doc-vs-code discrepancies | `backend/api-gateway/**`, `backend/*/src/main/resources/application.*`, `frontend/src/router/**`, `frontend/src/api/**`, `frontend/src/stores/**` |
| `docs/ai-context/backend-architecture.md` | Per-service package layout, port & env vars, traced Controller→Service→Repository flows, authentication & authorization mechanics, backend test scope | `backend/*/src/main/java/**`, `backend/*/src/main/resources/**`, `backend/*/src/test/java/**` |
| `docs/ai-context/frontend-architecture.md` | `frontend/src/` folder map, API/DTO/Mapper/Model/Service/Store/Router layering, route table & guards, traced user interaction flows, mock vs live boundaries | `frontend/src/**`, `frontend/vite.config.ts`, `frontend/.env.example`, `frontend/index.html` |
| `docs/ai-context/database-schema.md` | Database engine/driver/config, JPA `@Entity` & `@Table` definitions, relationships/constraints, in-memory stores, migration tool/scripts (Flyway/Liquibase/SQL), boot requirements | `backend/*/pom.xml`, `backend/*/src/main/resources/application.*`, `backend/*/src/main/resources/db/**`, `**/entity/**`, `**/model/**`, `**/repository/**` |
| `docs/ai-context/api-conventions.md` | Gateway path routing & CORS, Swagger/OpenAPI URLs, every implemented HTTP endpoint (method, path, auth, request/response DTOs, validation, status codes), `ApiError` codes, frontend consumption status | `backend/api-gateway/**`, `**/controller/**`, `**/dto/**`, `**/exception/**`, `**/SecurityConfig.java`, `frontend/src/api/**`, `frontend/src/dtos/**` |
| `docs/ai-context/coding-conventions.md` | Naming conventions (Java/TS/Vue), formatting/ESLint/TSConfig rules, error-handling & validation patterns, testing frameworks & coverage gaps, Git workflow conventions | `frontend/eslint.config.js`, `frontend/tsconfig*.json`, `backend/AGENTS.md`, `git_convention.pdf`, `**/src/test/**`, `**/exception/**` |

## 2. Change-Type Quick Checklist

### Adding a New Backend Microservice (e.g., `payment`, `enrollment`)
1. `project-overview.md`: Add module row + move service from *Planned* to *Implemented* (or *Scaffold only*); list new dependencies/versions.
2. `architecture.md`: Add box & route arrow in ASCII diagram; note any service-to-service HTTP/event calls.
3. `backend-architecture.md`: Add service table row + dedicated `2.x` section with package layout, flows, and security.
4. `database-schema.md`: Document datasource config, entities, tables, and migrations (or note if scaffold/in-memory).
5. `api-conventions.md`: Add Gateway route prefix, Swagger URL, endpoints, DTOs, and error codes.

### Adding a New Frontend Feature (Live or Mock)
1. `frontend-architecture.md`: Update folder tree, route table (`requiresAuth` vs `mockPreview`), and user interaction flows.
2. `api-conventions.md`: Flip "Frontend Consumed?" column to `Yes` for newly integrated backend endpoints.
3. `project-overview.md`: Update *Implemented* vs *Partially Implemented* status.

### Adding Database Persistence / Migrations
1. `database-schema.md`: Document entities, columns, keys, constraints, migration tool version, and migration filenames.
2. `backend-architecture.md`: Update traced flows from Controller → Service → JPA Repository → Oracle DB (replace in-memory notes once migrated).
3. `project-overview.md`: Move Oracle persistence from *Partially Implemented* to *Implemented* for affected services.

## 3. Quality Guardrails

- **No silent stale claims**: Whenever moving a feature to *Implemented*, grep `docs/ai-context/` for old statements (e.g., *"no controllers yet"*, *"0 JPA entities"*, *"not called by frontend"*) and remove/update them.
- **No secret exposure**: Never paste credentials, JDBC passwords, JWT private keys, or API secrets from `.env` files.
- **Keep docs concise and factual**: Describe what the code *does*, not what a future sprint *might* do (keep planned items strictly in clearly labeled *Planned / Missing* sections).

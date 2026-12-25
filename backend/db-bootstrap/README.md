# CourseHub Oracle Schema Bootstrap (`backend/db-bootstrap`)

This directory contains **one-time DBA provisioning scripts** for creating isolated Oracle users/schemas (1 Microservice = 1 Schema) on a single Oracle Database Server (`FREEPDB1`).

> **Why separate from Flyway?**
> Creating Oracle users (`CREATE USER ... IDENTIFIED BY ...`) requires DBA privileges (`SYS`/`SYSTEM`) and environment-specific passwords that must never be hardcoded into versioned Flyway SQL files. Once schemas exist, each microservice owns and runs its own Flyway migrations using its least-privilege user.

---

## Option A — Dockerized Oracle (`compose.oracle.yml`)

No manual steps required! `compose.oracle.yml` mounts `01-create-schemas.sh` into `/container-entrypoint-initdb.d/`, so `gvenzl/oracle-free:23-slim` automatically creates `CH_AUTH`, `CH_USERS`, and `CH_COURSES` on first startup using passwords from `backend/.env`.

## Option B — Local Oracle Database on Windows

1. Configure `AUTH_DB_*`, `USERS_DB_*`, `COURSES_DB_*` in `backend/.env` (see `backend/.env.example`).
2. Generate a gitignored SQL file populated from your local `.env`:
   ```powershell
   cd backend
   .\db-bootstrap\bootstrap-local.ps1
   ```
3. Run the generated `backend/.run/bootstrap-schemas.generated.sql` **once** as `SYSTEM` / `SYSDBA` on `FREEPDB1` (via Oracle SQL Developer, SQLcl, or SQL*Plus).
4. Run Flyway migrations for all 3 microservices:
   ```powershell
   .\dev.ps1 migrate
   ```
5. *(Optional — preserve legacy dev data from old `COURSEHUB` schema)*:
   After step 4, run `02-migrate-legacy-data.sql` **once** as `SYSTEM` / `SYSDBA` on `FREEPDB1` to copy your existing teacher account and courses into `CH_AUTH`, `CH_USERS`, and `CH_COURSES`.

## Verify Schema Isolation

Log into Oracle as `CH_COURSES` and run:
```sql
SELECT * FROM CH_AUTH.AUTH_ACCOUNT;
```
Oracle must reject the query with `ORA-00942: table or view does not exist`, confirming strict least-privilege schema isolation.

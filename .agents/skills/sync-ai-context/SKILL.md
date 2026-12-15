---
name: sync-ai-context
description: >-
  Use this skill after implementing a new feature, refactoring architecture,
  adding APIs/entities/services, or before opening a pull request in CourseHub
  to incrementally synchronize the technical documentation under `docs/ai-context/`
  with the actual source code.
---

# Sync CourseHub AI Context (`docs/ai-context/`)

Incrementally update `docs/ai-context/*.md` so AI context stays accurate without rewriting unaffected sections or fabricating unimplemented details.

## Core Rules

1. **Source of truth is code, not plans**: Never document planned features as implemented. Clearly label features as **Implemented**, **Partially Implemented**, or **Planned / Missing**.
2. **Do not modify application source code**: Only update files under `docs/ai-context/` unless the user explicitly asks otherwise.
3. **Never leak secrets**: Only document environment variable names (never values from `backend/.env` or local `.env` files).
4. **Cite actual file paths**: Every architectural, API, or schema claim must trace back to real files inspected in the repo.
5. **Mark unknowns explicitly**: If a runtime DB schema, deployment config, or external contract cannot be verified from source, mark it `Unknown` or `Unverified`.

## Workflow

### Step 1: Detect changed files and impacted docs
Run the PowerShell helper script from the repository root to compare the current branch and working tree against `dev` (or pass `-BaseRef <branch/commit>`):

```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/sync-ai-context/scripts/detect-changes.ps1
```

Inspect the script output to identify:
- Changed/added/deleted source files.
- Recommended target files under `docs/ai-context/`.

### Step 2: Inspect actual changed source files
- Read the modified or newly added files before editing any documentation.
- Consult [doc-mapping.md](./references/doc-mapping.md) to verify exact section ownership across all 7 files in `docs/ai-context/`.
- For a concrete walkthrough (e.g., adding a new microservice + frontend flow), review [payment-feature-sync-example.md](./references/examples/payment-feature-sync-example.md).

### Step 3: Apply targeted updates to `docs/ai-context/`
- Edit **only** the impacted `docs/ai-context/*.md` files.
- Preserve existing structure, tables, and file-path evidence conventions.
- Check for cross-file consistency:
  - New service/port → update `project-overview.md`, `architecture.md`, `backend-architecture.md`, `api-conventions.md`.
  - New JPA entity/table/migration → update `database-schema.md` (and remove "0 entities" notes if superseded).
  - New endpoint/DTO/error code → update `api-conventions.md` (and note whether frontend consumes it).
  - New route/store/view/API client → update `frontend-architecture.md`.
  - New tooling, lint rule, or testing framework → update `coding-conventions.md`.

### Step 4: Verify and report
1. Run `git diff --stat docs/ai-context/` to confirm only intended documentation files were modified.
2. Confirm no secrets or credentials appear in `git diff docs/ai-context/`.
3. Present the final summary using [sync-report-template.md](./assets/sync-report-template.md).

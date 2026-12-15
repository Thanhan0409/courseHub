---
name: add-frontend-feature
description: >-
  Use this skill when building a new business feature, page, dialog, Pinia store,
  or backend API integration in the CourseHub Vue 3 frontend (`frontend/src/`),
  or when migrating a mock preview view (such as Teacher Studio) to live backend
  endpoints. Enforces the DTO-Mapper-Model-API-Service-Store-View architecture,
  strict TypeScript rules, Vietnamese UI conventions, and automated verification.
---

# Add Frontend Feature (CourseHub)

Implement or migrate frontend features under `frontend/src/` consistently with the existing CourseHub Vue 3 + TypeScript + Pinia + Vue Router architecture.

## Preconditions

1. Inspect `docs/ai-context/frontend-architecture.md` and `docs/ai-context/api-conventions.md` (if present) to verify existing routes, conventions, and available backend endpoints.
2. Inspect at least one reference slice before writing code:
   - Live backend integration reference: `frontend/src/api/authApi.ts`, `frontend/src/dtos/auth.dto.ts`, `frontend/src/mappers/authMapper.ts`, `frontend/src/services/authService.ts`, `frontend/src/stores/auth.ts`.
   - Mock preview reference: `frontend/src/data/mock-teacher-courses.ts`, `frontend/src/stores/teacherCourses.ts`, `frontend/src/router/teacher-router.ts`.

## Core Rules

1. **Unidirectional layering (live features)**: `View/Component` → `Pinia Store` → `Service` → `API + Mapper` → `src/api/httpClient.ts`. Never call `fetch` directly from `.vue` files or Pinia stores.
2. **Strict TypeScript (`frontend/tsconfig.app.json`)**:
   - Use `import type` for type-only imports (`verbatimModuleSyntax: true`).
   - Do **not** use TypeScript `enum` or constructor parameter properties (`erasableSyntaxOnly: true`); use string union types instead.
   - Leave no unused locals or parameters (`noUnusedLocals`, `noUnusedParameters`).
3. **Authenticated API calls**: Before calling any protected `/api/<service>/**` endpoint, call `await useAuthStore().ensureValidSession()` and pass `accessToken: authStore.accessToken` to `requestJson(...)`.
4. **Uniform error handling**: Catch `ApiClientError` in Pinia stores, populate `error`, `errorCode`, and `fieldErrors` refs (with `clearError()`), and return `boolean` or `T | null` instead of throwing raw errors to views.
5. **Mock-first boundary**: When backend endpoints do not exist yet, isolate mock data in `frontend/src/data/mock-<domain>.ts`, keep domain interfaces in `frontend/src/models/`, and mark preview-only routes with `meta: { mockPreview: true }` so replacing mock state with `api/` + `service/` later does not require rewriting UI components.
6. **UI & styling conventions**:
   - Vue 3 Composition API with `<script setup lang="ts">` and Pinia Setup Stores (`defineStore('id', () => { ... })`).
   - User-facing copy, date/currency formatting (`vi-VN`), and sorting (`localeCompare(..., 'vi')`) in Vietnamese; icons from `lucide-vue-next`; Bootstrap 5 utility classes + `<style scoped>` (or shared `src/styles/<feature>.css` when shared across multiple domain views).
   - Single quotes, no semicolons, 2-space indentation.

## Workflow

### Step 1: Decide Live vs. Mock Scope
- Consult [layer-architecture.md](./references/layer-architecture.md) for layer boundaries and file naming conventions.
- If migrating a mock feature to live backend APIs, review [course-api-integration.md](./references/examples/course-api-integration.md).

### Step 2: Implement Bottom-Up
Use the templates in [feature-templates.md](./assets/feature-templates.md) and create/update only the needed layers:
1. `frontend/src/dtos/<domain>.dto.ts` *(live API only)* — Wire request/response interfaces suffixed with `Dto`.
2. `frontend/src/models/<domain>.ts` — Clean frontend domain types (no `Dto` suffix).
3. `frontend/src/mappers/<domain>Mapper.ts` *(live API only)* — Pure `to*` converters (`DTO -> Model`, plus payload mappers if needed).
4. `frontend/src/api/<domain>Api.ts` *(live API only)* — Thin wrappers over `requestJson` / `postJson` targeting Gateway `/api/<service>/**`.
5. `frontend/src/services/<domain>Service.ts` *(live API only)* — Orchestrates `<domain>Api` and `<domain>Mapper`.
6. `frontend/src/data/mock-<domain>.ts` *(mock only)* — Static demo data.
7. `frontend/src/stores/<domain>.ts` — Pinia setup store managing reactive state, `pending`, `error`, `errorCode`, `fieldErrors`, and actions.
8. `frontend/src/views/<domain>/*.vue` & `frontend/src/components/<domain>/*.vue` — UI views and reusable components.
9. `frontend/src/router/<domain>-router.ts` (registered in `frontend/src/router/index.ts`) — Lazy-loaded routes with `meta: { requiresAuth: true }` (live protected) or `meta: { mockPreview: true }` (mock preview).

### Step 3: Verify Build, Types, and Lint
Run the verification script from the repository root:

```powershell
powershell -ExecutionPolicy Bypass -File .agents/skills/add-frontend-feature/scripts/verify-frontend.ps1
```

Confirm `npm run lint`, `npm run type-check`, and `npm run build` all pass with exit code `0`.

### Step 4: Post-Feature Context Sync
If new routes, stores, or backend API integrations were added, remind the user (or run the `sync-ai-context` skill) to update `docs/ai-context/frontend-architecture.md` and `docs/ai-context/api-conventions.md` before opening a PR.

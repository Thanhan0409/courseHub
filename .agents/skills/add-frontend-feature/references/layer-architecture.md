# CourseHub Frontend Layer Architecture Reference

This reference summarizes the verified architecture and conventions in `frontend/src/`.

## 1. Layer Responsibilities & Naming

| Layer | Path Pattern | Naming Convention | Responsibility |
| :--- | :--- | :--- | :--- |
| **HTTP Transport** | `src/api/httpClient.ts` | `camelCase.ts` | Shared `fetch` wrapper, Gateway `VITE_API_BASE_URL` resolution, Bearer header injection, `ApiClientError` normalization. |
| **API Client** | `src/api/<domain>Api.ts` | `camelCase.ts` | Thin endpoint functions calling `requestJson` / `postJson` against Gateway paths (`/api/<service>/**`). Returns raw `*Dto` types. |
| **DTOs** | `src/dtos/<domain>.dto.ts` | `<domain>.dto.ts` | Exact backend JSON request/response contracts. Interface names end with `Dto` (e.g., `CourseResponseDto`). |
| **Models** | `src/models/<domain>.ts` | `camelCase.ts` | Clean UI domain types (e.g., `Course`, `AuthSession`). No `Dto` suffix; converts wire formats (like TTL seconds or ISO dates) when needed. |
| **Mappers** | `src/mappers/<domain>Mapper.ts` | `<domain>Mapper.ts` | Pure conversion functions prefixed with `to*` (`toCourse`, `toAuthSession`). |
| **Services** | `src/services/<domain>Service.ts` | `<domain>Service.ts` | Combines `<domain>Api` + `<domain>Mapper` (or browser APIs like `sessionService.ts`). Returns clean domain models. |
| **Mock Data** | `src/data/mock-<domain>.ts` | `kebab-case.ts` | Isolated demo data when backend APIs are not implemented yet. |
| **Stores** | `src/stores/<domain>.ts` | `camelCase.ts`, `use<Domain>Store` | Pinia Composition API setup stores (`defineStore('id', () => { ... })`). Owns reactive state, `pending`, `error`, `errorCode`, `fieldErrors`, and business actions. |
| **Routers** | `src/router/<domain>-router.ts` | `kebab-case.ts` | Domain `RouteRecordRaw[]` registered in `src/router/index.ts`. Use lazy `() => import('../views/...')` for domain routes. |
| **Views** | `src/views/<domain>/<Name>View.vue` | `PascalCase.vue` | Route-level page components coordinating stores, dialogs, and navigation. |
| **Components** | `src/components/<domain>/<Name>.vue` | `PascalCase.vue` | Reusable presentational/dialog components using `defineProps<{ ... }>()` and `defineEmits<{ ... }>()`. |
| **Styles** | `<style scoped>` or `src/styles/<feature>.css` | `kebab-case.css` | Bootstrap 5 CSS is globally loaded in `src/main.ts`. Use `<style scoped>` by default; use `src/styles/*.css` only when multiple views share complex layout styles. |

## 2. Calling Protected Backend APIs

`src/api/httpClient.ts` already supports `accessToken` on `requestJson`:

```ts
export async function requestJson<T>(path: string, options: {
  method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  accessToken?: string
}): Promise<T>
```

When an action in a Pinia store calls a protected endpoint:
1. Obtain `const auth = useAuthStore()`.
2. Call `const valid = await auth.ensureValidSession()` so an expiring/expired access token is refreshed first via `POST /api/auth/refresh`.
3. If `!valid`, abort cleanly (router listener handles `coursehub:auth-session-expired` redirect on protected routes).
4. Pass `auth.accessToken` to the service/API call so `httpClient` sets `Authorization: Bearer <token>`.

## 3. Route Meta Flags (`src/router/index.ts`)

- `meta: { requiresAuth: true }`: Protected route; `router.beforeEach` calls `auth.ensureValidSession()` and redirects to `{ name: 'auth', replace: true }` if invalid.
- `meta: { mockPreview: true }`: Preview-only route with no backend integration; `router.beforeEach` returns `true` immediately without checking session.
- **No meta**: Public route (e.g., `/`, `/auth`). Note that `/auth` redirects authenticated users to `student-overview`.

## 4. TypeScript & ESLint Constraints to Avoid Common Errors

Checked from `frontend/tsconfig.app.json` and `frontend/eslint.config.js`:
- Always write `import type { Foo } from '...'` for types (`verbatimModuleSyntax: true`).
- Never use `enum` or `constructor(private x: number)` (`erasableSyntaxOnly: true`).
- Do not leave unused imports, variables, or event parameters (`noUnusedLocals`, `noUnusedParameters`).
- Follow single quotes, no semicolons, and Vue `flat/essential` rules (e.g., always provide `:key` on `v-for`, multi-word component names where applicable).

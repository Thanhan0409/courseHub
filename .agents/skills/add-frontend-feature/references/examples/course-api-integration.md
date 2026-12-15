# Example: Migrating Teacher Courses from Mock Preview to Live `/api/courses`

This walkthrough shows how to apply `add-frontend-feature` when `backend/courses` exposes real endpoints (e.g., `GET /api/courses/mine`, `POST /api/courses/{id}/submit`).

## 1. Before (Current Mock State)
- `frontend/src/router/teacher-router.ts` sets `meta: { mockPreview: true }`.
- `frontend/src/stores/teacherCourses.ts` initializes `courses` from `src/data/mock-teacher-courses.ts` and mutates status locally.
- No files exist in `src/dtos/`, `src/mappers/`, `src/api/`, or `src/services/` for courses.

## 2. Step-by-Step Migration Plan

1. **Create DTOs (`frontend/src/dtos/course.dto.ts`)**:
   - Match the verified backend JSON contract (e.g., `CourseStatusDto = 'PUBLISHED' | 'PENDING_REVIEW' | 'DRAFT' | 'REJECTED' | 'HIDDEN'`, `CourseResponseDto`, `CreateCourseRequestDto`).
2. **Create Mapper (`frontend/src/mappers/courseMapper.ts`)**:
   - Map backend status codes (`'PUBLISHED'`) to frontend `CourseStatus` (`'Đã xuất bản'`) or update UI badge labels consistently.
   - Map `CourseResponseDto` → `Course` via `toCourse(dto)`.
3. **Create API Client (`frontend/src/api/courseApi.ts`)**:
   - Use `requestJson<CourseResponseDto[]>('/api/courses/mine', { method: 'GET', accessToken })`.
   - Use `requestJson<CourseResponseDto>(`/api/courses/${courseId}/submit`, { method: 'POST', accessToken })`.
4. **Create Service (`frontend/src/services/courseService.ts`)**:
   - Call `courseApi` and transform results via `courseMapper`.
5. **Update Store (`frontend/src/stores/teacherCourses.ts`)**:
   - Add `pending`, `error`, `errorCode`, `fieldErrors`, `clearError()`, and `setError(cause)` mirroring `src/stores/auth.ts`.
   - Add `loadCourses()` that calls `await auth.ensureValidSession()` before `courseService.listMine(auth.accessToken)`.
   - Replace local status mutation in `submitForReview(courseId)` with an async call to `courseService.submitForReview(courseId, auth.accessToken)` and update the store item from the server response.
6. **Update Views & Router**:
   - Call `store.loadCourses()` in `onMounted` inside `TeacherCoursesView.vue` and display loading/error states.
   - In `frontend/src/router/teacher-router.ts`, replace `meta: { mockPreview: true }` with `meta: { requiresAuth: true }`.
   - Remove unused `src/data/mock-teacher-courses.ts` only once no view depends on it.
7. **Verify**:
   - Run `powershell -ExecutionPolicy Bypass -File .agents/skills/add-frontend-feature/scripts/verify-frontend.ps1`.
   - Update `docs/ai-context/frontend-architecture.md` and `docs/ai-context/api-conventions.md` using `sync-ai-context`.

# CourseHub frontend

Vue 3 + TypeScript + Vite, with Vue Router and Pinia. Components use Composition API and `<script setup lang="ts">`.

## Run locally

Use Node.js 22.19+ (Node 22 LTS) and npm. If your Node version manager reports that no version is active, select an installed compatible version first.

```sh
npm install
npm run dev
```

Open the URL printed by Vite. Run commands from the `frontend` directory.

The teacher course-management mock preview is available at `/teacher/courses`; open a course detail at `/teacher/courses/6`. Both routes use local Pinia mock data and bypass session validation, so they do not call the backend. Bootstrap 5 CSS is installed as an npm dependency and imported in `src/main.ts`.

## Checks and production build

```sh
npm run lint
npm run type-check
npm run build
npm run preview
```

`build` checks TypeScript in `.ts` and `.vue` files before generating `dist/`. Use `npm ci` for installation from the committed lockfile in CI.

## Structure

- `src/main.ts`: creates the Vue app and registers Pinia and the router.
- `src/App.vue`: renders the current route.
- `src/router/index.ts`: routes, including a not-found page.
- `src/views/`: page components.
- `src/stores/`: shared state. The counter is a small starter example, not a CourseHub business feature, and resets on reload.
- `src/components/teacher/` and `src/views/teacher/`: teacher course-management UI.
- `src/data/mock-teacher-courses.ts` and `src/stores/teacherCourses.ts`: preview data and local list interactions.
- `src/style.css`: shared styling.

The entry flow is `index.html` → `src/main.ts` → `App.vue` → router → view. The home view uses a Pinia store to demonstrate reactive state. Backend API integration is added when implementing the relevant features.

Use the **Vue (Official)** editor extension for `.vue` files. When deploying, configure the web server to serve `index.html` for frontend routes because the router uses HTML5 history mode.

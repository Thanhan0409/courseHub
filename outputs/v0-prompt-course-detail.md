# v0.dev Prompt — CourseHub Teacher Course Detail

Design **one page only**: the CourseHub Teacher Studio detail view for a single course owned by the signed-in teacher. Do not create or mock the course list page, dashboard home, course editor, or other routes. Use the attached screenshots only as visual references for the CourseHub app shell: left sidebar, top bar, pale gray-blue canvas, white cards, fine borders, rounded corners, restrained indigo accents, and clean typography.

## Product and implementation context

- The actual product frontend uses Vue 3, TypeScript, Vite, Vue Router, and Pinia. Keep the UI structure and interactions straightforward to reproduce with Vue components. Do not migrate the product to React or Next.js. If the v0 environment only generates React, treat the result as a visual prototype and do not claim it is directly compatible with the Vue app.
- This is a frontend prototype with local mock data only. Do not create a backend, API calls, authentication flow, payment integration, or third-party integrations.
- Use Vietnamese for all visible UI text. Format money in VND and dates naturally for Vietnamese users.
- This page shows one course belonging to the signed-in teacher.


## Styling library

- Use **Bootstrap 5** for the responsive grid, spacing, typography, form controls, buttons, cards, tables, badges, dropdown styling, and modal styling.
- Use Bootstrap's CSS classes and design tokens as the visual foundation, then add a small amount of custom CSS only for the CourseHub indigo brand accents and screenshot-specific polish.
- Do not use BootstrapVue, React-Bootstrap, shadcn/ui, or Tailwind CSS. Do not mix multiple UI libraries.
- Keep interactive state and behavior in the app framework (Vue in the real product). Do not rely on jQuery or imperative Bootstrap JavaScript plugins; implement the drawer, dropdowns, tabs, accordions, and dialogs with framework state so they remain accessible and easy to port.
## Shared app shell and reusable elements

Use a reusable shell consistent with the CourseHub Teacher Studio:

- `TeacherLayout` with a fixed desktop sidebar and responsive mobile drawer.
- `TeacherSidebar`: CourseHub logo and “Teacher Studio”; links for Tổng quan, Khóa học (active), Học viên, Buổi học trực tuyến, Phân tích doanh thu; bottom links for Cài đặt and a compact teacher profile card.
- `Topbar`: mobile menu button, breadcrumb context, and page title.
- `StatusBadge`: distinct text and accessible color treatment for Bản nháp, Chờ duyệt, Đã xuất bản, Bị từ chối, and Đã ẩn.
- Reusable course thumbnail, tabs, accordion rows, student table, empty state, and pagination.

Use a consistent outline icon set such as Lucide, readable typography, visible keyboard focus, and clear hover/disabled states. Avoid heavy shadows and loud gradients.

## Page header

- Breadcrumb: “Khóa học / [Tên khóa học]” and a “Quay lại danh sách” link. The link can point to a placeholder route; do not design the list page here.
- Show course status badge and a primary “Chỉnh sửa khóa học” action.
- For Bản nháp or Bị từ chối, also show “Gửi duyệt”. Never show a direct publish action. Submission should use a simple confirmation dialog in the prototype.
- Show a large course thumbnail, course title, category, short description, price, last-updated date, and enrolled-student count.
- When status is Bị từ chối, show a clear review callout with a sample admin reason and a shortcut to edit the course.

## Course detail content

Use three tabs within this page. Keep the selected tab visibly active and make the tab interactions work.

1. **Tổng quan**
   - Full course description and learning objectives.
   - Course price and current status.
   - Counts for sections and lessons, enrolled students, successful paid orders, and gross revenue when applicable.
   - Label revenue as gross revenue; never imply that it has been paid out to the teacher.
   - Do not show ratings or reviews.

2. **Nội dung khóa học**
   - Show course sections and lessons as an accessible accordion outline.
   - Each lesson includes its order, title, content type (video, tài liệu, or quiz), sample duration where relevant, and a “Xem thử” label where enabled.
   - Include a “Chỉnh sửa nội dung” button that opens a lightweight placeholder dialog; do not build the editor.

3. **Học viên**
   - Show enrolled learners in a table with demo name, demo email, enrollment date, learning progress, and access status.
   - Include a search field and reusable pagination.
   - Include an empty state for a course with no enrolled learners.
   - Do not add student ratings or reviews.

## Business rules and scope

Course states are Bản nháp, Chờ duyệt, Đã xuất bản, Bị từ chối, and Đã ẩn. Teachers submit courses for admin review; only approved courses can be public. The teacher cannot publish directly. For rejected courses, show the rejection reason when available. Do not add teacher payouts, in-app live video, course ratings/reviews, or AI Q&A to this page.

## Responsive behavior and finish

- Desktop-first layout with balanced spacing and a clear hierarchy from course title to tabs and content.
- On mobile, collapse the sidebar into a drawer; convert the learner table into readable stacked rows or cards without losing key information.
- Include realistic local mock content, visible hover/focus states, loading skeletons for the main content, and empty states for lessons or learners where appropriate.
- Make the tabs, accordion, learner search, pagination, back link, and confirmation dialog respond in the prototype.
- Keep the page focused on this single course detail view. Make it polished and consistent with the attached visual references and the CourseHub rules above.


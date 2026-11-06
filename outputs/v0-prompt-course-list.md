# v0.dev Prompt — CourseHub Teacher Course List

Design **one page only**: the CourseHub Teacher Studio page for managing the teacher's own courses. Do not create or mock a course detail page, dashboard home, course editor, or other routes. Use the attached screenshots as visual references for the left sidebar, top bar, pale gray-blue canvas, white cards, fine borders, rounded corners, restrained indigo accents, and compact course table. Do not copy the sample names or metrics verbatim.

## Product and implementation context

- The actual product frontend uses Vue 3, TypeScript, Vite, Vue Router, and Pinia. Keep the UI structure and interactions straightforward to reproduce with Vue components. Do not migrate the product to React or Next.js. If the v0 environment only generates React, treat the result as a visual prototype and do not claim it is directly compatible with the Vue app.
- This is a frontend prototype with local mock data only. Do not create a backend, API calls, authentication flow, payment integration, or third-party integrations.
- Use Vietnamese for all visible UI text. Format prices in VND and dates naturally for Vietnamese users.
- Show only courses belonging to the signed-in teacher.


## Styling library

- Use **Bootstrap 5** for the responsive grid, spacing, typography, form controls, buttons, cards, tables, badges, dropdown styling, and modal styling.
- Use Bootstrap's CSS classes and design tokens as the visual foundation, then add a small amount of custom CSS only for the CourseHub indigo brand accents and screenshot-specific polish.
- Do not use BootstrapVue, React-Bootstrap, shadcn/ui, or Tailwind CSS. Do not mix multiple UI libraries.
- Keep interactive state and behavior in the app framework (Vue in the real product). Do not rely on jQuery or imperative Bootstrap JavaScript plugins; implement the drawer, dropdowns, tabs, accordions, and dialogs with framework state so they remain accessible and easy to port.
## Shared app shell and reusable elements

Build the shell for this page from reusable components so it can be reused elsewhere in CourseHub:

- `TeacherLayout` with a fixed desktop sidebar and responsive mobile drawer.
- `TeacherSidebar`: CourseHub logo and “Teacher Studio”; links for Tổng quan, Khóa học (active), Học viên, Buổi học trực tuyến, Phân tích doanh thu; bottom links for Cài đặt and a compact teacher profile card.
- `Topbar`: mobile menu button, section label, page title, and primary action.
- `StatusBadge`: distinct text and accessible color treatment for each course state.
- `CourseThumbnail`: consistent thumbnail or colorful fallback artwork.
- `CourseRowActions`: a three-dot menu with state-appropriate actions.
- `Pagination`: reusable previous/next and page-number controls, result count, and page-size selector.

Use a consistent outline icon set such as Lucide, readable typography, visible keyboard focus, and clear hover/disabled states. Avoid heavy shadows and loud gradients.

## Page content and layout

1. **Top bar:** title “Khóa học của tôi” and a prominent “+ Tạo khóa học mới” button.
2. **Welcome area:** a short greeting such as “Chào buổi sáng, Alex”, a one-line helpful subtitle, and a subtle “Đồng bộ gần đây” timestamp.
3. **Summary cards:** Tổng khóa học, Đã xuất bản, Chờ duyệt, and Tổng lượt ghi danh. Use internally consistent mock numbers. Do not show completion-rate or ratings metrics.
4. **Course library card:** heading “Thư viện khóa học” and a short supporting description. Include a course-name search field, status filter, and sort selector with “Mới cập nhật”, “Cũ nhất”, and “Tên A–Z”.
5. **Course table:** columns Khóa học, Giá, Học viên, Trạng thái, Cập nhật lần cuối, and Thao tác. Each course cell includes a thumbnail, title, and category. Show “Miễn phí” or a VND amount; display student count and last-updated date.
6. Seed at least six realistic mock courses across all five states: Bản nháp, Chờ duyệt, Đã xuất bản, Bị từ chối, and Đã ẩn. Include both free and paid courses, multiple categories, and at least one rejected course with a sample review reason.
7. **Row action menu:** include “Xem chi tiết”, “Chỉnh sửa”, “Gửi duyệt” only for drafts or rejected courses, and “Ẩn khóa học” where appropriate. Do not offer a direct publish action. “Xem chi tiết” may navigate to a placeholder route or show a simple link target; do not design the detail page in this prompt. Use a confirmation dialog for submit/hide actions.
8. **Pagination:** functional against the local mock data, with clear disabled states and text such as “Đang hiển thị 1–5 trên 6 khóa học”.

## Behavior and responsive states

- Search, status filter, sorting, page size, pagination, row menu, and create-course button should respond in the prototype. The create button may open a simple placeholder dialog; do not build the course editor.
- Include an empty search/filter result state with a clear way to reset filters, plus loading skeleton and load-error examples for the library area.
- On tablet and mobile, collapse the sidebar into a drawer and turn the table into readable stacked course cards while retaining each course's key data and actions.
- Keep the page focused on course management. Do not add ratings/reviews, teacher payouts, built-in video calls, AI Q&A, or decorative charts.
- Make the result polished and visually close to the attached references while using Vietnamese labels and the exact CourseHub rules above.


<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { BookOpen, CalendarDays, ChevronDown, CircleHelp, Clock3, DollarSign, FileText, Menu, PlayCircle, Plus, Search, Users } from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import CourseStatusBadge from '../../components/teacher/courses/CourseStatusBadge.vue'
import CoursePagination from '../../components/teacher/courses/CoursePagination.vue'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import type { CourseSection, EnrolledStudent } from '../../models/course'
import '../../styles/teacher-courses.css'

const route = useRoute()
const store = useTeacherCoursesStore()
const sidebarOpen = ref(false)
const activeTab = ref<'overview' | 'content' | 'students'>('overview')
const openSectionId = ref<number | null>(1)
const dialog = ref<'edit' | 'review' | null>(null)
const studentQuery = ref('')
const studentPage = ref(1)
const pageSize = ref(5)
const courseId = computed(() => Number(route.params.courseId))
const course = computed(() => store.getCourse(courseId.value))

const sections: CourseSection[] = [
  { id: 1, title: 'Chương 1 · Nền tảng và tư duy thiết kế', lessons: [
    { id: 1, title: 'Chào mừng đến với khóa học', type: 'Video', duration: '06:20', preview: true },
    { id: 2, title: 'Quy trình thiết kế sản phẩm', type: 'Video', duration: '18:45' },
    { id: 3, title: 'Tài liệu khởi động', type: 'Tài liệu' },
  ] },
  { id: 2, title: 'Chương 2 · Nghiên cứu và khám phá', lessons: [
    { id: 4, title: 'Lập kế hoạch nghiên cứu người dùng', type: 'Video', duration: '22:10' },
    { id: 5, title: 'Tổng hợp insight', type: 'Video', duration: '15:35' },
    { id: 6, title: 'Kiểm tra kiến thức chương 2', type: 'Quiz' },
  ] },
  { id: 3, title: 'Chương 3 · Xây dựng và kiểm thử giải pháp', lessons: [
    { id: 7, title: 'Tạo prototype có thể kiểm thử', type: 'Video', duration: '26:40' },
    { id: 8, title: 'Checklist bàn giao thiết kế', type: 'Tài liệu' },
  ] },
]

const students = ref<EnrolledStudent[]>([
  { id: 1, name: 'Nguyễn Minh Anh', email: 'minhanh@example.com', enrolledAt: '2026-10-29', progress: 82, access: 'Đang học' },
  { id: 2, name: 'Trần Gia Bảo', email: 'giabao@example.com', enrolledAt: '2026-10-27', progress: 100, access: 'Hoàn thành' },
  { id: 3, name: 'Lê Hoàng Yến', email: 'hoangyen@example.com', enrolledAt: '2026-10-24', progress: 46, access: 'Đang học' },
  { id: 4, name: 'Phạm Quốc Huy', email: 'quochuy@example.com', enrolledAt: '2026-10-21', progress: 0, access: 'Chưa bắt đầu' },
  { id: 5, name: 'Võ Khánh Linh', email: 'khanhlinh@example.com', enrolledAt: '2026-10-18', progress: 64, access: 'Đang học' },
  { id: 6, name: 'Đỗ Thanh Tùng', email: 'thanhtung@example.com', enrolledAt: '2026-10-16', progress: 100, access: 'Hoàn thành' },
  { id: 7, name: 'Bùi Ngọc Hà', email: 'ngocha@example.com', enrolledAt: '2026-10-13', progress: 18, access: 'Đang học' },
  { id: 8, name: 'Dương Đức Anh', email: 'ducanh@example.com', enrolledAt: '2026-10-10', progress: 0, access: 'Chưa bắt đầu' },
])

const filteredStudents = computed(() => students.value.filter(student => `${student.name} ${student.email}`.toLocaleLowerCase('vi').includes(studentQuery.value.trim().toLocaleLowerCase('vi'))))
const totalStudentPages = computed(() => Math.max(1, Math.ceil(filteredStudents.value.length / pageSize.value)))
const visibleStudents = computed(() => filteredStudents.value.slice((studentPage.value - 1) * pageSize.value, studentPage.value * pageSize.value))
const grossRevenue = computed(() => (course.value?.price ?? 0) * (course.value?.students ?? 0))

watch(studentQuery, () => { studentPage.value = 1 })

const formatVnd = (value: number) => value === 0 ? 'Miễn phí' : `${value.toLocaleString('vi-VN')} ₫`
const formatDate = (value: string) => new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }).format(new Date(`${value}T00:00:00`))
const lessonIcon = (type: string) => type === 'Video' ? PlayCircle : type === 'Tài liệu' ? FileText : CircleHelp

function submitForReview() {
  if (course.value) store.submitForReview(course.value.id)
  dialog.value = null
}

function updatePageSize(value: number) {
  pageSize.value = value
  studentPage.value = 1
}
</script>

<template>
  <div class="teacher-shell">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <header class="topbar">
        <button class="mobile-menu d-lg-none" aria-label="Mở menu" @click="sidebarOpen = true"><Menu :size="20" /></button>
        <div class="topbar-label"><span>Teacher Studio</span><ChevronDown :size="14" /></div>
        <div class="topbar-actions"><button class="help-button" aria-label="Trợ giúp"><CircleHelp :size="19" /></button><button class="top-avatar" aria-label="Hồ sơ Alex Morgan">AM</button></div>
      </header>

      <div v-if="course" class="content-wrap course-detail-wrap">
        <div class="detail-breadcrumb"><RouterLink :to="{ name: 'teacher-courses-preview' }">Khóa học</RouterLink><span>/</span><span>{{ course.title }}</span></div>
        <div class="detail-heading">
          <div><div class="eyebrow">Chi tiết khóa học</div><h1>{{ course.title }}</h1><p>{{ course.category }}</p></div>
          <div class="detail-actions"><CourseStatusBadge :status="course.status" /><button class="btn ghost-btn" @click="dialog = 'edit'">Chỉnh sửa khóa học</button><button v-if="course.status === 'Bản nháp' || course.status === 'Bị từ chối'" class="btn primary-btn" @click="dialog = 'review'"><Plus :size="16" /> Gửi duyệt</button></div>
        </div>

        <section class="course-hero-card">
          <div class="course-detail-art" :class="course.accent"><BookOpen :size="38" /></div>
          <div class="course-hero-info"><p>Giới thiệu khóa học</p><h2>{{ course.title }}</h2><span>Học theo lộ trình thực tế, có hướng dẫn và tài liệu để bạn áp dụng ngay vào dự án của mình.</span></div>
          <div class="course-hero-meta"><div><span>Giá khóa học</span><strong>{{ formatVnd(course.price) }}</strong></div><div><span>Học viên</span><strong>{{ course.students.toLocaleString('vi-VN') }}</strong></div><div><span>Cập nhật</span><strong>{{ formatDate(course.updatedAt) }}</strong></div></div>
        </section>

        <div v-if="course.status === 'Bị từ chối' && course.review" class="review-callout"><strong>Cần cập nhật trước khi gửi duyệt lại</strong><p>{{ course.review }}</p><button class="btn ghost-btn" @click="dialog = 'edit'">Chỉnh sửa khóa học</button></div>

        <nav class="detail-tabs" aria-label="Nội dung chi tiết khóa học">
          <button :class="{ active: activeTab === 'overview' }" @click="activeTab = 'overview'">Tổng quan</button>
          <button :class="{ active: activeTab === 'content' }" @click="activeTab = 'content'">Nội dung khóa học</button>
          <button :class="{ active: activeTab === 'students' }" @click="activeTab = 'students'">Học viên <span>{{ course.students }}</span></button>
        </nav>

        <section v-if="activeTab === 'overview'" class="detail-content-grid">
          <article class="detail-panel"><h2>Về khóa học</h2><p>Khóa học cung cấp kiến thức nền tảng cùng quy trình thực hành từng bước. Học viên sẽ xây dựng kỹ năng qua bài giảng, tài liệu và các bài kiểm tra ngắn.</p><h3>Bạn sẽ học được</h3><ul class="objective-list"><li>Nắm được các nguyên tắc và quy trình cốt lõi.</li><li>Thực hành qua ví dụ và bài tập theo từng chương.</li><li>Áp dụng kiến thức vào một dự án hoàn chỉnh.</li></ul></article>
          <article class="detail-panel detail-stats-panel"><h2>Thông tin khóa học</h2><div><span><BookOpen :size="16" /> Nội dung</span><strong>{{ sections.length }} chương · {{ sections.reduce((sum, section) => sum + section.lessons.length, 0) }} bài học</strong></div><div><span><Users :size="16" /> Lượt ghi danh</span><strong>{{ course.students.toLocaleString('vi-VN') }}</strong></div><div><span><DollarSign :size="16" /> Doanh thu gộp (demo)</span><strong>{{ formatVnd(grossRevenue) }}</strong></div><div><span><CalendarDays :size="16" /> Cập nhật lần cuối</span><strong>{{ formatDate(course.updatedAt) }}</strong></div><p>Doanh thu trên đây là số liệu demo, không phải khoản tiền đã được chi trả.</p></article>
        </section>

        <section v-else-if="activeTab === 'content'" class="detail-panel outline-panel">
          <div class="panel-heading"><div><h2>Nội dung khóa học</h2><p>{{ sections.length }} chương · {{ sections.reduce((sum, section) => sum + section.lessons.length, 0) }} bài học</p></div><button class="btn ghost-btn" @click="dialog = 'edit'">Chỉnh sửa nội dung</button></div>
          <div class="course-outline">
            <article v-for="section in sections" :key="section.id" class="outline-section">
              <button class="outline-section-trigger" :aria-expanded="openSectionId === section.id" @click="openSectionId = openSectionId === section.id ? null : section.id"><span><strong>{{ section.title }}</strong><small>{{ section.lessons.length }} bài học</small></span><ChevronDown :size="17" /></button>
              <div v-if="openSectionId === section.id" class="outline-lessons"><div v-for="lesson in section.lessons" :key="lesson.id" class="outline-lesson"><component :is="lessonIcon(lesson.type)" :size="16" /><span>{{ lesson.title }}<small v-if="lesson.preview" class="preview-label">Xem thử</small></span><em>{{ lesson.type }}</em><small v-if="lesson.duration" class="lesson-duration"><Clock3 :size="13" />{{ lesson.duration }}</small></div></div>
            </article>
          </div>
        </section>

        <section v-else class="detail-panel student-panel">
          <div class="panel-heading"><div><h2>Học viên đã ghi danh</h2><p>{{ filteredStudents.length.toLocaleString('vi-VN') }} học viên trong danh sách demo</p></div><label class="search-box student-search"><Search :size="17" /><input v-model="studentQuery" aria-label="Tìm học viên" placeholder="Tìm theo tên hoặc email..." /></label></div>
          <div v-if="visibleStudents.length" class="table-wrap"><table class="course-table student-table"><thead><tr><th>Học viên</th><th>Ngày ghi danh</th><th>Tiến độ</th><th>Trạng thái truy cập</th></tr></thead><tbody><tr v-for="student in visibleStudents" :key="student.id"><td><div class="student-name"><strong>{{ student.name }}</strong><span>{{ student.email }}</span></div></td><td>{{ formatDate(student.enrolledAt) }}</td><td><div class="progress-cell"><div class="progress-track"><span :style="{ width: `${student.progress}%` }" /></div><strong>{{ student.progress }}%</strong></div></td><td><span class="access-badge" :class="student.access === 'Hoàn thành' ? 'complete' : student.access === 'Đang học' ? 'learning' : 'not-started'">{{ student.access }}</span></td></tr></tbody></table></div>
          <div v-else class="empty-state"><Users :size="25" /><h3>Không tìm thấy học viên</h3><p>Thử tìm theo tên hoặc email khác.</p></div>
          <CoursePagination v-if="filteredStudents.length" :page="studentPage" :page-size="pageSize" :total="filteredStudents.length" :total-pages="totalStudentPages" item-label="học viên" @update:page="studentPage = $event" @update:page-size="updatePageSize" />
        </section>
      </div>

      <div v-else class="content-wrap"><div class="detail-not-found"><h1>Không tìm thấy khóa học</h1><p>Khóa học này không nằm trong dữ liệu demo hiện tại.</p><RouterLink :to="{ name: 'teacher-courses-preview' }" class="btn primary-btn">Quay lại danh sách</RouterLink></div></div>
    </main>

    <div v-if="dialog" class="dialog-backdrop" role="presentation" @mousedown.self="dialog = null"><div class="dialog-card" role="dialog" aria-modal="true" aria-labelledby="detail-dialog-title"><div class="dialog-icon"><component :is="dialog === 'review' ? Plus : BookOpen" :size="20" /></div><h2 id="detail-dialog-title">{{ dialog === 'review' ? 'Gửi khóa học để kiểm duyệt?' : 'Chỉnh sửa khóa học' }}</h2><p>{{ dialog === 'review' ? 'Admin sẽ xem xét nội dung trước khi khóa học được công khai.' : 'Biểu mẫu chỉnh sửa sẽ được bổ sung. Bạn có thể xem cấu trúc và thông tin khóa học trong bản preview này.' }}</p><div class="dialog-actions"><button class="btn ghost-btn" @click="dialog = null">{{ dialog === 'review' ? 'Hủy' : 'Đóng' }}</button><button v-if="dialog === 'review'" class="btn primary-btn" @click="submitForReview">Gửi duyệt</button></div></div></div>
  </div>
</template>

<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { BookOpen, CheckCircle2, ChevronDown, CircleHelp, Eye, Filter, Menu, MoreHorizontal, Pencil, Plus, Search, SlidersHorizontal, XCircle } from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import CourseStatusBadge from '../../components/teacher/courses/CourseStatusBadge.vue'
import CoursesSummary from '../../components/teacher/courses/CoursesSummary.vue'
import CoursePagination from '../../components/teacher/courses/CoursePagination.vue'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import type { Course, CourseStatus } from '../../models/course'
import '../../styles/teacher-courses.css'

const store = useTeacherCoursesStore()
const router = useRouter()
const sidebarOpen = ref(false)
const dialog = ref<'create' | 'confirm' | 'details' | null>(null)
const dialogCourse = ref<Course | null>(null)
const statuses: CourseStatus[] = ['Đã xuất bản', 'Chờ duyệt', 'Bản nháp', 'Bị từ chối', 'Đã ẩn']
const sorts = ['Mới cập nhật', 'Cũ nhất', 'Tên A–Z'] as const
const dialogMessage = computed(() => {
  if (!dialogCourse.value) return ''
  if (dialogCourse.value.status === 'Đã xuất bản') return `Bạn muốn ẩn khóa học “${dialogCourse.value.title}”?`
  if (dialogCourse.value.status !== 'Bản nháp' && dialogCourse.value.status !== 'Bị từ chối') return ''
  return `Gửi khóa học “${dialogCourse.value.title}” để admin kiểm duyệt?`
})

const formatVnd = (value: number) => value === 0 ? 'Miễn phí' : `${value.toLocaleString('vi-VN')} ₫`
const formatDate = (value: string) => new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }).format(new Date(`${value}T00:00:00`))

function askForConfirmation(course: Course) {
  dialogCourse.value = course
  dialog.value = 'confirm'
  store.openMenuId = null
}

function confirmAction() {
  if (dialogCourse.value?.status === 'Đã xuất bản') store.hideCourse(dialogCourse.value.id)
  else if (dialogCourse.value) store.submitForReview(dialogCourse.value.id)
  dialog.value = null
  dialogCourse.value = null
}

function updatePageSize(value: number) {
  store.pageSize = value
  store.resetPage()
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

      <div class="content-wrap">
        <div class="page-heading">
          <div><div class="eyebrow">Quản lý nội dung</div><h1>Khóa học của tôi</h1></div>
          <button class="btn primary-btn" @click="dialog = 'create'"><Plus :size="17" /> Tạo khóa học mới</button>
        </div>
        <div class="welcome-row">
          <div><h2>Chào buổi sáng, Alex</h2><p>Tiếp tục phát triển những khóa học tuyệt vời của bạn.</p></div>
          <div class="sync-note"><CheckCircle2 :size="15" /> Đồng bộ gần đây · 2 phút trước</div>
        </div>

        <CoursesSummary :summary="store.summary" />

        <section class="library-card" aria-labelledby="library-title">
          <div class="library-header">
            <div><h2 id="library-title">Thư viện khóa học</h2><p>Quản lý, chỉnh sửa và theo dõi các khóa học của bạn.</p></div>
            <button class="icon-button" aria-label="Bộ lọc nâng cao"><SlidersHorizontal :size="18" /></button>
          </div>
          <div class="filters">
            <label class="search-box"><Search :size="17" /><input v-model="store.query" aria-label="Tìm kiếm khóa học" placeholder="Tìm kiếm khóa học..." @input="store.resetPage" /></label>
            <label class="select-box"><Filter :size="16" /><select v-model="store.status" aria-label="Lọc theo trạng thái" @change="store.resetPage"><option>Tất cả trạng thái</option><option v-for="item in statuses" :key="item">{{ item }}</option></select></label>
            <label class="sort-box"><span>Sắp xếp:</span><select v-model="store.sort" aria-label="Sắp xếp khóa học" @change="store.resetPage"><option v-for="item in sorts" :key="item">{{ item }}</option></select><ChevronDown :size="14" /></label>
          </div>

          <div class="table-wrap">
            <table v-if="store.visible.length" class="course-table">
              <thead><tr><th>Khóa học</th><th>Giá</th><th>Học viên</th><th>Trạng thái</th><th>Cập nhật lần cuối</th><th><span class="visually-hidden">Thao tác</span></th></tr></thead>
              <tbody>
                <tr v-for="course in store.visible" :key="course.id">
                  <td><div class="course-cell"><div class="course-thumb" :class="course.accent"><BookOpen :size="19" /></div><div><strong>{{ course.title }}</strong><span>{{ course.category }}</span></div></div></td>
                  <td>{{ formatVnd(course.price) }}</td><td>{{ course.students.toLocaleString('vi-VN') }}</td>
                  <td><CourseStatusBadge :status="course.status" /><small v-if="course.review" class="review-note"><XCircle :size="12" /> {{ course.review }}</small></td>
                  <td class="updated-cell">{{ formatDate(course.updatedAt) }}</td>
                  <td><div class="row-menu">
                    <button class="row-menu-trigger" :aria-label="`Tác vụ cho ${course.title}`" :aria-expanded="store.openMenuId === course.id" @click="store.openMenuId = store.openMenuId === course.id ? null : course.id"><MoreHorizontal :size="18" /></button>
                    <div v-if="store.openMenuId === course.id" class="row-menu-popover">
                      <button @click="router.push({ name: 'teacher-course-detail-preview', params: { courseId: course.id } }); store.openMenuId = null"><Eye :size="14" /> Xem chi tiết</button>
                      <button @click="dialogCourse = course; dialog = 'details'; store.openMenuId = null"><Pencil :size="14" /> Chỉnh sửa</button>
                      <button v-if="course.status === 'Bản nháp' || course.status === 'Bị từ chối'" @click="askForConfirmation(course)"><CheckCircle2 :size="14" /> Gửi duyệt</button>
                      <button v-if="course.status === 'Đã xuất bản'" @click="askForConfirmation(course)"><Eye :size="14" /> Ẩn khóa học</button>
                    </div>
                  </div></td>
                </tr>
              </tbody>
            </table>
            <div v-else class="empty-state"><Search :size="25" /><h3>Không tìm thấy khóa học</h3><p>Thử thay đổi từ khóa hoặc bộ lọc để xem thêm kết quả.</p><button class="btn ghost-btn" @click="store.resetFilters">Xóa bộ lọc</button></div>
          </div>

          <CoursePagination
            :page="store.page"
            :page-size="store.pageSize"
            :total="store.filtered.length"
            :total-pages="store.totalPages"
            @update:page="store.page = $event"
            @update:page-size="updatePageSize"
          />
        </section>
      </div>
    </main>

    <div v-if="dialog" class="dialog-backdrop" role="presentation" @mousedown.self="dialog = null">
      <div class="dialog-card" role="dialog" aria-modal="true" :aria-labelledby="'dialog-title'">
        <div class="dialog-icon"><component :is="dialog === 'create' ? Plus : Eye" :size="20" /></div>
        <h2 id="dialog-title">{{ dialog === 'create' ? 'Tạo khóa học mới' : dialog === 'confirm' ? 'Xác nhận thao tác' : 'Thông tin khóa học' }}</h2>
        <p v-if="dialog === 'create'">Trang tạo khóa học sẽ sớm có mặt trong phiên bản tiếp theo.</p>
        <p v-else-if="dialog === 'confirm'">{{ dialogMessage }}</p>
        <p v-else>{{ dialogCourse?.title }} · {{ dialogCourse?.category }}. Trang chi tiết/chỉnh sửa sẽ được bổ sung sau.</p>
        <p v-if="dialog === 'confirm' && dialogCourse?.review" class="dialog-review">Lý do từ chối trước đó: {{ dialogCourse.review }}</p>
        <div class="dialog-actions"><button class="btn ghost-btn" @click="dialog = null">{{ dialog === 'confirm' ? 'Hủy' : 'Đóng' }}</button><button v-if="dialog === 'confirm'" class="btn primary-btn" @click="confirmAction">Xác nhận</button></div>
      </div>
    </div>
  </div>
</template>

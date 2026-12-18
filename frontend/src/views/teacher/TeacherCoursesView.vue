<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { RouterLink, useRouter } from 'vue-router'
import {
  AlertCircle,
  AlertTriangle,
  ArrowUpDown,
  BookOpen,
  Check,
  CheckCircle2,
  ChevronDown,
  Eye,
  EyeOff,
  Filter,
  MoreHorizontal,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  XCircle,
} from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import TeacherTopbar from '../../components/teacher/TeacherTopbar.vue'
import CourseStatusBadge from '../../components/teacher/courses/CourseStatusBadge.vue'
import CoursesSummary from '../../components/teacher/courses/CoursesSummary.vue'
import CoursePagination from '../../components/teacher/courses/CoursePagination.vue'
import CourseFormDialog from '../../components/teacher/courses/CourseFormDialog.vue'
import { useAuthStore } from '../../stores/auth'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import { useTeacherChaptersStore } from '../../stores/teacherChapters'
import type { Course, CourseFormInput, CourseSort, CourseStatusFilter } from '../../models/course'
import '../../styles/teacher-courses.css'

type ConfirmActionKind = 'submit' | 'hide' | 'unhide' | 'delete'

const MIN_LESSONS_FOR_REVIEW = 2

const auth = useAuthStore()
const store = useTeacherCoursesStore()
const chaptersStore = useTeacherChaptersStore()
const router = useRouter()
const sidebarOpen = ref(false)
const formDialogOpen = ref(false)
const editingCourse = ref<Course | null>(null)
const confirmActionKind = ref<ConfirmActionKind | null>(null)
const confirmCourse = ref<Course | null>(null)
const reviewBlockedCourse = ref<Course | null>(null)

const floatingMenuCourse = ref<Course | null>(null)
const floatingMenuStyle = ref<{ top: string; left: string }>({ top: '0px', left: '0px' })
const floatingMenuRef = ref<HTMLElement | null>(null)
const openFilterDropdown = ref<'status' | 'sort' | null>(null)
const statusDropdownRef = ref<HTMLElement | null>(null)
const sortDropdownRef = ref<HTMLElement | null>(null)

const statusOptions: CourseStatusFilter[] = [
  'Tất cả trạng thái',
  'Đã xuất bản',
  'Chờ duyệt',
  'Bản nháp',
  'Bị từ chối',
  'Đã ẩn',
]
const sorts: CourseSort[] = ['Mới cập nhật', 'Cũ nhất', 'Tên A–Z']

let searchTimer: ReturnType<typeof setTimeout> | undefined

const teacherFirstName = computed(() => auth.account?.firstName || 'giảng viên')

const hasActiveFilters = computed(
  () => Boolean(store.query.trim()) || store.status !== 'Tất cả trạng thái',
)

const confirmTitle = computed(() => {
  if (confirmActionKind.value === 'submit') return 'Gửi khóa học kiểm duyệt?'
  if (confirmActionKind.value === 'hide') return 'Ẩn khóa học?'
  if (confirmActionKind.value === 'unhide') return 'Hiển thị lại khóa học?'
  if (confirmActionKind.value === 'delete') return 'Xóa bản nháp khóa học?'
  return ''
})

const confirmMessage = computed(() => {
  const title = confirmCourse.value?.title ?? ''
  if (confirmActionKind.value === 'submit') {
    return `Gửi khóa học “${title}” để admin kiểm duyệt? Trong khi chờ duyệt, bạn không thể chỉnh sửa khóa học.`
  }
  if (confirmActionKind.value === 'hide') {
    return `Bạn muốn ẩn khóa học “${title}”? Khóa học sẽ tạm ngừng hiển thị công khai.`
  }
  if (confirmActionKind.value === 'unhide') {
    return `Hiển thị lại khóa học “${title}” ở trạng thái Đã xuất bản?`
  }
  if (confirmActionKind.value === 'delete') {
    return `Xóa vĩnh viễn bản nháp “${title}”? Thao tác này không thể hoàn tác.`
  }
  return ''
})

const confirmButtonLabel = computed(() => {
  if (store.submitting) return 'Đang xử lý...'
  if (confirmActionKind.value === 'submit') return 'Gửi duyệt'
  if (confirmActionKind.value === 'hide') return 'Ẩn khóa học'
  if (confirmActionKind.value === 'unhide') return 'Hiện lại'
  if (confirmActionKind.value === 'delete') return 'Xóa khóa học'
  return 'Xác nhận'
})

const formatVnd = (value: number) => (value === 0 ? 'Miễn phí' : `${value.toLocaleString('vi-VN')} ₫`)
const formatDate = (value: string) => {
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return '—'
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(parsed)
}

function closeFloatingMenu() {
  floatingMenuCourse.value = null
  store.openMenuId = null
}

function toggleRowMenu(course: Course, event: MouseEvent) {
  if (floatingMenuCourse.value?.id === course.id) {
    closeFloatingMenu()
    return
  }

  const trigger = event.currentTarget as HTMLElement | null
  if (!trigger) return

  const rect = trigger.getBoundingClientRect()
  const menuWidth = 190
  const estimatedHeight = 220
  const viewportPadding = 12

  const openUpward = rect.bottom + estimatedHeight + viewportPadding > window.innerHeight
  const top = openUpward
    ? Math.max(viewportPadding, rect.top - estimatedHeight)
    : rect.bottom + 6
  const left = Math.max(
    viewportPadding,
    Math.min(rect.right - menuWidth, window.innerWidth - menuWidth - viewportPadding),
  )

  floatingMenuStyle.value = { top: `${top}px`, left: `${left}px` }
  floatingMenuCourse.value = course
  store.openMenuId = course.id
}

function handleDocumentClick(event: MouseEvent) {
  const target = event.target as HTMLElement | null
  if (!target) return

  if (floatingMenuCourse.value) {
    const insideFloatingMenu = floatingMenuRef.value?.contains(target)
    if (!insideFloatingMenu && !target.closest('.row-menu-trigger')) {
      closeFloatingMenu()
    }
  }

  if (openFilterDropdown.value === 'status' && !statusDropdownRef.value?.contains(target)) {
    openFilterDropdown.value = null
  }
  if (openFilterDropdown.value === 'sort' && !sortDropdownRef.value?.contains(target)) {
    openFilterDropdown.value = null
  }
}

function handleKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape') {
    closeFloatingMenu()
    openFilterDropdown.value = null
    reviewBlockedCourse.value = null
  }
}

function selectStatus(nextStatus: CourseStatusFilter) {
  openFilterDropdown.value = null
  if (store.status === nextStatus) return
  store.status = nextStatus
  handleFilterChange()
}

function selectSort(nextSort: CourseSort) {
  openFilterDropdown.value = null
  if (store.sort === nextSort) return
  store.sort = nextSort
  handleFilterChange()
}

onMounted(() => {
  void store.loadCategories()
  void store.loadCourses()
  document.addEventListener('mousedown', handleDocumentClick)
  document.addEventListener('keydown', handleKeydown)
  window.addEventListener('scroll', closeFloatingMenu, true)
  window.addEventListener('resize', closeFloatingMenu)
})

onBeforeUnmount(() => {
  if (searchTimer) clearTimeout(searchTimer)
  document.removeEventListener('mousedown', handleDocumentClick)
  document.removeEventListener('keydown', handleKeydown)
  window.removeEventListener('scroll', closeFloatingMenu, true)
  window.removeEventListener('resize', closeFloatingMenu)
})

function handleSearchInput() {
  if (searchTimer) clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    store.resetPage()
    void store.loadCourses()
  }, 300)
}

function handleFilterChange() {
  store.resetPage()
  void store.loadCourses()
}

function handleResetFilters() {
  if (searchTimer) clearTimeout(searchTimer)
  store.resetFilters()
  void store.loadCourses()
}

function handlePageChange(nextPage: number) {
  store.page = nextPage
  void store.loadCourses()
}

function handlePageSizeChange(nextSize: number) {
  store.pageSize = nextSize
  store.resetPage()
  void store.loadCourses()
}

function openCreateDialog() {
  closeFloatingMenu()
  store.clearError()
  editingCourse.value = null
  formDialogOpen.value = true
  if (!store.categories.length) {
    void store.loadCategories()
  }
}

function openEditDialog(course: Course) {
  closeFloatingMenu()
  store.clearError()
  editingCourse.value = course
  formDialogOpen.value = true
  if (!store.categories.length) {
    void store.loadCategories()
  }
}

function closeFormDialog() {
  if (store.submitting) return
  formDialogOpen.value = false
  editingCourse.value = null
  store.clearError()
}

async function handleFormSubmit(input: CourseFormInput) {
  const result = editingCourse.value
    ? await store.updateCourse(editingCourse.value.id, input)
    : await store.createCourse(input)

  if (result) {
    formDialogOpen.value = false
    editingCourse.value = null
  }
}

function askForConfirmation(course: Course, kind: ConfirmActionKind) {
  closeFloatingMenu()
  store.clearError()

  if (kind === 'submit') {
    const lessonCount = chaptersStore.getLessonCount(course.id)
    if (lessonCount < MIN_LESSONS_FOR_REVIEW) {
      reviewBlockedCourse.value = course
      return
    }
  }

  confirmCourse.value = course
  confirmActionKind.value = kind
}

function closeConfirmDialog() {
  if (store.submitting) return
  confirmActionKind.value = null
  confirmCourse.value = null
  store.clearError()
}

async function executeConfirmedAction() {
  if (!confirmCourse.value || !confirmActionKind.value) return
  const courseId = confirmCourse.value.id

  let succeeded = false
  if (confirmActionKind.value === 'submit') {
    succeeded = Boolean(await store.submitForReview(courseId))
  } else if (confirmActionKind.value === 'hide') {
    succeeded = Boolean(await store.hideCourse(courseId))
  } else if (confirmActionKind.value === 'unhide') {
    succeeded = Boolean(await store.unhideCourse(courseId))
  } else if (confirmActionKind.value === 'delete') {
    succeeded = await store.deleteCourse(courseId)
  }

  if (succeeded) {
    confirmActionKind.value = null
    confirmCourse.value = null
  }
}

async function openCourseDetail(courseId: number, openContentTab = false) {
  closeFloatingMenu()
  reviewBlockedCourse.value = null
  await router.push({
    name: 'teacher-course-detail',
    params: { courseId },
    ...(openContentTab ? { query: { tab: 'content' } } : {}),
  })
}
</script>

<template>
  <div class="teacher-shell">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <TeacherTopbar @open-sidebar="sidebarOpen = true" />

      <div class="content-wrap">
        <section class="studio-hero">
          <div class="studio-hero-copy">
            <div class="eyebrow">Quản lý nội dung giảng dạy</div>
            <h1>Khóa học của tôi</h1>
            <p>Xin chào, <strong>{{ teacherFirstName }}</strong>! Xây dựng, chỉnh sửa và theo dõi tiến độ xuất bản các khóa học của bạn.</p>
          </div>
          <div class="studio-hero-actions">
            <button class="btn hero-cta-btn" type="button" @click="openCreateDialog">
              <Plus :size="18" /> Tạo khóa học mới
            </button>
          </div>
        </section>

        <CoursesSummary :summary="store.summary" />

        <div v-if="store.error && !formDialogOpen && !confirmActionKind" class="status-banner" role="alert">
          <div><AlertCircle :size="17" /> <span>{{ store.error }}</span></div>
          <button class="btn ghost-btn" type="button" @click="store.loadCourses()">Thử lại</button>
        </div>

        <section class="library-card" aria-labelledby="library-title">
          <div class="library-header">
            <div>
              <h2 id="library-title">Thư viện khóa học</h2>
              <p>Quản lý thông tin, học phí, danh mục và trạng thái kiểm duyệt của từng khóa học.</p>
            </div>
          </div>

          <div class="filters">
            <label class="search-box">
              <Search :size="17" />
              <input
                v-model="store.query"
                aria-label="Tìm kiếm khóa học"
                placeholder="Tìm kiếm theo tên hoặc mô tả..."
                @input="handleSearchInput"
              />
            </label>

            <div ref="statusDropdownRef" class="custom-dropdown">
              <button
                type="button"
                class="custom-dropdown-trigger"
                :class="{ open: openFilterDropdown === 'status' }"
                aria-haspopup="listbox"
                :aria-expanded="openFilterDropdown === 'status'"
                @click="openFilterDropdown = openFilterDropdown === 'status' ? null : 'status'"
              >
                <Filter :size="15" />
                <span class="dropdown-value">{{ store.status }}</span>
                <ChevronDown :size="15" class="dropdown-caret" />
              </button>
              <div v-if="openFilterDropdown === 'status'" class="custom-dropdown-menu" role="listbox">
                <button
                  v-for="item in statusOptions"
                  :key="item"
                  type="button"
                  role="option"
                  :aria-selected="store.status === item"
                  :class="{ selected: store.status === item }"
                  @click="selectStatus(item)"
                >
                  <span>{{ item }}</span>
                  <Check v-if="store.status === item" :size="15" />
                </button>
              </div>
            </div>

            <div ref="sortDropdownRef" class="custom-dropdown sort-dropdown">
              <button
                type="button"
                class="custom-dropdown-trigger"
                :class="{ open: openFilterDropdown === 'sort' }"
                aria-haspopup="listbox"
                :aria-expanded="openFilterDropdown === 'sort'"
                @click="openFilterDropdown = openFilterDropdown === 'sort' ? null : 'sort'"
              >
                <ArrowUpDown :size="15" />
                <span class="dropdown-prefix">Sắp xếp:</span>
                <span class="dropdown-value">{{ store.sort }}</span>
                <ChevronDown :size="15" class="dropdown-caret" />
              </button>
              <div v-if="openFilterDropdown === 'sort'" class="custom-dropdown-menu align-right" role="listbox">
                <button
                  v-for="item in sorts"
                  :key="item"
                  type="button"
                  role="option"
                  :aria-selected="store.sort === item"
                  :class="{ selected: store.sort === item }"
                  @click="selectSort(item)"
                >
                  <span>{{ item }}</span>
                  <Check v-if="store.sort === item" :size="15" />
                </button>
              </div>
            </div>
          </div>

          <div class="table-wrap">
            <div v-if="store.loadingList && !store.courses.length" class="empty-state">
              <RefreshCw :size="26" class="spinning" />
              <h3>Đang tải khóa học...</h3>
              <p>Hệ thống đang lấy danh sách khóa học của bạn từ máy chủ.</p>
            </div>

            <table v-else-if="store.courses.length" class="course-table">
              <thead>
                <tr>
                  <th>Khóa học</th>
                  <th>Học phí</th>
                  <th>Ngày tạo</th>
                  <th>Trạng thái</th>
                  <th>Cập nhật lần cuối</th>
                  <th><span class="visually-hidden">Thao tác</span></th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="course in store.courses" :key="course.id">
                  <td>
                    <div class="course-cell">
                      <img
                        v-if="course.thumbnail?.sourceUrl"
                        :src="course.thumbnail.sourceUrl"
                        :alt="course.title"
                        class="course-thumb-img"
                      />
                      <div v-else class="course-thumb" :class="course.accent"><BookOpen :size="20" /></div>
                      <div>
                        <RouterLink
                          :to="{ name: 'teacher-course-detail', params: { courseId: course.id } }"
                          class="course-title-link"
                        >
                          {{ course.title }}
                        </RouterLink>
                        <span class="course-cell-cats">{{ course.category }}</span>
                      </div>
                    </div>
                  </td>
                  <td class="course-price-cell">{{ formatVnd(course.price) }}</td>
                  <td class="updated-cell">{{ formatDate(course.createdAt) }}</td>
                  <td>
                    <CourseStatusBadge :status="course.status" />
                    <small v-if="course.statusCode === 'REJECTED' && course.review" class="review-note">
                      <XCircle :size="13" /> {{ course.review }}
                    </small>
                  </td>
                  <td class="updated-cell">{{ formatDate(course.updatedAt) }}</td>
                  <td>
                    <div class="row-menu">
                      <button
                        class="row-menu-trigger"
                        type="button"
                        :aria-label="`Tác vụ cho ${course.title}`"
                        :aria-expanded="floatingMenuCourse?.id === course.id"
                        @click.stop="toggleRowMenu(course, $event)"
                      >
                        <MoreHorizontal :size="18" />
                      </button>
                    </div>
                  </td>
                </tr>
              </tbody>
            </table>

            <div v-else-if="hasActiveFilters" class="empty-state">
              <Search :size="28" />
              <h3>Không tìm thấy khóa học phù hợp</h3>
              <p>Thử thay đổi từ khóa hoặc đặt lại bộ lọc để xem toàn bộ khóa học của bạn.</p>
              <button class="btn ghost-btn" type="button" @click="handleResetFilters">Xóa bộ lọc</button>
            </div>

            <div v-else class="empty-state">
              <BookOpen :size="30" />
              <h3>Bạn chưa có khóa học nào</h3>
              <p>Hãy bắt đầu tạo khóa học đầu tiên để chia sẻ kiến thức của bạn với cộng đồng CourseHub.</p>
              <button class="btn primary-btn" type="button" @click="openCreateDialog">
                <Plus :size="16" /> Tạo khóa học đầu tiên
              </button>
            </div>
          </div>

          <CoursePagination
            :page="store.page"
            :page-size="store.pageSize"
            :total="store.totalItems"
            :total-pages="store.totalPages"
            @update:page="handlePageChange"
            @update:page-size="handlePageSizeChange"
          />
        </section>
      </div>
    </main>

    <Teleport to="body">
      <div
        v-if="floatingMenuCourse"
        ref="floatingMenuRef"
        class="floating-row-menu"
        :style="floatingMenuStyle"
        role="menu"
      >
        <button type="button" role="menuitem" @click="openCourseDetail(floatingMenuCourse.id)">
          <Eye :size="15" /> Xem chi tiết
        </button>
        <button
          v-if="floatingMenuCourse.statusCode !== 'PENDING'"
          type="button"
          role="menuitem"
          @click="openEditDialog(floatingMenuCourse)"
        >
          <Pencil :size="15" /> Chỉnh sửa
        </button>
        <button
          v-if="floatingMenuCourse.statusCode === 'DRAFT' || floatingMenuCourse.statusCode === 'REJECTED'"
          type="button"
          role="menuitem"
          @click="askForConfirmation(floatingMenuCourse, 'submit')"
        >
          <CheckCircle2 :size="15" /> Gửi duyệt
        </button>
        <button
          v-if="floatingMenuCourse.statusCode === 'PUBLISHED'"
          type="button"
          role="menuitem"
          @click="askForConfirmation(floatingMenuCourse, 'hide')"
        >
          <EyeOff :size="15" /> Ẩn khóa học
        </button>
        <button
          v-if="floatingMenuCourse.statusCode === 'HIDDEN'"
          type="button"
          role="menuitem"
          @click="askForConfirmation(floatingMenuCourse, 'unhide')"
        >
          <Eye :size="15" /> Hiện lại
        </button>
        <button
          v-if="floatingMenuCourse.statusCode === 'DRAFT'"
          type="button"
          role="menuitem"
          class="danger-action"
          @click="askForConfirmation(floatingMenuCourse, 'delete')"
        >
          <Trash2 :size="15" /> Xóa bản nháp
        </button>
      </div>
    </Teleport>

    <CourseFormDialog
      :open="formDialogOpen"
      :course="editingCourse"
      :categories="store.categories"
      :loading-categories="store.loadingCategories"
      :submitting="store.submitting"
      :error="store.error"
      :field-errors="store.fieldErrors"
      @close="closeFormDialog"
      @submit="handleFormSubmit"
    />

    <div
      v-if="reviewBlockedCourse"
      class="dialog-backdrop"
      role="presentation"
      @mousedown.self="reviewBlockedCourse = null"
    >
      <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="review-blocked-title">
        <div class="dialog-icon warning">
          <AlertTriangle :size="22" />
        </div>
        <h2 id="review-blocked-title">Chưa đủ điều kiện gửi phê duyệt</h2>
        <p>
          Khóa học <strong>“{{ reviewBlockedCourse.title }}”</strong> hiện chưa thể gửi quản trị viên kiểm duyệt.
        </p>
        <div class="dialog-warning-box">
          <strong>Yêu cầu bắt buộc: Tối thiểu {{ MIN_LESSONS_FOR_REVIEW }} bài học</strong>
          Hiện khóa học có
          <strong>{{ chaptersStore.getLessonCount(reviewBlockedCourse.id) }} / {{ MIN_LESSONS_FOR_REVIEW }} bài học</strong>.
          Vui lòng tạo đủ ít nhất {{ MIN_LESSONS_FOR_REVIEW }} bài học trong mục <em>Nội dung khóa học</em> trước khi gửi duyệt.
        </div>
        <div class="dialog-actions">
          <button class="btn ghost-btn" type="button" @click="reviewBlockedCourse = null">Đóng</button>
          <button
            class="btn primary-btn"
            type="button"
            @click="openCourseDetail(reviewBlockedCourse.id, true)"
          >
            Thêm bài học ngay
          </button>
        </div>
      </div>
    </div>

    <div v-if="confirmActionKind" class="dialog-backdrop" role="presentation" @mousedown.self="closeConfirmDialog">
      <div class="dialog-card" role="dialog" aria-modal="true" aria-labelledby="dialog-title">
        <div class="dialog-icon" :class="{ danger: confirmActionKind === 'delete' }">
          <component :is="confirmActionKind === 'delete' ? Trash2 : confirmActionKind === 'hide' ? EyeOff : CheckCircle2" :size="21" />
        </div>
        <h2 id="dialog-title">{{ confirmTitle }}</h2>
        <p>{{ confirmMessage }}</p>
        <p v-if="confirmActionKind === 'submit' && confirmCourse?.review" class="dialog-review">
          Lý do từ chối trước đó: {{ confirmCourse.review }}
        </p>
        <p v-if="store.error" class="dialog-review" role="alert">{{ store.error }}</p>
        <div class="dialog-actions">
          <button class="btn ghost-btn" type="button" :disabled="store.submitting" @click="closeConfirmDialog">Hủy</button>
          <button
            class="btn"
            :class="confirmActionKind === 'delete' ? 'danger-btn' : 'primary-btn'"
            type="button"
            :disabled="store.submitting"
            @click="executeConfirmedAction"
          >
            {{ confirmButtonLabel }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

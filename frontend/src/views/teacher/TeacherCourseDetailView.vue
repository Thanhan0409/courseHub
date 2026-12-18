<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  AlertCircle,
  AlertTriangle,
  BookOpen,
  Check,
  CheckCircle2,
  ChevronLeft,
  ChevronRight,
  ClipboardCheck,
  Eye,
  EyeOff,
  FileText,
  Layers,
  RefreshCw,
  Trash2,
  Users,
  XCircle,
} from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import TeacherTopbar from '../../components/teacher/TeacherTopbar.vue'
import CourseStatusBadge from '../../components/teacher/courses/CourseStatusBadge.vue'
import CourseFormDialog from '../../components/teacher/courses/CourseFormDialog.vue'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import type { CourseFormInput, CourseSection, EnrolledStudent } from '../../models/course'
import '../../styles/teacher-courses.css'
import '../../styles/teacher-course-detail.css'

type DetailConfirmKind = 'submit' | 'hide' | 'unhide' | 'delete'

const MIN_LESSONS_FOR_REVIEW = 2

const route = useRoute()
const router = useRouter()
const store = useTeacherCoursesStore()
const sidebarOpen = ref(false)
const activeTab = ref<'overview' | 'content' | 'students'>('overview')
const editDialogOpen = ref(false)
const confirmKind = ref<DetailConfirmKind | null>(null)
const reviewBlockedOpen = ref(false)

// Live curriculum & enrollment lists (empty until Content & Enrollment services are integrated).
const sections = ref<CourseSection[]>([])
const students = ref<EnrolledStudent[]>([])

const courseId = computed(() => Number(route.params.courseId))
const course = computed(() => {
  if (!Number.isFinite(courseId.value) || courseId.value <= 0) return null
  return store.getCourse(courseId.value)
})

const totalLessons = computed(() =>
  sections.value.reduce((sum, section) => sum + section.lessons.length, 0),
)

const hasEnoughLessons = computed(() => totalLessons.value >= MIN_LESSONS_FOR_REVIEW)

const heroLead = computed(() => {
  const raw = course.value?.description?.trim() ?? ''
  if (!raw) return ''
  const firstLine = raw.split(/\r?\n/).find(line => line.trim().length > 0) ?? ''
  return firstLine.trim()
})

const readinessItems = computed(() => {
  const current = course.value
  const hasBasics = Boolean(current?.title.trim())
  const hasCategories = (current?.categories.length ?? 0) > 0
  const hasDescription = Boolean(current?.description.trim())
  const hasLessons = hasEnoughLessons.value

  return [
    {
      key: 'basics',
      label: 'Tên khóa học & học phí',
      detail: hasBasics ? 'Đã hoàn thiện thông tin cơ bản.' : 'Cần nhập tên khóa học.',
      passed: hasBasics,
    },
    {
      key: 'categories',
      label: 'Danh mục phân loại',
      detail: hasCategories
        ? `Đã gắn ${current?.categories.length ?? 0} danh mục.`
        : 'Chọn ít nhất 1 danh mục cho khóa học.',
      passed: hasCategories,
    },
    {
      key: 'description',
      label: 'Mô tả chi tiết khóa học',
      detail: hasDescription
        ? 'Đã có mô tả nội dung khóa học.'
        : 'Cần bổ sung mô tả trước khi gửi duyệt.',
      passed: hasDescription,
    },
    {
      key: 'lessons',
      label: `Nội dung tối thiểu ${MIN_LESSONS_FOR_REVIEW} bài học`,
      detail: hasLessons
        ? `Hiện có ${totalLessons.value} bài học — đủ điều kiện gửi duyệt.`
        : `Hiện có ${totalLessons.value}/${MIN_LESSONS_FOR_REVIEW} bài học. Cần tạo thêm ít nhất ${MIN_LESSONS_FOR_REVIEW - totalLessons.value} bài học.`,
      passed: hasLessons,
    },
  ]
})

const readinessCompletedCount = computed(
  () => readinessItems.value.filter(item => item.passed).length,
)

const readinessPercent = computed(() =>
  Math.round((readinessCompletedCount.value / readinessItems.value.length) * 100),
)

const canSubmitStatus = computed(
  () => course.value?.statusCode === 'DRAFT' || course.value?.statusCode === 'REJECTED',
)

const confirmTitle = computed(() => {
  if (confirmKind.value === 'submit') return 'Gửi khóa học để kiểm duyệt?'
  if (confirmKind.value === 'hide') return 'Ẩn khóa học?'
  if (confirmKind.value === 'unhide') return 'Hiển thị lại khóa học?'
  if (confirmKind.value === 'delete') return 'Xóa bản nháp khóa học?'
  return ''
})

const confirmDescription = computed(() => {
  if (confirmKind.value === 'submit') {
    return 'Admin sẽ xem xét nội dung trước khi khóa học được công khai. Bạn không thể chỉnh sửa khóa học trong lúc chờ duyệt.'
  }
  if (confirmKind.value === 'hide') {
    return 'Khóa học sẽ chuyển sang trạng thái Đã ẩn và tạm ngừng hiển thị công khai.'
  }
  if (confirmKind.value === 'unhide') {
    return 'Khóa học sẽ được hiển thị lại ở trạng thái Đã xuất bản.'
  }
  if (confirmKind.value === 'delete') {
    return 'Bản nháp khóa học sẽ bị xóa vĩnh viễn khỏi hệ thống và không thể hoàn tác.'
  }
  return ''
})

const confirmActionLabel = computed(() => {
  if (store.submitting) return 'Đang xử lý...'
  if (confirmKind.value === 'submit') return 'Gửi duyệt'
  if (confirmKind.value === 'hide') return 'Ẩn khóa học'
  if (confirmKind.value === 'unhide') return 'Hiện lại'
  if (confirmKind.value === 'delete') return 'Xóa khóa học'
  return 'Xác nhận'
})

watch(
  courseId,
  (id) => {
    if (!Number.isFinite(id) || id <= 0) return
    void store.loadCourseDetail(id)
    if (!store.categories.length) {
      void store.loadCategories()
    }
  },
  { immediate: true },
)

const formatVnd = (value: number) => (value === 0 ? 'Miễn phí' : `${value.toLocaleString('vi-VN')} ₫`)
const formatDate = (value: string) => {
  const parsed = new Date(value.includes('T') ? value : `${value}T00:00:00`)
  if (Number.isNaN(parsed.getTime())) return '—'
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(parsed)
}

function openEditDialog() {
  store.clearError()
  editDialogOpen.value = true
  if (!store.categories.length) {
    void store.loadCategories()
  }
}

function closeEditDialog() {
  if (store.submitting) return
  editDialogOpen.value = false
  store.clearError()
}

async function handleEditSubmit(input: CourseFormInput) {
  if (!course.value) return
  const updated = await store.updateCourse(course.value.id, input)
  if (updated) {
    editDialogOpen.value = false
  }
}

function openConfirm(kind: DetailConfirmKind) {
  store.clearError()
  if (kind === 'submit' && !hasEnoughLessons.value) {
    reviewBlockedOpen.value = true
    return
  }
  confirmKind.value = kind
}

function closeConfirm() {
  if (store.submitting) return
  confirmKind.value = null
  store.clearError()
}

async function executeConfirm() {
  if (!course.value || !confirmKind.value) return
  const id = course.value.id

  if (confirmKind.value === 'submit') {
    const updated = await store.submitForReview(id)
    if (updated) confirmKind.value = null
  } else if (confirmKind.value === 'hide') {
    const updated = await store.hideCourse(id)
    if (updated) confirmKind.value = null
  } else if (confirmKind.value === 'unhide') {
    const updated = await store.unhideCourse(id)
    if (updated) confirmKind.value = null
  } else if (confirmKind.value === 'delete') {
    const deleted = await store.deleteCourse(id)
    if (deleted) {
      confirmKind.value = null
      await router.replace({ name: 'teacher-courses' })
    }
  }
}

function setActiveTab(tab: 'overview' | 'content' | 'students') {
  activeTab.value = tab
}
</script>

<template>
  <div class="teacher-shell">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <TeacherTopbar @open-sidebar="sidebarOpen = true" />

      <div v-if="store.loadingDetail && !course" class="detail-wrap">
        <div class="detail-not-found">
          <RefreshCw :size="26" class="spinning" />
          <h1>Đang tải thông tin khóa học...</h1>
          <p>Hệ thống đang lấy dữ liệu khóa học từ máy chủ.</p>
        </div>
      </div>

      <div v-else-if="course" class="detail-wrap">
        <div class="detail-breadcrumb">
          <RouterLink :to="{ name: 'teacher-courses' }">
            <ChevronLeft :size="15" /> Quay lại danh sách
          </RouterLink>
        </div>

        <div v-if="store.error && !editDialogOpen && !confirmKind" class="status-banner" role="alert">
          <div><AlertCircle :size="17" /> <span>{{ store.error }}</span></div>
          <button class="btn ghost-btn" type="button" @click="store.loadCourseDetail(course.id)">Thử lại</button>
        </div>

        <div class="detail-header">
          <div class="detail-header-copy">
            <div class="detail-eyebrow-row">
              <span class="detail-eyebrow">Chi tiết khóa học</span>
              <CourseStatusBadge :status="course.status" />
            </div>
            <h1>{{ course.title }}</h1>
            <p class="course-subtitle">
              {{ course.category }} <span>·</span> Cập nhật lần cuối {{ formatDate(course.updatedAt) }}
            </p>
          </div>
          <div class="header-actions">
            <button
              v-if="course.statusCode !== 'PENDING'"
              class="btn btn-outline-brand"
              type="button"
              @click="openEditDialog"
            >
              <BookOpen :size="16" /> Chỉnh sửa khóa học
            </button>
            <button
              v-if="canSubmitStatus"
              class="btn btn-brand"
              type="button"
              @click="openConfirm('submit')"
            >
              <Check :size="16" /> Gửi duyệt
            </button>
            <button
              v-if="course.statusCode === 'PUBLISHED'"
              class="btn btn-outline-brand"
              type="button"
              @click="openConfirm('hide')"
            >
              <EyeOff :size="16" /> Ẩn khóa học
            </button>
            <button
              v-if="course.statusCode === 'HIDDEN'"
              class="btn btn-brand"
              type="button"
              @click="openConfirm('unhide')"
            >
              <Eye :size="16" /> Hiện lại
            </button>
            <button
              v-if="course.statusCode === 'DRAFT'"
              class="btn btn-danger-outline"
              type="button"
              @click="openConfirm('delete')"
            >
              <Trash2 :size="16" /> Xóa bản nháp
            </button>
          </div>
        </div>

        <section v-if="course.statusCode === 'REJECTED' && course.review" class="rejection-callout">
          <div class="callout-icon">
            <XCircle :size="20" />
          </div>
          <div>
            <strong>Khóa học cần được chỉnh sửa</strong>
            <p>{{ course.review }}</p>
          </div>
          <button class="callout-link" type="button" @click="openEditDialog">
            Chỉnh sửa ngay <ChevronRight :size="15" />
          </button>
        </section>

        <section v-if="canSubmitStatus && !hasEnoughLessons" class="warning-banner" style="margin-bottom: 22px" role="status">
          <AlertTriangle :size="19" />
          <div>
            <strong>Cần tối thiểu {{ MIN_LESSONS_FOR_REVIEW }} bài học để gửi phê duyệt</strong>
            <span>
              Khóa học hiện có <strong>{{ totalLessons }} / {{ MIN_LESSONS_FOR_REVIEW }} bài học</strong>.
              Hãy hoàn thiện nội dung bài học ở mục <em>Nội dung khóa học</em> trước khi gửi quản trị viên duyệt.
            </span>
          </div>
        </section>

        <section class="course-hero-card">
          <div class="hero-thumb">
            <img
              v-if="course.thumbnail?.sourceUrl"
              :src="course.thumbnail.sourceUrl"
              :alt="course.title"
              class="hero-thumb-img"
            />
            <div v-else class="thumb-grid">
              <BookOpen :size="38" />
              <span>COURSEHUB</span>
            </div>
          </div>

          <div class="hero-copy">
            <div class="hero-categories">
              <span v-for="cat in course.categories" :key="cat.id" class="hero-category-pill">
                {{ cat.name }}
              </span>
            </div>
            <h2>{{ course.title }}</h2>
            <p v-if="heroLead" class="hero-excerpt">{{ heroLead }}</p>
            <p v-else class="hero-excerpt empty">
              Chưa có mô tả khóa học. Nhấn “Chỉnh sửa khóa học” để giới thiệu mục tiêu và nội dung chính.
            </p>
            <div class="hero-meta">
              <div class="hero-stat-box">
                <span>Học phí</span>
                <strong>{{ formatVnd(course.price) }}</strong>
              </div>
              <div class="hero-stat-box">
                <span>Ngày khởi tạo</span>
                <strong>{{ formatDate(course.createdAt) }}</strong>
              </div>
              <div class="hero-stat-box">
                <span>Cập nhật gần nhất</span>
                <strong>{{ formatDate(course.updatedAt) }}</strong>
              </div>
            </div>
          </div>
        </section>

        <nav class="detail-tabs" aria-label="Nội dung chi tiết khóa học" role="tablist">
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'overview'"
            :class="{ active: activeTab === 'overview' }"
            @click="setActiveTab('overview')"
          >
            Tổng quan
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'content'"
            :class="{ active: activeTab === 'content' }"
            @click="setActiveTab('content')"
          >
            Nội dung khóa học <span>{{ totalLessons }}</span>
          </button>
          <button
            type="button"
            role="tab"
            :aria-selected="activeTab === 'students'"
            :class="{ active: activeTab === 'students' }"
            @click="setActiveTab('students')"
          >
            Học viên <span>{{ students.length }}</span>
          </button>
        </nav>

        <section v-if="activeTab === 'overview'" class="tab-panel overview-panel">
          <article class="content-card">
            <div class="card-heading">
              <div>
                <span class="section-kicker">Về khóa học</span>
                <h2>Mô tả chi tiết khóa học</h2>
              </div>
              <FileText :size="20" />
            </div>
            <p v-if="course.description" class="course-description-text">{{ course.description }}</p>
            <p v-else class="empty-description">
              Khóa học này chưa có nội dung mô tả. Nhấn “Chỉnh sửa khóa học” để bổ sung mục tiêu học tập, đối tượng phù hợp và nội dung chính.
            </p>
            <h3>Danh mục đã gắn</h3>
            <div class="category-tag-list">
              <span v-for="cat in course.categories" :key="cat.id" class="category-tag">
                {{ cat.name }}
              </span>
            </div>
          </article>

          <article class="stats-card">
            <div class="card-heading">
              <div>
                <span class="section-kicker">Kiểm duyệt xuất bản</span>
                <h2>Điều kiện gửi duyệt</h2>
              </div>
              <ClipboardCheck :size="20" />
            </div>

            <div class="readiness-bar-wrap">
              <div class="readiness-bar-head">
                <span>Tiến độ hoàn thiện</span>
                <span>{{ readinessCompletedCount }}/{{ readinessItems.length }} ({{ readinessPercent }}%)</span>
              </div>
              <div class="readiness-track">
                <div class="readiness-fill" :style="{ width: `${readinessPercent}%` }" />
              </div>
            </div>

            <ul class="readiness-list">
              <li
                v-for="item in readinessItems"
                :key="item.key"
                class="readiness-item"
                :class="item.passed ? 'passed' : 'missing'"
              >
                <CheckCircle2 v-if="item.passed" :size="17" />
                <AlertTriangle v-else :size="17" />
                <div>
                  <strong>{{ item.label }}</strong>
                  <small>{{ item.detail }}</small>
                </div>
              </li>
            </ul>
          </article>
        </section>

        <section v-else-if="activeTab === 'content'" class="content-panel tab-panel">
          <div class="panel-toolbar">
            <div>
              <span class="section-kicker">Lộ trình học tập</span>
              <h2>Nội dung khóa học</h2>
              <p>{{ sections.length }} chương · {{ totalLessons }} bài học</p>
            </div>
          </div>

          <div v-if="!hasEnoughLessons" class="warning-banner" role="status">
            <AlertTriangle :size="18" />
            <div>
              <strong>Chưa đủ số bài học tối thiểu ({{ totalLessons }}/{{ MIN_LESSONS_FOR_REVIEW }})</strong>
              <span>
                Theo nghiệp vụ của CourseHub, mỗi khóa học cần tối thiểu <strong>{{ MIN_LESSONS_FOR_REVIEW }} bài học</strong> trước khi gửi phê duyệt.
              </span>
            </div>
          </div>

          <div class="empty-panel-box">
            <div class="empty-panel-icon">
              <Layers :size="26" />
            </div>
            <h3>Khóa học chưa có chương và bài học nào</h3>
            <p>
              Toàn bộ dữ liệu mẫu đã được gỡ bỏ. Tính năng tạo chương, tải video/tài liệu và quản lý bài học sẽ được mở khóa ngay khi tích hợp <strong>Content Service</strong>.
            </p>
          </div>
        </section>

        <section v-else class="learners-panel tab-panel">
          <div class="panel-toolbar">
            <div>
              <span class="section-kicker">Danh sách học viên</span>
              <h2>Học viên đã đăng ký</h2>
              <p>Hiện có {{ students.length }} học viên ghi danh vào khóa học này.</p>
            </div>
          </div>

          <div class="empty-panel-box">
            <div class="empty-panel-icon">
              <Users :size="26" />
            </div>
            <h3>Chưa có học viên nào ghi danh</h3>
            <p>
              Danh sách học viên và tiến độ học tập thực tế sẽ tự động xuất hiện tại đây sau khi khóa học được xuất bản và tích hợp <strong>Enrollment Service</strong>.
            </p>
          </div>
        </section>
      </div>

      <div v-else class="detail-wrap">
        <div class="detail-not-found">
          <h1>Không tìm thấy khóa học</h1>
          <p>{{ store.error || 'Khóa học không tồn tại hoặc không thuộc quyền quản lý của bạn.' }}</p>
          <div class="header-actions" style="margin-top: 18px">
            <RouterLink :to="{ name: 'teacher-courses' }" class="btn btn-brand">Quay lại danh sách</RouterLink>
            <button
              v-if="Number.isFinite(courseId) && courseId > 0"
              class="btn btn-outline-brand"
              type="button"
              @click="store.loadCourseDetail(courseId)"
            >
              Thử tải lại
            </button>
          </div>
        </div>
      </div>
    </main>

    <CourseFormDialog
      :open="editDialogOpen"
      :course="course"
      :categories="store.categories"
      :loading-categories="store.loadingCategories"
      :submitting="store.submitting"
      :error="store.error"
      :field-errors="store.fieldErrors"
      @close="closeEditDialog"
      @submit="handleEditSubmit"
    />

    <div
      v-if="reviewBlockedOpen"
      class="dialog-backdrop"
      role="presentation"
      @mousedown.self="reviewBlockedOpen = false"
    >
      <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="detail-review-blocked-title">
        <div class="dialog-icon warning">
          <AlertTriangle :size="22" />
        </div>
        <h2 id="detail-review-blocked-title">Chưa đủ điều kiện gửi phê duyệt</h2>
        <p>
          Bạn chưa thể gửi khóa học <strong>“{{ course?.title }}”</strong> để quản trị viên kiểm duyệt.
        </p>
        <div class="dialog-warning-box">
          <strong>Yêu cầu bắt buộc: Tối thiểu {{ MIN_LESSONS_FOR_REVIEW }} bài học</strong>
          Khóa học hiện có <strong>{{ totalLessons }} / {{ MIN_LESSONS_FOR_REVIEW }} bài học</strong>.
          Vui lòng tạo đủ ít nhất {{ MIN_LESSONS_FOR_REVIEW }} bài học trong tab <em>Nội dung khóa học</em> trước khi gửi duyệt.
        </div>
        <div class="dialog-actions">
          <button class="btn ghost-btn" type="button" @click="reviewBlockedOpen = false">Đã hiểu</button>
          <button
            class="btn primary-btn"
            type="button"
            @click="reviewBlockedOpen = false; setActiveTab('content')"
          >
            Xem tab Nội dung khóa học
          </button>
        </div>
      </div>
    </div>

    <div v-if="confirmKind" class="dialog-backdrop" role="presentation" @mousedown.self="closeConfirm">
      <div class="dialog-card" role="dialog" aria-modal="true" aria-labelledby="detail-dialog-title">
        <div class="dialog-icon" :class="{ danger: confirmKind === 'delete' }">
          <component :is="confirmKind === 'delete' ? Trash2 : confirmKind === 'hide' ? EyeOff : Check" :size="21" />
        </div>
        <h2 id="detail-dialog-title">{{ confirmTitle }}</h2>
        <p>{{ confirmDescription }}</p>
        <p v-if="store.error" class="dialog-review" role="alert">{{ store.error }}</p>
        <div class="dialog-actions">
          <button class="btn btn-outline-brand" type="button" :disabled="store.submitting" @click="closeConfirm">
            Hủy
          </button>
          <button
            class="btn"
            :class="confirmKind === 'delete' ? 'danger-btn' : 'btn-brand'"
            type="button"
            :disabled="store.submitting"
            @click="executeConfirm"
          >
            {{ confirmActionLabel }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

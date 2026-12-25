<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import {
  AlertCircle,
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Download,
  ExternalLink,
  FileText,
  HelpCircle,
  ListChecks,
  Lock,
  Paperclip,
  Pencil,
  Play,
  Plus,
  RefreshCw,
  Sparkles,
  Trash2,
  Video,
} from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import TeacherTopbar from '../../components/teacher/TeacherTopbar.vue'
import LessonFormDialog from '../../components/teacher/chapters/LessonFormDialog.vue'
import LessonVideoPlayer from '../../components/teacher/chapters/LessonVideoPlayer.vue'
import { useAuthStore } from '../../stores/auth'
import { useQuizStore } from '../../stores/quiz'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import { useTeacherChaptersStore } from '../../stores/teacherChapters'
import type { Lesson, LessonFormInput } from '../../models/chapter'
import type { QuizItem } from '../../models/quiz'
import {
  buildYouTubeEmbedUrl,
  formatFileSize,
  getDocumentResources,
  getPrimaryVideoResource,
  providerLabel,
} from '../../utils/lessonMedia'
import '../../styles/teacher-courses.css'
import '../../styles/teacher-chapters.css'

const route = useRoute()
const router = useRouter()
const authStore = useAuthStore()
const coursesStore = useTeacherCoursesStore()
const chaptersStore = useTeacherChaptersStore()
const quizStore = useQuizStore()

const sidebarOpen = ref(false)
const collapsedChapterIds = ref<Set<number>>(new Set())
const lessonDialogOpen = ref(false)
const dialogMode = ref<'edit' | 'create'>('edit')
const deleteDialogOpen = ref(false)
const deletingQuiz = ref<QuizItem | null>(null)

const courseId = computed(() => Number(route.params.courseId))
const lessonId = computed(() => Number(route.params.lessonId))

const course = computed(() => {
  if (!Number.isFinite(courseId.value) || courseId.value <= 0) return null
  return coursesStore.getCourse(courseId.value)
})

const readonly = computed(() => course.value?.statusCode === 'PENDING')

const chapters = computed(() => chaptersStore.getChapters(courseId.value))
const isLoadingLesson = computed(
  () => chaptersStore.isLoading(courseId.value) && !located.value,
)
const located = computed(() => {
  if (!Number.isFinite(courseId.value) || !Number.isFinite(lessonId.value)) return null
  return chaptersStore.findLesson(courseId.value, lessonId.value)
})

const currentChapter = computed(() => located.value?.chapter ?? null)
const currentLesson = computed(() => located.value?.lesson ?? null)

const videoResource = computed(() =>
  currentLesson.value ? getPrimaryVideoResource(currentLesson.value.resources) : null,
)
const documentResources = computed(() =>
  currentLesson.value ? getDocumentResources(currentLesson.value.resources) : [],
)
const isDocumentOnly = computed(
  () => !videoResource.value && documentResources.value.length > 0,
)
const lessonQuizzes = computed(() => {
  if (!currentLesson.value || !Number.isFinite(courseId.value)) return []
  return quizStore.getQuizzesByLesson(courseId.value, currentLesson.value.id)
})

function isOutlineDocumentOnly(lesson: Lesson): boolean {
  return !getPrimaryVideoResource(lesson.resources) && getDocumentResources(lesson.resources).length > 0
}

function getOutlineQuizCount(targetLessonId: number): number {
  return quizStore.getQuizzesByLesson(courseId.value, targetLessonId).length
}

const youtubeEmbedUrl = computed(() => {
  if (videoResource.value?.provider !== 'YOUTUBE') return null
  return buildYouTubeEmbedUrl(videoResource.value.sourceUrl)
})

const flatLessons = computed(() =>
  chapters.value.flatMap(chapter =>
    chapter.lessons.map(lesson => ({ chapterId: chapter.id, lesson })),
  ),
)

const currentFlatIndex = computed(() =>
  flatLessons.value.findIndex(item => item.lesson.id === lessonId.value),
)

const prevLesson = computed(() =>
  currentFlatIndex.value > 0 ? flatLessons.value[currentFlatIndex.value - 1]?.lesson ?? null : null,
)
const nextLesson = computed(() =>
  currentFlatIndex.value >= 0 && currentFlatIndex.value < flatLessons.value.length - 1
    ? flatLessons.value[currentFlatIndex.value + 1]?.lesson ?? null
    : null,
)

const lessonNumberLabel = computed(() =>
  located.value ? String(located.value.globalOrder).padStart(2, '0') : '00',
)
const chapterNumberLabel = computed(() =>
  located.value ? String(located.value.chapterIndex + 1).padStart(2, '0') : '00',
)

watch(
  courseId,
  (id) => {
    if (!Number.isFinite(id) || id <= 0) return
    if (!coursesStore.getCourse(id)) {
      void coursesStore.loadCourseDetail(id)
    }
    void chaptersStore.loadCourseChapters(id)
  },
  { immediate: true },
)

watch(
  () => currentChapter.value?.id,
  (chapterId) => {
    if (!chapterId) return
    if (collapsedChapterIds.value.has(chapterId)) {
      const next = new Set(collapsedChapterIds.value)
      next.delete(chapterId)
      collapsedChapterIds.value = next
    }
  },
  { immediate: true },
)

function formatDate(value: string) {
  const parsed = new Date(value)
  if (Number.isNaN(parsed.getTime())) return '—'
  return new Intl.DateTimeFormat('vi-VN', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
  }).format(parsed)
}

function toggleChapter(chapterId: number) {
  const next = new Set(collapsedChapterIds.value)
  if (next.has(chapterId)) {
    next.delete(chapterId)
  } else {
    next.add(chapterId)
  }
  collapsedChapterIds.value = next
}

function openEditLesson() {
  if (readonly.value || !currentLesson.value) return
  chaptersStore.clearError()
  dialogMode.value = 'edit'
  lessonDialogOpen.value = true
}

function openCreateLesson() {
  if (readonly.value || !chapters.value.length) return
  chaptersStore.clearError()
  dialogMode.value = 'create'
  lessonDialogOpen.value = true
}

function closeLessonDialog() {
  if (chaptersStore.submitting) return
  lessonDialogOpen.value = false
  chaptersStore.clearError()
}

async function handleLessonSubmit(input: LessonFormInput) {
  if (dialogMode.value === 'edit' && currentLesson.value) {
    const updated = await chaptersStore.updateLesson(courseId.value, currentLesson.value.id, input)
    if (!updated) return
    quizStore.syncLessonQuizMetadata(courseId.value, updated.id, updated.lessonName)
    lessonDialogOpen.value = false
    return
  }

  const created = await chaptersStore.createLesson(courseId.value, input)
  if (!created) return
  lessonDialogOpen.value = false
  await router.push({
    name: 'teacher-lesson-detail',
    params: { courseId: courseId.value, lessonId: created.id },
  })
}

function handleCreateQuiz() {
  if (readonly.value || !currentLesson.value) return
  const authorName = [authStore.account?.firstName, authStore.account?.lastName]
    .filter(Boolean)
    .join(' ')
    .trim()
  const created = quizStore.createLessonQuiz({
    courseId: courseId.value,
    lessonId: currentLesson.value.id,
    courseTitle: course.value?.title,
    lessonName: currentLesson.value.lessonName,
    authorName: authorName || undefined,
  })
  void router.push({
    name: 'quiz-editor',
    params: { quizId: created.id },
    query: {
      returnTo: 'lesson',
      courseId: String(courseId.value),
      lessonId: String(currentLesson.value.id),
    },
  })
}

function handleEditQuiz(quiz: QuizItem) {
  if (!currentLesson.value) return
  void router.push({
    name: 'quiz-editor',
    params: { quizId: quiz.id },
    query: {
      returnTo: 'lesson',
      courseId: String(courseId.value),
      lessonId: String(currentLesson.value.id),
    },
  })
}

function handlePreviewQuiz(quiz: QuizItem) {
  if (!currentLesson.value) return
  void router.push({
    name: 'quiz-detail',
    params: { quizId: quiz.id },
    query: {
      returnTo: 'lesson',
      courseId: String(courseId.value),
      lessonId: String(currentLesson.value.id),
    },
  })
}

function confirmDeleteQuiz() {
  if (!deletingQuiz.value) return
  quizStore.deleteQuiz(deletingQuiz.value.id)
  deletingQuiz.value = null
}

function openDeleteDialog() {
  chaptersStore.clearError()
  deleteDialogOpen.value = true
}

function closeDeleteDialog() {
  if (chaptersStore.submitting) return
  deleteDialogOpen.value = false
  chaptersStore.clearError()
}

async function confirmDeleteLesson() {
  if (!currentChapter.value || !currentLesson.value || chaptersStore.submitting) return
  const targetLessonId = currentLesson.value.id
  const fallback = nextLesson.value ?? prevLesson.value
  const deleted = await chaptersStore.deleteLesson(
    courseId.value,
    currentChapter.value.id,
    targetLessonId,
  )
  if (!deleted) return

  deleteDialogOpen.value = false
  quizStore.deleteQuizzesByLesson(courseId.value, targetLessonId)

  if (fallback) {
    await router.replace({
      name: 'teacher-lesson-detail',
      params: { courseId: courseId.value, lessonId: fallback.id },
    })
  } else {
    await router.replace({
      name: 'teacher-course-detail',
      params: { courseId: courseId.value },
      query: { tab: 'content' },
    })
  }
}
</script>

<template>
  <div class="teacher-shell">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <TeacherTopbar @open-sidebar="sidebarOpen = true" />

      <div v-if="isLoadingLesson" class="ld-wrap">
        <div class="ch-empty-state">
          <div class="ch-empty-icon">
            <RefreshCw :size="26" class="spinning" />
          </div>
          <h3>Đang tải nội dung bài học...</h3>
          <p>Hệ thống đang lấy dữ liệu chương, bài học và tài nguyên từ máy chủ.</p>
        </div>
      </div>

      <div v-else-if="currentLesson && currentChapter" class="ld-wrap">
        <div class="ld-back-row">
          <RouterLink
            :to="{ name: 'teacher-course-detail', params: { courseId }, query: { tab: 'content' } }"
            class="ld-back-link"
          >
            <ChevronLeft :size="15" /> Quay lại danh sách chương &amp; bài học
          </RouterLink>
        </div>

        <div
          v-if="chaptersStore.error && !lessonDialogOpen && !deleteDialogOpen"
          class="status-banner"
          role="alert"
        >
          <div><AlertCircle :size="17" /> <span>{{ chaptersStore.error }}</span></div>
          <button
            class="btn ghost-btn"
            type="button"
            @click="chaptersStore.loadCourseChapters(courseId, true)"
          >
            Thử lại
          </button>
        </div>

        <header class="ld-header">
          <div>
            <div class="ld-eyebrow-row">
              <span class="ch-order-badge">Chương {{ chapterNumberLabel }}</span>
              <span class="ch-lesson-pill">Bài {{ lessonNumberLabel }}</span>
              <span v-if="currentLesson.isPreview" class="ch-meta-chip preview">
                <Sparkles :size="12" /> Học thử miễn phí
              </span>
            </div>
            <h1>{{ currentLesson.lessonName }}</h1>
            <p class="ld-subtitle">
              {{ course?.title || `Khóa học #${courseId}` }} · {{ currentChapter.chapterName }} · Cập nhật {{ formatDate(currentLesson.updatedAt) }}
            </p>
          </div>

          <div v-if="!readonly" class="ld-header-actions">
            <button type="button" class="btn btn-brand" @click="handleCreateQuiz">
              <HelpCircle :size="15" /> Tạo quiz
            </button>
            <button type="button" class="btn btn-outline-brand" @click="openEditLesson">
              <Pencil :size="15" /> Chỉnh sửa bài học
            </button>
            <button
              type="button"
              class="btn btn-danger-outline"
              @click="openDeleteDialog"
            >
              <Trash2 :size="15" /> Xóa bài học
            </button>
          </div>
          <div v-else class="ch-readonly-banner" style="padding: 8px 12px">
            <Lock :size="15" />
            <span>Khóa học đang chờ duyệt (chỉ xem)</span>
          </div>
        </header>

        <div class="ld-layout">
          <div class="ld-main-col">
            <!-- Video / Primary Stage -->
            <section class="ld-card ld-stage-card" aria-label="Xem trước nội dung bài giảng">
              <div v-if="youtubeEmbedUrl" class="ld-stage-frame">
                <iframe
                  :src="youtubeEmbedUrl"
                  :title="currentLesson.lessonName"
                  allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
                  allowfullscreen
                />
              </div>

              <div
                v-else-if="videoResource && videoResource.sourceUrl"
                class="ld-stage-frame"
              >
                <LessonVideoPlayer
                  :src="videoResource.sourceUrl"
                  :title="currentLesson.lessonName"
                  :provider="videoResource.provider"
                />
              </div>

              <div v-else class="ld-stage-empty">
                <div class="ld-stage-empty-icon">
                  <component :is="isDocumentOnly ? FileText : Video" :size="26" />
                </div>
                <h3>
                  {{
                    isDocumentOnly
                      ? 'Bài học dạng bài đọc & tài liệu'
                      : 'Bài học này chưa có video bài giảng'
                  }}
                </h3>
                <p>
                  Bạn có thể gắn liên kết YouTube, tải tệp video trực tiếp lên Cloudinary hoặc đính kèm tài liệu học tập trong phần chỉnh sửa bài học.
                </p>
                <button
                  v-if="!readonly"
                  type="button"
                  class="btn btn-brand"
                  @click="openEditLesson"
                >
                  <Pencil :size="15" /> {{ videoResource ? 'Cập nhật nguồn video' : 'Gắn video / tài liệu' }}
                </button>
              </div>
            </section>

            <!-- Lesson Details -->
            <section class="ld-card">
              <div class="ld-card-head">
                <div>
                  <span class="res-kicker">CHI TIẾT BÀI HỌC</span>
                  <h2>Nội dung &amp; Mục tiêu học tập</h2>
                </div>
                <span v-if="videoResource" class="ch-meta-chip video">
                  <Video :size="12" /> {{ providerLabel(videoResource.provider) }}
                </span>
              </div>

              <p v-if="currentLesson.description" class="ld-description">
                {{ currentLesson.description }}
              </p>
              <p v-else class="ld-empty-copy" style="margin-bottom: 0">
                Chưa có mô tả cho bài học này. Nhấn “Chỉnh sửa bài học” để bổ sung nội dung &amp; mục tiêu học tập.
              </p>
            </section>

            <!-- Lesson Quizzes -->
            <section class="ld-card">
              <div class="ld-card-head">
                <div>
                  <span class="res-kicker">KIỂM TRA KIẾN THỨC</span>
                  <h2>Bài tập Quiz ({{ lessonQuizzes.length }})</h2>
                </div>
                <button
                  v-if="!readonly"
                  type="button"
                  class="btn btn-outline-brand res-btn-sm"
                  @click="handleCreateQuiz"
                >
                  <Plus :size="14" /> Tạo quiz mới
                </button>
              </div>

              <div v-if="lessonQuizzes.length" class="ld-quiz-list">
                <div v-for="quiz in lessonQuizzes" :key="quiz.id" class="ld-quiz-item">
                  <div class="ld-quiz-icon" aria-hidden="true">
                    <ListChecks :size="17" />
                  </div>
                  <div class="ld-doc-copy">
                    <strong>{{ quiz.settings.title }}</strong>
                    <span>
                      {{ quiz.slides.length > 0 ? `${quiz.slides.length} câu hỏi` : 'Chưa có câu hỏi' }}
                      · PIN {{ quiz.pin }}
                    </span>
                  </div>
                  <div class="ld-quiz-actions">
                    <button
                      type="button"
                      class="ch-icon-btn"
                      title="Xem chi tiết / Chơi thử Quiz"
                      aria-label="Xem chi tiết Quiz"
                      @click="handlePreviewQuiz(quiz)"
                    >
                      <Play :size="15" />
                    </button>
                    <button
                      v-if="!readonly"
                      type="button"
                      class="ch-icon-btn"
                      title="Mở trình soạn Quiz"
                      aria-label="Mở trình soạn Quiz"
                      @click="handleEditQuiz(quiz)"
                    >
                      <Pencil :size="15" />
                    </button>
                    <button
                      v-if="!readonly"
                      type="button"
                      class="ch-icon-btn danger"
                      title="Xóa Quiz"
                      aria-label="Xóa Quiz"
                      @click="deletingQuiz = quiz"
                    >
                      <Trash2 :size="15" />
                    </button>
                  </div>
                </div>
              </div>
              <p v-else class="ld-empty-copy" style="margin-bottom: 0">
                Bài học này chưa có bài tập Quiz. Nhấn “Tạo quiz mới” để mở trình soạn Quiz Studio.
              </p>
            </section>

            <!-- Lesson Document Resources -->
            <section class="ld-card">
              <div class="ld-card-head">
                <div>
                  <span class="res-kicker">TÀI NGUYÊN HỌC TẬP</span>
                  <h2>Tài liệu đính kèm ({{ documentResources.length }})</h2>
                </div>
                <Paperclip :size="18" style="color: var(--ts-muted)" />
              </div>

              <div v-if="documentResources.length" class="ld-doc-list">
                <div v-for="doc in documentResources" :key="doc.id" class="ld-doc-item">
                  <div class="res-doc-icon">
                    <component :is="doc.provider === 'EXTERNAL' ? ExternalLink : FileText" :size="17" />
                  </div>
                  <div class="ld-doc-copy">
                    <strong>{{ doc.fileName }}</strong>
                    <span>
                      {{ doc.fileFormat || 'FILE' }}
                      <template v-if="doc.fileSizeBytes">· {{ formatFileSize(doc.fileSizeBytes) }}</template>
                      · {{ providerLabel(doc.provider) }}
                    </span>
                  </div>
                  <a
                    v-if="doc.sourceUrl && doc.provider === 'EXTERNAL'"
                    :href="doc.sourceUrl"
                    target="_blank"
                    rel="noopener noreferrer"
                    class="ch-icon-btn"
                    title="Mở liên kết tài liệu"
                    aria-label="Mở liên kết tài liệu"
                  >
                    <ExternalLink :size="16" />
                  </a>
                  <a
                    v-else-if="doc.sourceUrl"
                    :href="doc.sourceUrl"
                    target="_blank"
                    rel="noopener noreferrer"
                    :download="doc.fileName"
                    class="ch-icon-btn"
                    title="Mở / tải xuống tài liệu"
                    aria-label="Mở / tải xuống tài liệu"
                  >
                    <Download :size="16" />
                  </a>
                </div>
              </div>
              <p v-else class="ld-empty-copy" style="margin-bottom: 0">
                Bài học này chưa có tài liệu đính kèm.
              </p>
            </section>
          </div>

          <!-- Side Chapter & Lesson Outline -->
          <aside class="ld-side-col">
            <section class="ld-outline-card">
              <div class="ld-card-head" style="margin-bottom: 6px">
                <div>
                  <span class="res-kicker">NỘI DUNG KHÓA HỌC</span>
                  <h2>Chương &amp; Bài học</h2>
                </div>
                <span class="ch-lesson-pill">{{ flatLessons.length }} bài</span>
              </div>

              <div class="ld-outline-list">
                <section
                  v-for="(chapter, chapterIdx) in chapters"
                  :key="chapter.id"
                  class="ld-outline-chapter"
                >
                  <button
                    type="button"
                    class="ld-outline-chapter-btn"
                    :aria-expanded="!collapsedChapterIds.has(chapter.id)"
                    @click="toggleChapter(chapter.id)"
                  >
                    <span>
                      <b>{{ String(chapterIdx + 1).padStart(2, '0') }}</b>
                      <span>{{ chapter.chapterName }}</span>
                    </span>
                    <ChevronDown
                      :size="15"
                      class="ch-chevron"
                      :class="{ rotated: !collapsedChapterIds.has(chapter.id) }"
                    />
                  </button>

                  <div v-if="!collapsedChapterIds.has(chapter.id)" class="ld-outline-items">
                    <RouterLink
                      v-for="item in chapter.lessons"
                      :key="item.id"
                      :to="{ name: 'teacher-lesson-detail', params: { courseId, lessonId: item.id } }"
                      class="ld-outline-item"
                      :class="{ current: item.id === currentLesson.id }"
                      :aria-current="item.id === currentLesson.id ? 'page' : undefined"
                    >
                      <component :is="isOutlineDocumentOnly(item) ? FileText : Video" :size="14" />
                      <span>{{ item.lessonName }}</span>
                      <span
                        v-if="getOutlineQuizCount(item.id) > 0"
                        class="ld-outline-quiz-pill"
                        :title="`${getOutlineQuizCount(item.id)} bài Quiz`"
                      >
                        {{ getOutlineQuizCount(item.id) }}Q
                      </span>
                    </RouterLink>
                  </div>
                </section>
              </div>

              <div class="ld-nav-footer">
                <RouterLink
                  v-if="prevLesson"
                  :to="{ name: 'teacher-lesson-detail', params: { courseId, lessonId: prevLesson.id } }"
                  class="btn btn-outline-brand res-btn-sm"
                >
                  <ChevronLeft :size="14" /> Bài trước
                </RouterLink>
                <span v-else />

                <RouterLink
                  v-if="nextLesson"
                  :to="{ name: 'teacher-lesson-detail', params: { courseId, lessonId: nextLesson.id } }"
                  class="btn btn-outline-brand res-btn-sm"
                >
                  Bài tiếp <ChevronRight :size="14" />
                </RouterLink>
              </div>

              <button
                v-if="!readonly"
                type="button"
                class="ch-add-lesson-btn"
                style="width: 100%; justify-content: center; margin-top: 12px"
                @click="openCreateLesson"
              >
                <Plus :size="15" /> Tạo bài học mới
              </button>
            </section>
          </aside>
        </div>
      </div>

      <div v-else class="ld-wrap">
        <div class="ch-empty-state">
          <h3>Không tìm thấy bài học</h3>
          <p>{{ chaptersStore.error || 'Bài học này không tồn tại hoặc đã bị xóa khỏi khóa học.' }}</p>
          <RouterLink
            :to="{ name: 'teacher-course-detail', params: { courseId }, query: { tab: 'content' } }"
            class="btn btn-brand"
          >
            Quay lại danh sách chương &amp; bài học
          </RouterLink>
        </div>
      </div>
    </main>

    <LessonFormDialog
      :open="lessonDialogOpen"
      :course-id="courseId"
      :chapters="chapters"
      :default-chapter-id="currentChapter?.id ?? chapters[0]?.id ?? 0"
      :lesson="dialogMode === 'edit' ? currentLesson : null"
      :submitting="chaptersStore.submitting"
      :error="chaptersStore.error"
      :field-errors="chaptersStore.fieldErrors"
      @close="closeLessonDialog"
      @submit="handleLessonSubmit"
    />

    <Teleport to="body">
      <div
        v-if="deleteDialogOpen && currentLesson"
        class="dialog-backdrop"
        role="presentation"
        @mousedown.self="closeDeleteDialog"
      >
        <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="ld-delete-title">
          <div class="dialog-icon danger">
            <Trash2 :size="21" />
          </div>
          <h2 id="ld-delete-title">Xóa bài học này?</h2>
          <p>
            Bài học <strong>“{{ currentLesson.lessonName }}”</strong> cùng toàn bộ tài nguyên đính kèm sẽ bị xóa khỏi chương.
          </p>
          <p v-if="chaptersStore.error" class="ch-error-banner" role="alert">
            {{ chaptersStore.error }}
          </p>
          <div class="dialog-actions">
            <button
              type="button"
              class="btn ghost-btn"
              :disabled="chaptersStore.submitting"
              @click="closeDeleteDialog"
            >
              Hủy
            </button>
            <button
              type="button"
              class="btn danger-btn"
              :disabled="chaptersStore.submitting"
              @click="confirmDeleteLesson"
            >
              {{ chaptersStore.submitting ? 'Đang xóa...' : 'Xác nhận xóa' }}
            </button>
          </div>
        </div>
      </div>

      <div
        v-if="deletingQuiz"
        class="dialog-backdrop"
        role="presentation"
        @mousedown.self="deletingQuiz = null"
      >
        <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="ld-delete-quiz-title">
          <div class="dialog-icon danger">
            <Trash2 :size="21" />
          </div>
          <h2 id="ld-delete-quiz-title">Xóa bài Quiz này?</h2>
          <p>
            Bài Quiz <strong>“{{ deletingQuiz.settings.title }}”</strong>
            <template v-if="deletingQuiz.slides.length > 0">
              ({{ deletingQuiz.slides.length }} câu hỏi)
            </template>
            sẽ bị xóa khỏi bài học này.
          </p>
          <div class="dialog-actions">
            <button type="button" class="btn ghost-btn" @click="deletingQuiz = null">Hủy</button>
            <button type="button" class="btn danger-btn" @click="confirmDeleteQuiz">Xác nhận xóa</button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

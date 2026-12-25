<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  AlertCircle,
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  ChevronsDownUp,
  ChevronsUpDown,
  FileText,
  FolderPlus,
  Layers,
  ListChecks,
  Lock,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Video,
  X,
} from 'lucide-vue-next'
import { useAuthStore } from '../../../stores/auth'
import { useQuizStore } from '../../../stores/quiz'
import { useTeacherCoursesStore } from '../../../stores/teacherCourses'
import { useTeacherChaptersStore } from '../../../stores/teacherChapters'
import type { Chapter, ChapterFormInput, Lesson, LessonFormInput } from '../../../models/chapter'
import type { QuizItem } from '../../../models/quiz'
import ChapterAccordionCard from './ChapterAccordionCard.vue'
import ChapterFormDialog from './ChapterFormDialog.vue'
import LessonFormDialog from './LessonFormDialog.vue'

type DragPayload =
  | { kind: 'chapter'; chapterIndex: number }
  | { kind: 'lesson'; fromChapterId: number; lessonId: number }

type DeleteTarget =
  | { kind: 'chapter'; chapter: Chapter }
  | { kind: 'lesson'; chapterId: number; lesson: Lesson }
  | { kind: 'quiz'; quiz: QuizItem }

const props = withDefaults(
  defineProps<{
    courseId: number
    readonly?: boolean
    minLessonsForReview?: number
  }>(),
  {
    readonly: false,
    minLessonsForReview: 2,
  },
)

const router = useRouter()
const authStore = useAuthStore()
const coursesStore = useTeacherCoursesStore()
const chaptersStore = useTeacherChaptersStore()
const quizStore = useQuizStore()

const searchQuery = ref('')
const collapsedChapterIds = ref<Set<number>>(new Set())

const chapterDialogOpen = ref(false)
const editingChapter = ref<Chapter | null>(null)

const lessonDialogOpen = ref(false)
const editingLesson = ref<Lesson | null>(null)
const defaultLessonChapterId = ref<number>(0)

const deleteTarget = ref<DeleteTarget | null>(null)

const dragPayload = ref<DragPayload | null>(null)
const chapterDropIndex = ref<number | null>(null)
const lessonDropTargetId = ref<number | null>(null)

const chapters = computed(() => chaptersStore.getChapters(props.courseId))
const stats = computed(() => chaptersStore.getCourseStats(props.courseId))
const isLoadingInitial = computed(
  () => chaptersStore.isLoading(props.courseId) && chapters.value.length === 0,
)
const hasEnoughLessons = computed(() => stats.value.lessonCount >= props.minLessonsForReview)

const lessonQuizzesMap = computed<Record<number, QuizItem[]>>(() => {
  const map: Record<number, QuizItem[]> = {}
  for (const chapter of chapters.value) {
    for (const lesson of chapter.lessons) {
      const linked = quizStore.getQuizzesByLesson(props.courseId, lesson.id)
      if (linked.length > 0) {
        map[lesson.id] = linked
      }
    }
  }
  return map
})

const quizCount = computed(() =>
  Object.values(lessonQuizzesMap.value).reduce((sum, items) => sum + items.length, 0),
)

const normalizedQuery = computed(() => searchQuery.value.trim().toLocaleLowerCase('vi'))
const isSearchActive = computed(() => normalizedQuery.value.length > 0)

const filteredChapters = computed(() => {
  if (!isSearchActive.value) return chapters.value
  const q = normalizedQuery.value
  return chapters.value
    .map((chapter) => {
      const chapterMatches = chapter.chapterName.toLocaleLowerCase('vi').includes(q)
      const matchedLessons = chapter.lessons.filter((lesson) => {
        const lessonMatches = `${lesson.lessonName} ${lesson.description}`
          .toLocaleLowerCase('vi')
          .includes(q)
        const quizMatches = (lessonQuizzesMap.value[lesson.id] ?? []).some(quiz =>
          quiz.settings.title.toLocaleLowerCase('vi').includes(q),
        )
        return lessonMatches || quizMatches
      })
      if (chapterMatches) return chapter
      if (matchedLessons.length > 0) {
        return { ...chapter, lessons: matchedLessons }
      }
      return null
    })
    .filter((item): item is Chapter => item !== null)
})

const allExpanded = computed(() => {
  if (!chapters.value.length) return true
  return chapters.value.every(chapter => !collapsedChapterIds.value.has(chapter.id))
})

watch(
  () => props.courseId,
  (id) => {
    searchQuery.value = ''
    collapsedChapterIds.value = new Set()
    if (Number.isFinite(id) && id > 0) {
      void chaptersStore.loadCourseChapters(id)
    }
  },
  { immediate: true },
)

function isChapterExpanded(chapterId: number): boolean {
  if (isSearchActive.value) return true
  return !collapsedChapterIds.value.has(chapterId)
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

function toggleAllChapters() {
  if (allExpanded.value) {
    collapsedChapterIds.value = new Set(chapters.value.map(chapter => chapter.id))
  } else {
    collapsedChapterIds.value = new Set()
  }
}

function openCreateChapter() {
  if (props.readonly) return
  chaptersStore.clearError()
  editingChapter.value = null
  chapterDialogOpen.value = true
}

function openEditChapter(chapter: Chapter) {
  if (props.readonly) return
  chaptersStore.clearError()
  editingChapter.value = chapter
  chapterDialogOpen.value = true
}

function closeChapterDialog() {
  if (chaptersStore.submitting) return
  chapterDialogOpen.value = false
  editingChapter.value = null
  chaptersStore.clearError()
}

async function handleChapterSubmit(input: ChapterFormInput) {
  if (editingChapter.value) {
    const updated = await chaptersStore.updateChapter(
      props.courseId,
      editingChapter.value.id,
      input,
    )
    if (!updated) return
  } else {
    const created = await chaptersStore.createChapter(props.courseId, input)
    if (!created) return
    const next = new Set(collapsedChapterIds.value)
    next.delete(created.id)
    collapsedChapterIds.value = next
  }

  chapterDialogOpen.value = false
  editingChapter.value = null
}

function openCreateLesson(chapterId?: number) {
  if (props.readonly) return
  const resolvedChapterId = chapterId ?? chapters.value[0]?.id ?? 0
  if (!resolvedChapterId) {
    openCreateChapter()
    return
  }
  chaptersStore.clearError()
  editingLesson.value = null
  defaultLessonChapterId.value = resolvedChapterId
  lessonDialogOpen.value = true
}

function openEditLesson(lesson: Lesson) {
  if (props.readonly) return
  chaptersStore.clearError()
  editingLesson.value = lesson
  defaultLessonChapterId.value = lesson.chapterId
  lessonDialogOpen.value = true
}

function closeLessonDialog() {
  if (chaptersStore.submitting) return
  lessonDialogOpen.value = false
  editingLesson.value = null
  chaptersStore.clearError()
}

async function handleLessonSubmit(input: LessonFormInput) {
  if (editingLesson.value) {
    const updated = await chaptersStore.updateLesson(props.courseId, editingLesson.value.id, input)
    if (!updated) return
    quizStore.syncLessonQuizMetadata(props.courseId, updated.id, updated.lessonName)
  } else {
    const created = await chaptersStore.createLesson(props.courseId, input)
    if (!created) return
    const next = new Set(collapsedChapterIds.value)
    next.delete(created.chapterId)
    collapsedChapterIds.value = next
  }

  lessonDialogOpen.value = false
  editingLesson.value = null
}

async function handleDuplicateLesson(chapterId: number, lesson: Lesson) {
  if (props.readonly || chaptersStore.submitting) return
  await chaptersStore.duplicateLesson(props.courseId, chapterId, lesson.id)
}

function handleCreateQuiz(lesson: Lesson) {
  if (props.readonly) return
  const course = coursesStore.getCourse(props.courseId)
  const authorName = [authStore.account?.firstName, authStore.account?.lastName]
    .filter(Boolean)
    .join(' ')
    .trim()
  const created = quizStore.createLessonQuiz({
    courseId: props.courseId,
    lessonId: lesson.id,
    courseTitle: course?.title,
    lessonName: lesson.lessonName,
    authorName: authorName || undefined,
  })
  void router.push({
    name: 'quiz-editor',
    params: { quizId: created.id },
    query: {
      returnTo: 'course',
      courseId: String(props.courseId),
      lessonId: String(lesson.id),
    },
  })
}

function handleEditQuiz(quiz: QuizItem, lesson: Lesson) {
  void router.push({
    name: 'quiz-editor',
    params: { quizId: quiz.id },
    query: {
      returnTo: 'course',
      courseId: String(props.courseId),
      lessonId: String(lesson.id),
    },
  })
}

function handlePreviewQuiz(quiz: QuizItem, lesson: Lesson) {
  void router.push({
    name: 'quiz-detail',
    params: { quizId: quiz.id },
    query: {
      returnTo: 'course',
      courseId: String(props.courseId),
      lessonId: String(lesson.id),
    },
  })
}

function requestDeleteChapter(chapter: Chapter) {
  if (props.readonly) return
  chaptersStore.clearError()
  deleteTarget.value = { kind: 'chapter', chapter }
}

function requestDeleteLesson(chapterId: number, lesson: Lesson) {
  if (props.readonly) return
  chaptersStore.clearError()
  deleteTarget.value = { kind: 'lesson', chapterId, lesson }
}

function requestDeleteQuiz(quiz: QuizItem) {
  if (props.readonly) return
  deleteTarget.value = { kind: 'quiz', quiz }
}

function closeDeleteDialog() {
  if (chaptersStore.submitting) return
  deleteTarget.value = null
  chaptersStore.clearError()
}

async function confirmDelete() {
  if (!deleteTarget.value || chaptersStore.submitting) return

  if (deleteTarget.value.kind === 'chapter') {
    const lessonIds = deleteTarget.value.chapter.lessons.map(lesson => lesson.id)
    const deleted = await chaptersStore.deleteChapter(props.courseId, deleteTarget.value.chapter.id)
    if (!deleted) return
    quizStore.deleteQuizzesByLessons(props.courseId, lessonIds)
  } else if (deleteTarget.value.kind === 'lesson') {
    const deleted = await chaptersStore.deleteLesson(
      props.courseId,
      deleteTarget.value.chapterId,
      deleteTarget.value.lesson.id,
    )
    if (!deleted) return
    quizStore.deleteQuizzesByLesson(props.courseId, deleteTarget.value.lesson.id)
  } else {
    quizStore.deleteQuiz(deleteTarget.value.quiz.id)
  }

  deleteTarget.value = null
}

async function handleMoveChapter(chapterId: number, direction: 'up' | 'down') {
  if (props.readonly || isSearchActive.value || chaptersStore.submitting) return
  await chaptersStore.moveChapter(props.courseId, chapterId, direction)
}

async function handleMoveLesson(chapterId: number, lessonId: number, direction: 'up' | 'down') {
  if (props.readonly || isSearchActive.value || chaptersStore.submitting) return
  await chaptersStore.moveLesson(props.courseId, chapterId, lessonId, direction)
}

function onChapterDragStart(chapterIndex: number, event: DragEvent) {
  if (props.readonly || isSearchActive.value || chaptersStore.submitting) return
  dragPayload.value = { kind: 'chapter', chapterIndex }
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', `chapter:${chapterIndex}`)
  }
}

function onChapterDragOver(chapterIndex: number) {
  if (dragPayload.value?.kind !== 'chapter') return
  chapterDropIndex.value = chapterIndex
}

async function onChapterDrop(targetIndex: number) {
  const payload = dragPayload.value
  resetDragState()
  if (payload?.kind === 'chapter') {
    await chaptersStore.reorderChapters(props.courseId, payload.chapterIndex, targetIndex)
  }
}

function onLessonDragStart(chapterId: number, lessonId: number, event: DragEvent) {
  if (props.readonly || isSearchActive.value || chaptersStore.submitting) return
  dragPayload.value = { kind: 'lesson', fromChapterId: chapterId, lessonId }
  if (event.dataTransfer) {
    event.dataTransfer.effectAllowed = 'move'
    event.dataTransfer.setData('text/plain', `lesson:${chapterId}:${lessonId}`)
  }
}

function onLessonDragOver(_chapterId: number, lessonId: number | null) {
  if (dragPayload.value?.kind !== 'lesson') return
  lessonDropTargetId.value = lessonId
}

async function onLessonDrop(targetChapterId: number, targetIndex: number) {
  const payload = dragPayload.value
  resetDragState()
  if (payload?.kind === 'lesson') {
    await chaptersStore.reorderLesson(
      props.courseId,
      payload.fromChapterId,
      payload.lessonId,
      targetChapterId,
      targetIndex,
    )
  }
}

function resetDragState() {
  dragPayload.value = null
  chapterDropIndex.value = null
  lessonDropTargetId.value = null
}
</script>

<template>
  <div class="ch-panel">
    <div class="ch-panel-header">
      <div>
        <span class="section-kicker">Cấu trúc bài giảng</span>
        <h2>Chương &amp; Bài học</h2>
        <p>Tổ chức khóa học thành các chương rõ ràng, gắn video bài giảng và tài liệu học tập.</p>
      </div>

      <div v-if="!readonly" class="ch-header-cta">
        <button
          v-if="chapters.length > 0"
          type="button"
          class="btn btn-outline-brand"
          :disabled="chaptersStore.submitting"
          @click="openCreateLesson()"
        >
          <Plus :size="16" /> Thêm bài học
        </button>
        <button
          type="button"
          class="btn btn-brand"
          :disabled="chaptersStore.submitting"
          @click="openCreateChapter"
        >
          <FolderPlus :size="16" /> Thêm chương mới
        </button>
      </div>
    </div>

    <div
      v-if="chaptersStore.error && !chapterDialogOpen && !lessonDialogOpen && !deleteTarget"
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

    <div v-if="readonly" class="ch-readonly-banner" role="status">
      <Lock :size="17" />
      <div>
        <strong>Chế độ chỉ xem trong thời gian chờ kiểm duyệt</strong>
        <span>Khóa học đang chờ quản trị viên duyệt. Bạn có thể xem trước bài học nhưng chưa thể thêm, sửa hoặc sắp xếp lại nội dung.</span>
      </div>
    </div>

    <div v-else-if="!isLoadingInitial && !hasEnoughLessons" class="warning-banner" role="status">
      <AlertTriangle :size="18" />
      <div>
        <strong>Chưa đủ số bài học tối thiểu ({{ stats.lessonCount }}/{{ minLessonsForReview }})</strong>
        <span>
          Cần tạo thêm ít nhất <strong>{{ minLessonsForReview - stats.lessonCount }} bài học</strong> để mở khóa nút gửi phê duyệt khóa học.
        </span>
      </div>
    </div>

    <div v-else-if="!isLoadingInitial" class="ch-ready-banner" role="status">
      <CheckCircle2 :size="18" />
      <div>
        <strong>Đã đủ số lượng bài học tối thiểu ({{ stats.lessonCount }} bài học)</strong>
        <span>Bạn có thể tiếp tục bổ sung thêm nội dung hoặc gửi khóa học cho quản trị viên kiểm duyệt.</span>
      </div>
    </div>

    <!-- Summary Metrics -->
    <div class="ch-stats-strip">
      <div class="ch-stat-pill">
        <span class="ch-stat-icon indigo"><Layers :size="16" /></span>
        <div>
          <small>Chương học</small>
          <strong>{{ stats.chapterCount }}</strong>
        </div>
      </div>
      <div class="ch-stat-pill">
        <span class="ch-stat-icon violet"><BookOpen :size="16" /></span>
        <div>
          <small>Bài học</small>
          <strong>{{ stats.lessonCount }}</strong>
        </div>
      </div>
      <div class="ch-stat-pill">
        <span class="ch-stat-icon emerald"><Video :size="16" /></span>
        <div>
          <small>Video bài giảng</small>
          <strong>{{ stats.videoCount }}</strong>
        </div>
      </div>
      <div class="ch-stat-pill">
        <span class="ch-stat-icon amber"><FileText :size="16" /></span>
        <div>
          <small>Tài liệu đính kèm</small>
          <strong>{{ stats.documentCount }}</strong>
        </div>
      </div>
      <div class="ch-stat-pill">
        <span class="ch-stat-icon teal"><ListChecks :size="16" /></span>
        <div>
          <small>Quiz bài tập</small>
          <strong>{{ quizCount }}</strong>
        </div>
      </div>
    </div>

    <!-- Toolbar -->
    <div v-if="chapters.length > 0" class="ch-toolbar">
      <div class="ch-search-box">
        <Search :size="15" />
        <input
          v-model="searchQuery"
          type="text"
          placeholder="Tìm nhanh theo tên chương hoặc bài học..."
          aria-label="Tìm kiếm chương và bài học"
        />
        <button
          v-if="searchQuery"
          type="button"
          class="ch-search-clear"
          aria-label="Xóa từ khóa"
          @click="searchQuery = ''"
        >
          <X :size="14" />
        </button>
      </div>

      <button
        type="button"
        class="btn btn-outline-brand ch-expand-btn"
        @click="toggleAllChapters"
      >
        <component :is="allExpanded ? ChevronsDownUp : ChevronsUpDown" :size="15" />
        {{ allExpanded ? 'Thu gọn tất cả' : 'Mở rộng tất cả' }}
      </button>
    </div>

    <!-- Loading state -->
    <div v-if="isLoadingInitial" class="ch-empty-state">
      <div class="ch-empty-icon">
        <RefreshCw :size="26" class="spinning" />
      </div>
      <h3>Đang tải cấu trúc chương &amp; bài học...</h3>
      <p>Hệ thống đang đồng bộ danh sách chương, bài học và tài nguyên từ máy chủ.</p>
    </div>

    <!-- Empty state -->
    <div v-else-if="chapters.length === 0" class="ch-empty-state">
      <div class="ch-empty-icon">
        <Layers :size="28" />
      </div>
      <h3>Bắt đầu xây dựng nội dung khóa học</h3>
      <p>
        Tạo chương học đầu tiên, sau đó thêm bài học kèm video (YouTube, tải lên Cloudinary hoặc liên kết ngoài) và tài liệu đính kèm cho học viên.
      </p>
      <button
        v-if="!readonly"
        type="button"
        class="btn btn-brand"
        @click="openCreateChapter"
      >
        <FolderPlus :size="16" /> Tạo chương đầu tiên
      </button>
    </div>

    <!-- Search empty state -->
    <div v-else-if="filteredChapters.length === 0" class="ch-empty-state compact">
      <h3>Không tìm thấy chương hoặc bài học phù hợp</h3>
      <p>Thử tìm với từ khóa khác hoặc xóa bộ lọc tìm kiếm hiện tại.</p>
      <button type="button" class="btn btn-outline-brand" @click="searchQuery = ''">
        Xóa từ khóa tìm kiếm
      </button>
    </div>

    <!-- Chapter accordion list -->
    <div v-else class="ch-list">
      <ChapterAccordionCard
        v-for="(chapter, index) in filteredChapters"
        :key="chapter.id"
        :course-id="courseId"
        :chapter="chapter"
        :chapter-index="index"
        :total-chapters="filteredChapters.length"
        :expanded="isChapterExpanded(chapter.id)"
        :readonly="readonly"
        :busy="chaptersStore.submitting"
        :search-active="isSearchActive"
        :is-chapter-drop-target="chapterDropIndex === index"
        :lesson-drop-target-id="lessonDropTargetId"
        :lesson-quizzes-map="lessonQuizzesMap"
        @toggle="toggleChapter"
        @edit-chapter="openEditChapter"
        @delete-chapter="requestDeleteChapter"
        @move-chapter="handleMoveChapter"
        @add-lesson="openCreateLesson"
        @edit-lesson="openEditLesson"
        @duplicate-lesson="handleDuplicateLesson"
        @delete-lesson="requestDeleteLesson"
        @move-lesson="handleMoveLesson"
        @create-quiz="handleCreateQuiz"
        @edit-quiz="handleEditQuiz"
        @preview-quiz="handlePreviewQuiz"
        @delete-quiz="requestDeleteQuiz"
        @chapter-drag-start="onChapterDragStart"
        @chapter-drag-over="onChapterDragOver"
        @chapter-drop="onChapterDrop"
        @lesson-drag-start="onLessonDragStart"
        @lesson-drag-over="onLessonDragOver"
        @lesson-drop="onLessonDrop"
        @drag-end="resetDragState"
      />
    </div>

    <!-- Dialogs -->
    <ChapterFormDialog
      :open="chapterDialogOpen"
      :chapter="editingChapter"
      :chapter-count="chapters.length"
      :submitting="chaptersStore.submitting"
      :error="chaptersStore.error"
      :field-errors="chaptersStore.fieldErrors"
      @close="closeChapterDialog"
      @submit="handleChapterSubmit"
    />

    <LessonFormDialog
      :open="lessonDialogOpen"
      :course-id="courseId"
      :chapters="chapters"
      :default-chapter-id="defaultLessonChapterId"
      :lesson="editingLesson"
      :submitting="chaptersStore.submitting"
      :error="chaptersStore.error"
      :field-errors="chaptersStore.fieldErrors"
      @close="closeLessonDialog"
      @submit="handleLessonSubmit"
    />

    <Teleport to="body">
      <div
        v-if="deleteTarget"
        class="dialog-backdrop"
        role="presentation"
        @mousedown.self="closeDeleteDialog"
      >
        <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="ch-delete-title">
          <div class="dialog-icon danger">
            <Trash2 :size="21" />
          </div>
          <h2 id="ch-delete-title">
            {{
              deleteTarget.kind === 'chapter'
                ? 'Xóa chương học này?'
                : deleteTarget.kind === 'lesson'
                  ? 'Xóa bài học này?'
                  : 'Xóa bài Quiz này?'
            }}
          </h2>
          <p v-if="deleteTarget.kind === 'chapter'">
            Chương <strong>“{{ deleteTarget.chapter.chapterName }}”</strong>
            <template v-if="deleteTarget.chapter.lessons.length > 0">
              và toàn bộ <strong>{{ deleteTarget.chapter.lessons.length }} bài học</strong> bên trong
            </template>
            sẽ bị xóa khỏi khóa học.
          </p>
          <p v-else-if="deleteTarget.kind === 'lesson'">
            Bài học <strong>“{{ deleteTarget.lesson.lessonName }}”</strong> cùng video, tài liệu và các bài Quiz đính kèm sẽ bị xóa khỏi chương.
          </p>
          <p v-else>
            Bài Quiz <strong>“{{ deleteTarget.quiz.settings.title }}”</strong>
            <template v-if="deleteTarget.quiz.slides.length > 0">
              ({{ deleteTarget.quiz.slides.length }} câu hỏi)
            </template>
            sẽ bị xóa khỏi bài học này.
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
              @click="confirmDelete"
            >
              {{ chaptersStore.submitting ? 'Đang xóa...' : 'Xác nhận xóa' }}
            </button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

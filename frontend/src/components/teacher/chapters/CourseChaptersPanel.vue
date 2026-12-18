<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  ChevronsDownUp,
  ChevronsUpDown,
  FileText,
  FolderPlus,
  Layers,
  Lock,
  Plus,
  Search,
  Trash2,
  Video,
  X,
} from 'lucide-vue-next'
import { useTeacherChaptersStore } from '../../../stores/teacherChapters'
import type { Chapter, ChapterFormInput, Lesson, LessonFormInput } from '../../../models/chapter'
import ChapterAccordionCard from './ChapterAccordionCard.vue'
import ChapterFormDialog from './ChapterFormDialog.vue'
import LessonFormDialog from './LessonFormDialog.vue'

type DragPayload =
  | { kind: 'chapter'; chapterIndex: number }
  | { kind: 'lesson'; fromChapterId: number; lessonId: number }

type DeleteTarget =
  | { kind: 'chapter'; chapter: Chapter }
  | { kind: 'lesson'; chapterId: number; lesson: Lesson }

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

const chaptersStore = useTeacherChaptersStore()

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
const hasEnoughLessons = computed(() => stats.value.lessonCount >= props.minLessonsForReview)

const normalizedQuery = computed(() => searchQuery.value.trim().toLocaleLowerCase('vi'))
const isSearchActive = computed(() => normalizedQuery.value.length > 0)

const filteredChapters = computed(() => {
  if (!isSearchActive.value) return chapters.value
  const q = normalizedQuery.value
  return chapters.value
    .map((chapter) => {
      const chapterMatches = chapter.chapterName.toLocaleLowerCase('vi').includes(q)
      const matchedLessons = chapter.lessons.filter(lesson =>
        `${lesson.lessonName} ${lesson.description}`.toLocaleLowerCase('vi').includes(q),
      )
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
  () => {
    searchQuery.value = ''
    collapsedChapterIds.value = new Set()
  },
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
  editingChapter.value = null
  chapterDialogOpen.value = true
}

function openEditChapter(chapter: Chapter) {
  if (props.readonly) return
  editingChapter.value = chapter
  chapterDialogOpen.value = true
}

function handleChapterSubmit(input: ChapterFormInput) {
  if (editingChapter.value) {
    chaptersStore.updateChapter(props.courseId, editingChapter.value.id, input)
  } else {
    const created = chaptersStore.createChapter(props.courseId, input)
    if (created) {
      const next = new Set(collapsedChapterIds.value)
      next.delete(created.id)
      collapsedChapterIds.value = next
    }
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
  editingLesson.value = null
  defaultLessonChapterId.value = resolvedChapterId
  lessonDialogOpen.value = true
}

function openEditLesson(lesson: Lesson) {
  if (props.readonly) return
  editingLesson.value = lesson
  defaultLessonChapterId.value = lesson.chapterId
  lessonDialogOpen.value = true
}

function handleLessonSubmit(input: LessonFormInput) {
  if (editingLesson.value) {
    chaptersStore.updateLesson(props.courseId, editingLesson.value.id, input)
  } else {
    chaptersStore.createLesson(props.courseId, input)
    const next = new Set(collapsedChapterIds.value)
    next.delete(input.chapterId)
    collapsedChapterIds.value = next
  }
  lessonDialogOpen.value = false
  editingLesson.value = null
}

function handleDuplicateLesson(chapterId: number, lesson: Lesson) {
  if (props.readonly) return
  chaptersStore.duplicateLesson(props.courseId, chapterId, lesson.id)
}

function requestDeleteChapter(chapter: Chapter) {
  if (props.readonly) return
  deleteTarget.value = { kind: 'chapter', chapter }
}

function requestDeleteLesson(chapterId: number, lesson: Lesson) {
  if (props.readonly) return
  deleteTarget.value = { kind: 'lesson', chapterId, lesson }
}

function confirmDelete() {
  if (!deleteTarget.value) return
  if (deleteTarget.value.kind === 'chapter') {
    chaptersStore.deleteChapter(props.courseId, deleteTarget.value.chapter.id)
  } else {
    chaptersStore.deleteLesson(
      props.courseId,
      deleteTarget.value.chapterId,
      deleteTarget.value.lesson.id,
    )
  }
  deleteTarget.value = null
}

function handleMoveChapter(chapterId: number, direction: 'up' | 'down') {
  if (props.readonly || isSearchActive.value) return
  chaptersStore.moveChapter(props.courseId, chapterId, direction)
}

function handleMoveLesson(chapterId: number, lessonId: number, direction: 'up' | 'down') {
  if (props.readonly || isSearchActive.value) return
  chaptersStore.moveLesson(props.courseId, chapterId, lessonId, direction)
}

function onChapterDragStart(chapterIndex: number, event: DragEvent) {
  if (props.readonly || isSearchActive.value) return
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

function onChapterDrop(targetIndex: number) {
  if (dragPayload.value?.kind === 'chapter') {
    chaptersStore.reorderChapters(props.courseId, dragPayload.value.chapterIndex, targetIndex)
  }
  resetDragState()
}

function onLessonDragStart(chapterId: number, lessonId: number, event: DragEvent) {
  if (props.readonly || isSearchActive.value) return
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

function onLessonDrop(targetChapterId: number, targetIndex: number) {
  if (dragPayload.value?.kind === 'lesson') {
    chaptersStore.reorderLesson(
      props.courseId,
      dragPayload.value.fromChapterId,
      dragPayload.value.lessonId,
      targetChapterId,
      targetIndex,
    )
  }
  resetDragState()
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
          @click="openCreateLesson()"
        >
          <Plus :size="16" /> Thêm bài học
        </button>
        <button type="button" class="btn btn-brand" @click="openCreateChapter">
          <FolderPlus :size="16" /> Thêm chương mới
        </button>
      </div>
    </div>

    <div v-if="readonly" class="ch-readonly-banner" role="status">
      <Lock :size="17" />
      <div>
        <strong>Chế độ chỉ xem trong thời gian chờ kiểm duyệt</strong>
        <span>Khóa học đang chờ quản trị viên duyệt. Bạn có thể xem trước bài học nhưng chưa thể thêm, sửa hoặc sắp xếp lại nội dung.</span>
      </div>
    </div>

    <div v-else-if="!hasEnoughLessons" class="warning-banner" role="status">
      <AlertTriangle :size="18" />
      <div>
        <strong>Chưa đủ số bài học tối thiểu ({{ stats.lessonCount }}/{{ minLessonsForReview }})</strong>
        <span>
          Cần tạo thêm ít nhất <strong>{{ minLessonsForReview - stats.lessonCount }} bài học</strong> để mở khóa nút gửi phê duyệt khóa học.
        </span>
      </div>
    </div>

    <div v-else class="ch-ready-banner" role="status">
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

    <!-- Empty state -->
    <div v-if="chapters.length === 0" class="ch-empty-state">
      <div class="ch-empty-icon">
        <Layers :size="28" />
      </div>
      <h3>Bắt đầu xây dựng nội dung khóa học</h3>
      <p>
        Tạo chương học đầu tiên, sau đó thêm bài học kèm video (YouTube, tải tệp hoặc liên kết ngoài) và tài liệu đính kèm cho học viên.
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
        :search-active="isSearchActive"
        :is-chapter-drop-target="chapterDropIndex === index"
        :lesson-drop-target-id="lessonDropTargetId"
        @toggle="toggleChapter"
        @edit-chapter="openEditChapter"
        @delete-chapter="requestDeleteChapter"
        @move-chapter="handleMoveChapter"
        @add-lesson="openCreateLesson"
        @edit-lesson="openEditLesson"
        @duplicate-lesson="handleDuplicateLesson"
        @delete-lesson="requestDeleteLesson"
        @move-lesson="handleMoveLesson"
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
      @close="chapterDialogOpen = false; editingChapter = null"
      @submit="handleChapterSubmit"
    />

    <LessonFormDialog
      :open="lessonDialogOpen"
      :chapters="chapters"
      :default-chapter-id="defaultLessonChapterId"
      :lesson="editingLesson"
      @close="lessonDialogOpen = false; editingLesson = null"
      @submit="handleLessonSubmit"
    />

    <Teleport to="body">
      <div
        v-if="deleteTarget"
        class="dialog-backdrop"
        role="presentation"
        @mousedown.self="deleteTarget = null"
      >
        <div class="dialog-card" role="alertdialog" aria-modal="true" aria-labelledby="ch-delete-title">
          <div class="dialog-icon danger">
            <Trash2 :size="21" />
          </div>
          <h2 id="ch-delete-title">
            {{ deleteTarget.kind === 'chapter' ? 'Xóa chương học này?' : 'Xóa bài học này?' }}
          </h2>
          <p v-if="deleteTarget.kind === 'chapter'">
            Chương <strong>“{{ deleteTarget.chapter.chapterName }}”</strong>
            <template v-if="deleteTarget.chapter.lessons.length > 0">
              và toàn bộ <strong>{{ deleteTarget.chapter.lessons.length }} bài học</strong> bên trong
            </template>
            sẽ bị xóa khỏi khóa học.
          </p>
          <p v-else>
            Bài học <strong>“{{ deleteTarget.lesson.lessonName }}”</strong> cùng video và tài liệu đính kèm sẽ bị xóa khỏi chương.
          </p>
          <div class="dialog-actions">
            <button type="button" class="btn ghost-btn" @click="deleteTarget = null">Hủy</button>
            <button type="button" class="btn danger-btn" @click="confirmDelete">Xác nhận xóa</button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

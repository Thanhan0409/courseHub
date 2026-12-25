<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink } from 'vue-router'
import {
  ArrowDown,
  ArrowUp,
  ChevronDown,
  Copy,
  Eye,
  FileText,
  GripVertical,
  HelpCircle,
  ListChecks,
  Paperclip,
  Pencil,
  Play,
  PlayCircle,
  Plus,
  Sparkles,
  Trash2,
  Video,
} from 'lucide-vue-next'
import type { Chapter, Lesson } from '../../../models/chapter'
import type { QuizItem } from '../../../models/quiz'
import { getDocumentResources, getPrimaryVideoResource, providerLabel } from '../../../utils/lessonMedia'

const props = withDefaults(
  defineProps<{
    courseId: number
    chapter: Chapter
    chapterIndex: number
    totalChapters: number
    expanded: boolean
    readonly?: boolean
    busy?: boolean
    searchActive?: boolean
    isChapterDropTarget?: boolean
    lessonDropTargetId?: number | null
    lessonQuizzesMap?: Record<number, QuizItem[]>
  }>(),
  {
    readonly: false,
    busy: false,
    searchActive: false,
    isChapterDropTarget: false,
    lessonDropTargetId: null,
    lessonQuizzesMap: () => ({}),
  },
)

const emit = defineEmits<{
  toggle: [chapterId: number]
  editChapter: [chapter: Chapter]
  deleteChapter: [chapter: Chapter]
  moveChapter: [chapterId: number, direction: 'up' | 'down']
  addLesson: [chapterId: number]
  editLesson: [lesson: Lesson]
  duplicateLesson: [chapterId: number, lesson: Lesson]
  deleteLesson: [chapterId: number, lesson: Lesson]
  moveLesson: [chapterId: number, lessonId: number, direction: 'up' | 'down']
  createQuiz: [lesson: Lesson]
  editQuiz: [quiz: QuizItem, lesson: Lesson]
  previewQuiz: [quiz: QuizItem, lesson: Lesson]
  deleteQuiz: [quiz: QuizItem]
  chapterDragStart: [chapterIndex: number, event: DragEvent]
  chapterDragOver: [chapterIndex: number, event: DragEvent]
  chapterDrop: [chapterIndex: number, event: DragEvent]
  lessonDragStart: [chapterId: number, lessonId: number, event: DragEvent]
  lessonDragOver: [chapterId: number, lessonId: number | null, event: DragEvent]
  lessonDrop: [chapterId: number, targetIndex: number, event: DragEvent]
  dragEnd: []
}>()

const collapsedQuizLessonIds = ref<Set<number>>(new Set())

const chapterNumber = computed(() => String(props.chapterIndex + 1).padStart(2, '0'))
const canDrag = computed(() => !props.readonly && !props.busy && !props.searchActive)

function lessonHasVideo(lesson: Lesson) {
  return getPrimaryVideoResource(lesson.resources)
}

function lessonDocCount(lesson: Lesson) {
  return getDocumentResources(lesson.resources).length
}

function isDocumentOnlyLesson(lesson: Lesson): boolean {
  return !lessonHasVideo(lesson) && lessonDocCount(lesson) > 0
}

function getLessonQuizzes(lessonId: number): QuizItem[] {
  return props.lessonQuizzesMap[lessonId] ?? []
}

function isLessonQuizExpanded(lessonId: number): boolean {
  if (props.searchActive) return true
  return !collapsedQuizLessonIds.value.has(lessonId)
}

function toggleLessonQuizzes(lessonId: number) {
  const next = new Set(collapsedQuizLessonIds.value)
  if (next.has(lessonId)) {
    next.delete(lessonId)
  } else {
    next.add(lessonId)
  }
  collapsedQuizLessonIds.value = next
}
</script>

<template>
  <article
    class="ch-card"
    :class="{ 'is-drop-target': isChapterDropTarget }"
    @dragover.prevent="emit('chapterDragOver', chapterIndex, $event)"
    @drop.prevent="emit('chapterDrop', chapterIndex, $event)"
  >
    <header
      class="ch-card-head"
      :draggable="canDrag"
      @dragstart="emit('chapterDragStart', chapterIndex, $event)"
      @dragend="emit('dragEnd')"
    >
      <div class="ch-card-head-left">
        <span
          v-if="canDrag"
          class="ch-drag-handle"
          title="Kéo để sắp xếp thứ tự chương"
          aria-hidden="true"
        >
          <GripVertical :size="16" />
        </span>

        <button
          type="button"
          class="ch-toggle-btn"
          :aria-expanded="expanded"
          @click="emit('toggle', chapter.id)"
        >
          <span class="ch-order-badge">Chương {{ chapterNumber }}</span>
          <strong class="ch-card-title">{{ chapter.chapterName }}</strong>
          <span class="ch-lesson-pill">{{ chapter.lessons.length }} bài học</span>
          <ChevronDown :size="16" class="ch-chevron" :class="{ rotated: expanded }" />
        </button>
      </div>

      <div v-if="!readonly" class="ch-card-actions">
        <button
          type="button"
          class="ch-icon-btn"
          title="Chuyển chương lên"
          aria-label="Chuyển chương lên"
          :disabled="chapterIndex === 0 || searchActive || busy"
          @click="emit('moveChapter', chapter.id, 'up')"
        >
          <ArrowUp :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn"
          title="Chuyển chương xuống"
          aria-label="Chuyển chương xuống"
          :disabled="chapterIndex === totalChapters - 1 || searchActive || busy"
          @click="emit('moveChapter', chapter.id, 'down')"
        >
          <ArrowDown :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn"
          title="Đổi tên chương"
          aria-label="Đổi tên chương"
          :disabled="busy"
          @click="emit('editChapter', chapter)"
        >
          <Pencil :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn danger"
          title="Xóa chương"
          aria-label="Xóa chương"
          :disabled="busy"
          @click="emit('deleteChapter', chapter)"
        >
          <Trash2 :size="15" />
        </button>
      </div>
    </header>

    <div
      v-if="expanded"
      class="ch-card-body"
      @dragover.prevent.stop="emit('lessonDragOver', chapter.id, null, $event)"
      @drop.prevent.stop="emit('lessonDrop', chapter.id, chapter.lessons.length, $event)"
    >
      <div v-if="chapter.lessons.length" class="ch-lesson-list">
        <div
          v-for="(lesson, lessonIndex) in chapter.lessons"
          :key="lesson.id"
          class="ch-lesson-block"
          :class="{ 'is-lesson-drop': lessonDropTargetId === lesson.id }"
          :draggable="canDrag"
          @dragstart.stop="emit('lessonDragStart', chapter.id, lesson.id, $event)"
          @dragover.prevent.stop="emit('lessonDragOver', chapter.id, lesson.id, $event)"
          @drop.prevent.stop="emit('lessonDrop', chapter.id, lessonIndex, $event)"
          @dragend="emit('dragEnd')"
        >
          <div class="ch-lesson-row" :class="{ 'has-quizzes': getLessonQuizzes(lesson.id).length > 0 }">
            <div class="ch-lesson-main">
              <span
                v-if="canDrag"
                class="ch-drag-handle subtle"
                title="Kéo để sắp xếp hoặc chuyển chương"
                aria-hidden="true"
              >
                <GripVertical :size="15" />
              </span>

              <span class="ch-lesson-order">{{ String(lessonIndex + 1).padStart(2, '0') }}</span>

              <span
                class="ch-lesson-type-icon"
                :class="isDocumentOnlyLesson(lesson) ? 'document' : 'video'"
              >
                <component :is="isDocumentOnlyLesson(lesson) ? FileText : Video" :size="15" />
              </span>

              <div class="ch-lesson-copy">
                <RouterLink
                  :to="{ name: 'teacher-lesson-detail', params: { courseId, lessonId: lesson.id } }"
                  class="ch-lesson-title-link"
                >
                  {{ lesson.lessonName }}
                </RouterLink>

                <div class="ch-lesson-meta-tags">
                  <span v-if="lesson.isPreview" class="ch-meta-chip preview">
                    <Sparkles :size="11" /> Học thử
                  </span>
                  <span v-if="lessonHasVideo(lesson)" class="ch-meta-chip video">
                    <PlayCircle :size="11" /> {{ providerLabel(lessonHasVideo(lesson)!.provider) }}
                  </span>
                  <span v-else-if="lessonDocCount(lesson) === 0" class="ch-meta-chip muted">
                    Chưa gắn video
                  </span>
                  <span v-if="lessonDocCount(lesson) > 0" class="ch-meta-chip doc">
                    <Paperclip :size="11" /> {{ lessonDocCount(lesson) }} tài liệu
                  </span>
                  <button
                    v-if="getLessonQuizzes(lesson.id).length > 0"
                    type="button"
                    class="ch-meta-chip quiz ch-meta-chip-btn"
                    :aria-expanded="isLessonQuizExpanded(lesson.id)"
                    title="Ẩn/hiện danh sách Quiz của bài học"
                    @click.stop="toggleLessonQuizzes(lesson.id)"
                  >
                    <ListChecks :size="11" />
                    {{ getLessonQuizzes(lesson.id).length }} Quiz
                    <ChevronDown
                      :size="11"
                      class="ch-quiz-chip-chevron"
                      :class="{ rotated: isLessonQuizExpanded(lesson.id) }"
                    />
                  </button>
                </div>
              </div>
            </div>

            <div class="ch-lesson-actions">
              <button
                v-if="!readonly"
                type="button"
                class="ch-quiz-create-btn"
                title="Tạo Quiz cho bài học này"
                @click.stop="emit('createQuiz', lesson)"
              >
                <HelpCircle :size="13" />
                <span>Tạo quiz</span>
              </button>

              <RouterLink
                :to="{ name: 'teacher-lesson-detail', params: { courseId, lessonId: lesson.id } }"
                class="ch-icon-btn"
                title="Xem chi tiết bài học"
                aria-label="Xem chi tiết bài học"
              >
                <Eye :size="15" />
              </RouterLink>

              <template v-if="!readonly">
                <button
                  type="button"
                  class="ch-icon-btn"
                  title="Chỉnh sửa bài học"
                  aria-label="Chỉnh sửa bài học"
                  :disabled="busy"
                  @click="emit('editLesson', lesson)"
                >
                  <Pencil :size="15" />
                </button>
                <button
                  type="button"
                  class="ch-icon-btn"
                  title="Nhân bản bài học"
                  aria-label="Nhân bản bài học"
                  :disabled="busy"
                  @click="emit('duplicateLesson', chapter.id, lesson)"
                >
                  <Copy :size="14" />
                </button>
                <button
                  type="button"
                  class="ch-icon-btn"
                  title="Đưa bài học lên"
                  aria-label="Đưa bài học lên"
                  :disabled="lessonIndex === 0 || searchActive || busy"
                  @click="emit('moveLesson', chapter.id, lesson.id, 'up')"
                >
                  <ArrowUp :size="14" />
                </button>
                <button
                  type="button"
                  class="ch-icon-btn"
                  title="Đưa bài học xuống"
                  aria-label="Đưa bài học xuống"
                  :disabled="lessonIndex === chapter.lessons.length - 1 || searchActive || busy"
                  @click="emit('moveLesson', chapter.id, lesson.id, 'down')"
                >
                  <ArrowDown :size="14" />
                </button>
                <button
                  type="button"
                  class="ch-icon-btn danger"
                  title="Xóa bài học"
                  aria-label="Xóa bài học"
                  :disabled="busy"
                  @click="emit('deleteLesson', chapter.id, lesson)"
                >
                  <Trash2 :size="15" />
                </button>
              </template>
            </div>
          </div>

          <!-- Nested Quiz list dropdown underneath the lesson -->
          <div
            v-if="getLessonQuizzes(lesson.id).length > 0 && isLessonQuizExpanded(lesson.id)"
            class="ch-lesson-quiz-branch"
          >
            <div
              v-for="quiz in getLessonQuizzes(lesson.id)"
              :key="quiz.id"
              class="ch-quiz-subrow"
            >
              <div class="ch-quiz-subrow-main">
                <span class="ch-quiz-sub-icon" aria-hidden="true">
                  <ListChecks :size="14" />
                </span>

                <div class="ch-quiz-sub-copy">
                  <button
                    type="button"
                    class="ch-quiz-sub-title"
                    @click="emit('editQuiz', quiz, lesson)"
                  >
                    {{ quiz.settings.title }}
                  </button>
                  <div class="ch-quiz-sub-meta">
                    <span
                      class="ch-meta-chip"
                      :class="quiz.slides.length > 0 ? 'quiz' : 'muted'"
                    >
                      {{ quiz.slides.length > 0 ? `${quiz.slides.length} câu hỏi` : 'Chưa có câu hỏi' }}
                    </span>
                    <span class="ch-meta-chip time">PIN: {{ quiz.pin }}</span>
                    <span v-if="quiz.isAiGenerated" class="ch-meta-chip preview">
                      <Sparkles :size="10" /> AI
                    </span>
                  </div>
                </div>
              </div>

              <div class="ch-quiz-sub-actions">
                <button
                  type="button"
                  class="ch-icon-btn"
                  title="Xem chi tiết / Chơi thử Quiz"
                  aria-label="Xem chi tiết Quiz"
                  @click="emit('previewQuiz', quiz, lesson)"
                >
                  <Play :size="14" />
                </button>
                <button
                  v-if="!readonly"
                  type="button"
                  class="ch-icon-btn"
                  title="Mở trình soạn Quiz"
                  aria-label="Mở trình soạn Quiz"
                  @click="emit('editQuiz', quiz, lesson)"
                >
                  <Pencil :size="14" />
                </button>
                <button
                  v-if="!readonly"
                  type="button"
                  class="ch-icon-btn danger"
                  title="Xóa Quiz"
                  aria-label="Xóa Quiz"
                  @click="emit('deleteQuiz', quiz)"
                >
                  <Trash2 :size="14" />
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="ch-chapter-empty">
        <p>Chương này chưa có bài học nào. {{ readonly ? '' : 'Hãy thêm bài học mới hoặc kéo thả từ chương khác vào đây.' }}</p>
      </div>

      <div v-if="!readonly" class="ch-card-footer">
        <button
          type="button"
          class="ch-add-lesson-btn"
          @click="emit('addLesson', chapter.id)"
        >
          <Plus :size="15" /> Thêm bài học vào chương này
        </button>
      </div>
    </div>
  </article>
</template>

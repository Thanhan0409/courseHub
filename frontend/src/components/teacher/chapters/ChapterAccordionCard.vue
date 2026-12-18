<script setup lang="ts">
import { computed } from 'vue'
import { RouterLink } from 'vue-router'
import {
  ArrowDown,
  ArrowUp,
  ChevronDown,
  Clock3,
  Copy,
  Eye,
  FileText,
  GripVertical,
  Paperclip,
  Pencil,
  PlayCircle,
  Plus,
  Sparkles,
  Trash2,
  Video,
} from 'lucide-vue-next'
import type { Chapter, Lesson } from '../../../models/chapter'
import { getDocumentResources, getPrimaryVideoResource, providerLabel } from '../../../utils/lessonMedia'

const props = withDefaults(
  defineProps<{
    courseId: number
    chapter: Chapter
    chapterIndex: number
    totalChapters: number
    expanded: boolean
    readonly?: boolean
    searchActive?: boolean
    isChapterDropTarget?: boolean
    lessonDropTargetId?: number | null
  }>(),
  {
    readonly: false,
    searchActive: false,
    isChapterDropTarget: false,
    lessonDropTargetId: null,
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
  chapterDragStart: [chapterIndex: number, event: DragEvent]
  chapterDragOver: [chapterIndex: number, event: DragEvent]
  chapterDrop: [chapterIndex: number, event: DragEvent]
  lessonDragStart: [chapterId: number, lessonId: number, event: DragEvent]
  lessonDragOver: [chapterId: number, lessonId: number | null, event: DragEvent]
  lessonDrop: [chapterId: number, targetIndex: number, event: DragEvent]
  dragEnd: []
}>()

const chapterNumber = computed(() => String(props.chapterIndex + 1).padStart(2, '0'))
const canDrag = computed(() => !props.readonly && !props.searchActive)

function lessonHasVideo(lesson: Lesson) {
  return getPrimaryVideoResource(lesson.resources)
}

function lessonDocCount(lesson: Lesson) {
  return getDocumentResources(lesson.resources).length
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
          :disabled="chapterIndex === 0 || searchActive"
          @click="emit('moveChapter', chapter.id, 'up')"
        >
          <ArrowUp :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn"
          title="Chuyển chương xuống"
          aria-label="Chuyển chương xuống"
          :disabled="chapterIndex === totalChapters - 1 || searchActive"
          @click="emit('moveChapter', chapter.id, 'down')"
        >
          <ArrowDown :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn"
          title="Đổi tên chương"
          aria-label="Đổi tên chương"
          @click="emit('editChapter', chapter)"
        >
          <Pencil :size="15" />
        </button>
        <button
          type="button"
          class="ch-icon-btn danger"
          title="Xóa chương"
          aria-label="Xóa chương"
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
          class="ch-lesson-row"
          :class="{ 'is-lesson-drop': lessonDropTargetId === lesson.id }"
          :draggable="canDrag"
          @dragstart.stop="emit('lessonDragStart', chapter.id, lesson.id, $event)"
          @dragover.prevent.stop="emit('lessonDragOver', chapter.id, lesson.id, $event)"
          @drop.prevent.stop="emit('lessonDrop', chapter.id, lessonIndex, $event)"
          @dragend="emit('dragEnd')"
        >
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

            <span class="ch-lesson-type-icon" :class="lesson.primaryType.toLowerCase()">
              <component :is="lesson.primaryType === 'VIDEO' ? Video : FileText" :size="15" />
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
                <span v-else-if="lesson.primaryType === 'VIDEO'" class="ch-meta-chip muted">
                  Chưa gắn video
                </span>
                <span v-if="lessonDocCount(lesson) > 0" class="ch-meta-chip doc">
                  <Paperclip :size="11" /> {{ lessonDocCount(lesson) }} tài liệu
                </span>
                <span v-if="lesson.durationText" class="ch-meta-chip time">
                  <Clock3 :size="11" /> {{ lesson.durationText }}
                </span>
              </div>
            </div>
          </div>

          <div class="ch-lesson-actions">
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
                @click="emit('editLesson', lesson)"
              >
                <Pencil :size="15" />
              </button>
              <button
                type="button"
                class="ch-icon-btn"
                title="Nhân bản bài học"
                aria-label="Nhân bản bài học"
                @click="emit('duplicateLesson', chapter.id, lesson)"
              >
                <Copy :size="14" />
              </button>
              <button
                type="button"
                class="ch-icon-btn"
                title="Đưa bài học lên"
                aria-label="Đưa bài học lên"
                :disabled="lessonIndex === 0 || searchActive"
                @click="emit('moveLesson', chapter.id, lesson.id, 'up')"
              >
                <ArrowUp :size="14" />
              </button>
              <button
                type="button"
                class="ch-icon-btn"
                title="Đưa bài học xuống"
                aria-label="Đưa bài học xuống"
                :disabled="lessonIndex === chapter.lessons.length - 1 || searchActive"
                @click="emit('moveLesson', chapter.id, lesson.id, 'down')"
              >
                <ArrowDown :size="14" />
              </button>
              <button
                type="button"
                class="ch-icon-btn danger"
                title="Xóa bài học"
                aria-label="Xóa bài học"
                @click="emit('deleteLesson', chapter.id, lesson)"
              >
                <Trash2 :size="15" />
              </button>
            </template>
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

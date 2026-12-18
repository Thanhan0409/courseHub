<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { BookOpen, FileText, Plus, Sparkles, Trash2, Video, X } from 'lucide-vue-next'
import type {
  Chapter,
  Lesson,
  LessonFormInput,
  LessonPrimaryType,
  LessonResourceInput,
} from '../../../models/chapter'
import {
  buildYouTubeEmbedUrl,
  getDocumentResources,
  getPrimaryVideoResource,
  isValidHttpUrl,
} from '../../../utils/lessonMedia'
import LessonResourceEditor from './LessonResourceEditor.vue'

const props = withDefaults(
  defineProps<{
    open: boolean
    chapters: Chapter[]
    defaultChapterId: number
    lesson?: Lesson | null
  }>(),
  {
    lesson: null,
  },
)

const emit = defineEmits<{
  close: []
  submit: [input: LessonFormInput]
}>()

const chapterId = ref<number>(0)
const lessonName = ref('')
const primaryType = ref<LessonPrimaryType>('VIDEO')
const durationText = ref('')
const isPreview = ref(false)
const description = ref('')
const objectives = ref<string[]>([])
const newObjectiveDraft = ref('')
const videoResource = ref<LessonResourceInput | null>(null)
const documentResources = ref<LessonResourceInput[]>([])
const validationError = ref('')

const isEditMode = computed(() => Boolean(props.lesson))
const nameCount = computed(() => lessonName.value.trim().length)

function syncFromProps() {
  validationError.value = ''
  newObjectiveDraft.value = ''

  if (props.lesson) {
    chapterId.value = props.lesson.chapterId
    lessonName.value = props.lesson.lessonName
    primaryType.value = props.lesson.primaryType
    durationText.value = props.lesson.durationText
    isPreview.value = props.lesson.isPreview
    description.value = props.lesson.description
    objectives.value = [...props.lesson.objectives]

    const existingVideo = getPrimaryVideoResource(props.lesson.resources)
    videoResource.value = existingVideo ? { ...existingVideo } : null
    documentResources.value = getDocumentResources(props.lesson.resources).map(item => ({ ...item }))
    return
  }

  chapterId.value = props.defaultChapterId || props.chapters[0]?.id || 0
  lessonName.value = ''
  primaryType.value = 'VIDEO'
  durationText.value = ''
  isPreview.value = false
  description.value = ''
  objectives.value = []
  videoResource.value = null
  documentResources.value = []
}

watch(
  () => [props.open, props.lesson?.id, props.defaultChapterId] as const,
  ([open]) => {
    if (open) syncFromProps()
  },
  { immediate: true },
)

function addObjective() {
  const cleaned = newObjectiveDraft.value.trim()
  if (!cleaned) return
  objectives.value = [...objectives.value, cleaned]
  newObjectiveDraft.value = ''
}

function updateObjective(index: number, value: string) {
  objectives.value = objectives.value.map((item, idx) => (idx === index ? value : item))
}

function removeObjective(index: number) {
  objectives.value = objectives.value.filter((_, idx) => idx !== index)
}

function handleSubmit() {
  validationError.value = ''

  const trimmedName = lessonName.value.trim()
  if (!trimmedName) {
    validationError.value = 'Vui lòng nhập tên bài học.'
    return
  }
  if (trimmedName.length > 200) {
    validationError.value = 'Tên bài học không được vượt quá 200 ký tự.'
    return
  }
  if (!chapterId.value) {
    validationError.value = 'Vui lòng chọn chương học cho bài học này.'
    return
  }

  if (videoResource.value) {
    const { provider, sourceUrl } = videoResource.value
    if (provider === 'YOUTUBE' && !buildYouTubeEmbedUrl(sourceUrl)) {
      validationError.value = 'Đường dẫn YouTube không hợp lệ. Vui lòng kiểm tra lại hoặc gỡ video.'
      return
    }
    if (provider === 'EXTERNAL' && !isValidHttpUrl(sourceUrl)) {
      validationError.value = 'Liên kết video ngoài phải bắt đầu bằng http:// hoặc https://.'
      return
    }
  }

  // Capture any unsaved objective still typed in the draft input.
  const finalObjectives = [...objectives.value]
  if (newObjectiveDraft.value.trim()) {
    finalObjectives.push(newObjectiveDraft.value.trim())
  }

  const sanitizedDocs = documentResources.value.map(doc => ({
    ...doc,
    fileName: doc.fileName.trim() || 'Tài liệu đính kèm',
  }))

  emit('submit', {
    chapterId: chapterId.value,
    lessonName: trimmedName,
    description: description.value.trim(),
    objectives: finalObjectives.map(item => item.trim()).filter(Boolean),
    primaryType: primaryType.value,
    durationText: durationText.value.trim(),
    isPreview: isPreview.value,
    videoResource: videoResource.value,
    documentResources: sanitizedDocs,
  })
}
</script>

<template>
  <Teleport to="body">
    <div
      v-if="open"
      class="ch-dialog-backdrop"
      role="presentation"
      @mousedown.self="emit('close')"
      @keydown.esc="emit('close')"
    >
      <section
        class="ch-dialog-panel ch-dialog-lg"
        role="dialog"
        aria-modal="true"
        aria-labelledby="lesson-form-title"
      >
        <header class="ch-dialog-header">
          <div class="ch-dialog-title">
            <span class="ch-dialog-icon">
              <component :is="isEditMode ? BookOpen : Plus" :size="19" />
            </span>
            <div>
              <h2 id="lesson-form-title">
                {{ isEditMode ? 'Chỉnh sửa bài học' : 'Tạo bài học mới' }}
              </h2>
              <p>
                {{
                  isEditMode
                    ? 'Cập nhật nội dung, video bài giảng và tài liệu đính kèm cho bài học.'
                    : 'Bổ sung bài học mới vào chương học với video và tài liệu đính kèm.'
                }}
              </p>
            </div>
          </div>
          <button class="ch-dialog-close" type="button" aria-label="Đóng" @click="emit('close')">
            <X :size="18" />
          </button>
        </header>

        <form class="ch-dialog-body" @submit.prevent="handleSubmit">
          <div class="ch-form-grid-main">
            <div class="ch-field ch-span-full">
              <div class="ch-field-head">
                <label for="lesson-name-input">Tên bài học <span class="ch-req">*</span></label>
                <span class="ch-char-counter" :class="{ warn: nameCount > 180 }">
                  {{ nameCount }}/200
                </span>
              </div>
              <input
                id="lesson-name-input"
                v-model="lessonName"
                type="text"
                maxlength="200"
                placeholder="Ví dụ: Bài 1 — Khảo sát sự biến thiên và vẽ đồ thị hàm số"
                required
              />
            </div>

            <div class="ch-field">
              <label for="lesson-chapter-select">Thuộc chương <span class="ch-req">*</span></label>
              <select id="lesson-chapter-select" v-model.number="chapterId" class="ch-select">
                <option
                  v-for="(chapter, idx) in chapters"
                  :key="chapter.id"
                  :value="chapter.id"
                >
                  Chương {{ idx + 1 }}: {{ chapter.chapterName }}
                </option>
              </select>
            </div>

            <div class="ch-field">
              <label for="lesson-duration-input">Thời lượng dự kiến</label>
              <input
                id="lesson-duration-input"
                v-model="durationText"
                type="text"
                maxlength="30"
                placeholder="Ví dụ: 18:30 hoặc 25 phút"
              />
            </div>
          </div>

          <div class="ch-type-preview-row">
            <div class="ch-field">
              <label>Định dạng bài học chính</label>
              <div class="ch-segmented" role="group" aria-label="Chọn định dạng bài học">
                <button
                  type="button"
                  class="ch-seg-btn"
                  :class="{ active: primaryType === 'VIDEO' }"
                  @click="primaryType = 'VIDEO'"
                >
                  <Video :size="15" /> Video bài giảng
                </button>
                <button
                  type="button"
                  class="ch-seg-btn"
                  :class="{ active: primaryType === 'DOCUMENT' }"
                  @click="primaryType = 'DOCUMENT'"
                >
                  <FileText :size="15" /> Bài đọc &amp; Tài liệu
                </button>
              </div>
            </div>

            <label class="ch-switch-card">
              <div>
                <strong>
                  <Sparkles :size="14" /> Cho phép học thử miễn phí
                </strong>
                <span>Học viên chưa mua khóa học vẫn có thể xem trước bài này.</span>
              </div>
              <input v-model="isPreview" type="checkbox" class="ch-switch-input" />
            </label>
          </div>

          <div class="ch-field">
            <label for="lesson-desc-input">Mô tả bài học</label>
            <textarea
              id="lesson-desc-input"
              v-model="description"
              rows="3"
              maxlength="5000"
              placeholder="Tóm tắt nội dung chính học viên sẽ học được trong bài này..."
            />
          </div>

          <div class="ch-field">
            <label>Mục tiêu học tập ({{ objectives.length }})</label>
            <div v-if="objectives.length" class="ch-objective-editor-list">
              <div
                v-for="(obj, index) in objectives"
                :key="index"
                class="ch-objective-row"
              >
                <span class="ch-objective-num">{{ index + 1 }}</span>
                <input
                  type="text"
                  :value="obj"
                  maxlength="300"
                  aria-label="Mục tiêu học tập"
                  @input="updateObjective(index, ($event.target as HTMLInputElement).value)"
                />
                <button
                  type="button"
                  class="ch-icon-btn danger"
                  aria-label="Xóa mục tiêu"
                  @click="removeObjective(index)"
                >
                  <Trash2 :size="14" />
                </button>
              </div>
            </div>
            <div class="ch-objective-add">
              <input
                v-model="newObjectiveDraft"
                type="text"
                maxlength="300"
                placeholder="Nhập mục tiêu rồi nhấn Thêm hoặc Enter..."
                @keydown.enter.prevent="addObjective"
              />
              <button
                type="button"
                class="btn ghost-btn res-btn-sm"
                :disabled="!newObjectiveDraft.trim()"
                @click="addObjective"
              >
                <Plus :size="14" /> Thêm
              </button>
            </div>
          </div>

          <LessonResourceEditor
            :video-resource="videoResource"
            :document-resources="documentResources"
            @update:video-resource="videoResource = $event"
            @update:document-resources="documentResources = $event"
          />

          <p v-if="validationError" class="ch-error-banner" role="alert">
            {{ validationError }}
          </p>

          <footer class="ch-dialog-footer">
            <button class="btn ghost-btn" type="button" @click="emit('close')">Hủy</button>
            <button class="btn primary-btn" type="submit">
              {{ isEditMode ? 'Lưu thay đổi bài học' : 'Tạo bài học' }}
            </button>
          </footer>
        </form>
      </section>
    </div>
  </Teleport>
</template>

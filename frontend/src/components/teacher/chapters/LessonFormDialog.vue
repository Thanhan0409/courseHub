<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { BookOpen, Plus, Sparkles, X } from 'lucide-vue-next'
import type {
  Chapter,
  Lesson,
  LessonFormInput,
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
    courseId: number
    chapters: Chapter[]
    defaultChapterId: number
    lesson?: Lesson | null
    submitting?: boolean
    error?: string
    fieldErrors?: Record<string, string>
  }>(),
  {
    lesson: null,
    submitting: false,
    error: '',
    fieldErrors: () => ({}),
  },
)

const emit = defineEmits<{
  close: []
  submit: [input: LessonFormInput]
}>()

const chapterId = ref<number>(0)
const lessonName = ref('')
const isPreview = ref(false)
const description = ref('')
const videoResource = ref<LessonResourceInput | null>(null)
const documentResources = ref<LessonResourceInput[]>([])
const validationError = ref('')
const uploadingMedia = ref(false)

const isEditMode = computed(() => Boolean(props.lesson))
const nameCount = computed(() => lessonName.value.trim().length)
const descriptionCount = computed(() => description.value.trim().length)
const mergedError = computed(() => validationError.value || props.error)
const formLocked = computed(() => props.submitting || uploadingMedia.value)

function syncFromProps() {
  validationError.value = ''
  uploadingMedia.value = false

  if (props.lesson) {
    chapterId.value = props.lesson.chapterId
    lessonName.value = props.lesson.lessonName
    isPreview.value = props.lesson.isPreview
    description.value = props.lesson.description

    const existingVideo = getPrimaryVideoResource(props.lesson.resources)
    videoResource.value = existingVideo ? { ...existingVideo } : null
    documentResources.value = getDocumentResources(props.lesson.resources).map(item => ({ ...item }))
    return
  }

  chapterId.value = props.defaultChapterId || props.chapters[0]?.id || 0
  lessonName.value = ''
  isPreview.value = false
  description.value = ''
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

function requestClose() {
  if (formLocked.value) return
  emit('close')
}

function handleSubmit() {
  if (formLocked.value) return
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
  if (description.value.trim().length > 2000) {
    validationError.value = 'Nội dung & mục tiêu bài học không được vượt quá 2000 ký tự.'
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
    if (!isValidHttpUrl(sourceUrl)) {
      validationError.value = 'Liên kết video phải bắt đầu bằng http:// hoặc https://.'
      return
    }
  }

  for (const doc of documentResources.value) {
    if (!isValidHttpUrl(doc.sourceUrl)) {
      validationError.value = `Tài liệu "${doc.fileName || 'đính kèm'}" chưa có đường dẫn hợp lệ.`
      return
    }
  }

  const sanitizedDocs = documentResources.value.map(doc => ({
    ...doc,
    fileName: doc.fileName.trim() || 'Tài liệu đính kèm',
  }))

  emit('submit', {
    chapterId: chapterId.value,
    lessonName: trimmedName,
    description: description.value.trim(),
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
      @mousedown.self="requestClose"
      @keydown.esc="requestClose"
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
          <button
            class="ch-dialog-close"
            type="button"
            aria-label="Đóng"
            :disabled="formLocked"
            @click="requestClose"
          >
            <X :size="18" />
          </button>
        </header>

        <form class="ch-dialog-body" @submit.prevent="handleSubmit">
          <div class="ch-field">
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
              :disabled="submitting"
              placeholder="Ví dụ: Bài 1 — Khảo sát sự biến thiên và vẽ đồ thị hàm số"
              required
            />
            <small v-if="fieldErrors.lessonName" class="ch-field-err">
              {{ fieldErrors.lessonName }}
            </small>
          </div>

          <div class="ch-type-preview-row">
            <div class="ch-field">
              <label for="lesson-chapter-select">Thuộc chương <span class="ch-req">*</span></label>
              <select
                id="lesson-chapter-select"
                v-model.number="chapterId"
                class="ch-select"
                :disabled="submitting"
              >
                <option
                  v-for="(chapter, idx) in chapters"
                  :key="chapter.id"
                  :value="chapter.id"
                >
                  Chương {{ idx + 1 }}: {{ chapter.chapterName }}
                </option>
              </select>
            </div>

            <label class="ch-switch-card">
              <div>
                <strong>
                  <Sparkles :size="14" /> Cho phép học thử miễn phí
                </strong>
                <span>Học viên chưa mua khóa học vẫn có thể xem trước bài này.</span>
              </div>
              <input
                v-model="isPreview"
                type="checkbox"
                class="ch-switch-input"
                :disabled="submitting"
              />
            </label>
          </div>

          <div class="ch-field">
            <div class="ch-field-head">
              <label for="lesson-desc-input">Nội dung &amp; Mục tiêu học tập</label>
              <span class="ch-char-counter" :class="{ warn: descriptionCount > 1800 }">
                {{ descriptionCount }}/2000
              </span>
            </div>
            <textarea
              id="lesson-desc-input"
              v-model="description"
              rows="4"
              maxlength="2000"
              :disabled="submitting"
              placeholder="Tóm tắt nội dung chính và các mục tiêu học tập đạt được sau bài học (có thể xuống dòng hoặc gạch đầu dòng)..."
            />
            <small v-if="fieldErrors.description" class="ch-field-err">
              {{ fieldErrors.description }}
            </small>
          </div>

          <LessonResourceEditor
            :course-id="courseId"
            :video-resource="videoResource"
            :document-resources="documentResources"
            :disabled="submitting"
            @update:video-resource="videoResource = $event"
            @update:document-resources="documentResources = $event"
            @uploading-change="uploadingMedia = $event"
          />

          <p v-if="mergedError" class="ch-error-banner" role="alert">
            {{ mergedError }}
          </p>

          <footer class="ch-dialog-footer">
            <button
              class="btn ghost-btn"
              type="button"
              :disabled="formLocked"
              @click="requestClose"
            >
              Hủy
            </button>
            <button class="btn primary-btn" type="submit" :disabled="formLocked">
              {{
                uploadingMedia
                  ? 'Đang tải tệp lên Cloudinary...'
                  : submitting
                    ? 'Đang lưu...'
                    : isEditMode
                      ? 'Lưu thay đổi bài học'
                      : 'Tạo bài học'
              }}
            </button>
          </footer>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { FolderPlus, Layers, X } from 'lucide-vue-next'
import type { Chapter, ChapterFormInput } from '../../../models/chapter'

const props = withDefaults(
  defineProps<{
    open: boolean
    chapter?: Chapter | null
    chapterCount?: number
    submitting?: boolean
    error?: string
    fieldErrors?: Record<string, string>
  }>(),
  {
    chapter: null,
    chapterCount: 0,
    submitting: false,
    error: '',
    fieldErrors: () => ({}),
  },
)

const emit = defineEmits<{
  close: []
  submit: [input: ChapterFormInput]
}>()

const chapterName = ref('')
const validationError = ref('')

const isEditMode = computed(() => Boolean(props.chapter))
const charCount = computed(() => chapterName.value.trim().length)
const mergedError = computed(() => validationError.value || props.error)

watch(
  () => [props.open, props.chapter?.id] as const,
  ([open]) => {
    if (!open) return
    validationError.value = ''
    chapterName.value = props.chapter?.chapterName ?? ''
  },
  { immediate: true },
)

function requestClose() {
  if (props.submitting) return
  emit('close')
}

function handleSubmit() {
  if (props.submitting) return
  validationError.value = ''
  const trimmed = chapterName.value.trim()
  if (!trimmed) {
    validationError.value = 'Vui lòng nhập tên chương học.'
    return
  }
  if (trimmed.length > 200) {
    validationError.value = 'Tên chương học không được vượt quá 200 ký tự.'
    return
  }
  emit('submit', { chapterName: trimmed })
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
        class="ch-dialog-panel ch-dialog-sm"
        role="dialog"
        aria-modal="true"
        aria-labelledby="chapter-form-title"
      >
        <header class="ch-dialog-header">
          <div class="ch-dialog-title">
            <span class="ch-dialog-icon">
              <component :is="isEditMode ? Layers : FolderPlus" :size="19" />
            </span>
            <div>
              <h2 id="chapter-form-title">
                {{ isEditMode ? 'Đổi tên chương học' : 'Thêm chương học mới' }}
              </h2>
              <p>
                {{
                  isEditMode
                    ? 'Cập nhật tên hiển thị cho chương học trong khóa học này.'
                    : `Chương số ${chapterCount + 1} — Nhóm các bài học theo từng chủ đề rõ ràng.`
                }}
              </p>
            </div>
          </div>
          <button
            class="ch-dialog-close"
            type="button"
            aria-label="Đóng"
            :disabled="submitting"
            @click="requestClose"
          >
            <X :size="18" />
          </button>
        </header>

        <form class="ch-dialog-body" @submit.prevent="handleSubmit">
          <div class="ch-field">
            <div class="ch-field-head">
              <label for="chapter-name-input">Tên chương học <span class="ch-req">*</span></label>
              <span class="ch-char-counter" :class="{ warn: charCount > 180 }">
                {{ charCount }}/200
              </span>
            </div>
            <input
              id="chapter-name-input"
              v-model="chapterName"
              type="text"
              maxlength="200"
              placeholder="Ví dụ: Chương 1 — Nền tảng và tư duy cốt lõi"
              :disabled="submitting"
              autofocus
              required
            />
            <small v-if="fieldErrors.chapterName" class="ch-field-err">
              {{ fieldErrors.chapterName }}
            </small>
            <small class="ch-hint">
              Đặt tên ngắn gọn, phản ánh chủ đề chính của các bài học bên trong chương.
            </small>
          </div>

          <p v-if="mergedError" class="ch-error-banner" role="alert">
            {{ mergedError }}
          </p>

          <footer class="ch-dialog-footer">
            <button
              class="btn ghost-btn"
              type="button"
              :disabled="submitting"
              @click="requestClose"
            >
              Hủy
            </button>
            <button class="btn primary-btn" type="submit" :disabled="submitting">
              {{
                submitting
                  ? 'Đang lưu...'
                  : isEditMode
                    ? 'Lưu tên chương'
                    : 'Tạo chương'
              }}
            </button>
          </footer>
        </form>
      </section>
    </div>
  </Teleport>
</template>

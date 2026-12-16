<script setup lang="ts">
import { ref } from 'vue'
import { FileText, Sparkles, Upload, X } from 'lucide-vue-next'

defineProps<{
  open: boolean
}>()

const emit = defineEmits<{
  close: []
  uploaded: [fileName: string]
}>()

const isDragging = ref(false)
const fileInputRef = ref<HTMLInputElement | null>(null)
const errorText = ref('')
const generating = ref(false)
const selectedFileName = ref('')

function openFilePicker() {
  errorText.value = ''
  fileInputRef.value?.click()
}

function handleFile(file: File | undefined) {
  errorText.value = ''
  if (!file) return
  const isPdf = file.type === 'application/pdf' || file.name.toLowerCase().endsWith('.pdf')
  if (!isPdf) {
    errorText.value = 'Vui lòng chọn tệp định dạng PDF (.pdf).'
    return
  }
  if (file.size > 60 * 1024 * 1024) {
    errorText.value = 'Dung lượng tệp tối đa là 60MB.'
    return
  }
  triggerMockImport(file.name)
}

function onInputChange(event: Event) {
  const input = event.target as HTMLInputElement
  handleFile(input.files?.[0])
  input.value = ''
}

function onDrop(event: DragEvent) {
  isDragging.value = false
  handleFile(event.dataTransfer?.files?.[0])
}

function triggerMockImport(fileName: string) {
  selectedFileName.value = fileName
  generating.value = true
  window.setTimeout(() => {
    generating.value = false
    emit('uploaded', fileName)
    selectedFileName.value = ''
  }, 650)
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="q-modal-backdrop" @click.self="emit('close')">
      <div
        class="pdf-modal"
        :class="{ dragging: isDragging }"
        role="dialog"
        aria-modal="true"
        aria-label="Tải lên tệp PDF để tạo câu hỏi bằng AI"
        @dragover.prevent="isDragging = true"
        @dragleave.prevent="isDragging = false"
        @drop.prevent="onDrop"
      >
        <button class="pdf-close" type="button" aria-label="Đóng" @click="emit('close')">
          <X :size="20" />
        </button>

        <input
          ref="fileInputRef"
          type="file"
          accept=".pdf,application/pdf"
          class="d-none"
          @change="onInputChange"
        />

        <div class="pdf-icon-wrap">
          <Upload :size="48" :stroke-width="2.4" />
        </div>

        <h3 class="pdf-title">
          {{ generating ? 'AI đang phân tích tài liệu PDF...' : 'Kéo thả tệp của bạn vào đây' }}
        </h3>
        <p class="pdf-subtitle">
          {{
            generating
              ? `Đang trích xuất câu hỏi từ "${selectedFileName}"`
              : 'Dung lượng tối đa 60MB. Tối đa 150 trang. Định dạng PDF.'
          }}
        </p>

        <p v-if="errorText" class="pdf-error">{{ errorText }}</p>

        <div class="pdf-actions">
          <button
            class="pdf-upload-btn"
            type="button"
            :disabled="generating"
            @click="openFilePicker"
          >
            {{ generating ? 'Đang tạo câu hỏi...' : 'Tải tệp lên' }}
          </button>

          <button
            class="pdf-demo-btn"
            type="button"
            :disabled="generating"
            @click="triggerMockImport('Giao_trinh_Vue3_CourseHub.pdf')"
          >
            <FileText :size="15" />
            <span>Dùng tệp PDF mẫu (Demo)</span>
            <Sparkles :size="14" />
          </button>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.pdf-modal {
  position: relative;
  width: min(100%, 660px);
  min-height: 360px;
  padding: 52px 32px 44px;
  border-radius: 18px;
  background: #14444c;
  color: #fffae6;
  border: 2px dashed rgba(111, 238, 255, 0.25);
  box-shadow: 0 28px 65px rgba(0, 0, 0, 0.55);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  transition: border-color 0.18s ease, background-color 0.18s ease;
}

.pdf-modal.dragging {
  border-color: #6feeff;
  background: #1a545d;
}

.pdf-close {
  position: absolute;
  top: 16px;
  right: 16px;
  width: 36px;
  height: 36px;
  border: 0;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.08);
  color: #cbe3e7;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.pdf-close:hover {
  background: rgba(255, 255, 255, 0.16);
  color: #ffffff;
}

.pdf-icon-wrap {
  color: #ffffff;
  margin-bottom: 18px;
}

.pdf-title {
  margin: 0 0 10px;
  font-size: 24px;
  font-weight: 800;
  color: #ffffff;
}

.pdf-subtitle {
  margin: 0 0 26px;
  font-size: 14px;
  color: #93bbc2;
}

.pdf-error {
  margin: -12px 0 18px;
  padding: 8px 14px;
  border-radius: 8px;
  background: rgba(213, 69, 108, 0.22);
  color: #ffc2d1;
  font-size: 13px;
  font-weight: 700;
}

.pdf-actions {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.pdf-upload-btn {
  min-width: 160px;
  padding: 12px 28px;
  border: 0;
  border-radius: 10px;
  background: #00b8d4;
  color: #ffffff;
  font-size: 15px;
  font-weight: 800;
  box-shadow: 0 4px 0 #008296;
  cursor: pointer;
  transition: filter 0.14s ease, transform 0.1s ease;
}

.pdf-upload-btn:hover:not(:disabled) {
  filter: brightness(1.06);
}

.pdf-upload-btn:active:not(:disabled) {
  transform: translateY(2px);
}

.pdf-upload-btn:disabled {
  opacity: 0.65;
  cursor: not-allowed;
}

.pdf-demo-btn {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 14px;
  border: 1px solid rgba(111, 238, 255, 0.35);
  border-radius: 999px;
  background: rgba(111, 238, 255, 0.08);
  color: #a9eff8;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.pdf-demo-btn:hover:not(:disabled) {
  background: rgba(111, 238, 255, 0.16);
  color: #ffffff;
}
</style>

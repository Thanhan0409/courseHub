<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, FileUp, Sparkles, Zap } from 'lucide-vue-next'
import QuizBrandLogo from '../../components/quiz/QuizBrandLogo.vue'
import QuizPdfUploadModal from '../../components/quiz/QuizPdfUploadModal.vue'
import type { QuizLanguage } from '../../models/quiz'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

const router = useRouter()
const quizStore = useQuizStore()

const subject = ref('')
const language = ref<QuizLanguage>('vi')
const questionCount = ref(8)
const withImages = ref(true)
const generating = ref(false)
const pdfModalOpen = ref(false)
const validationNotice = ref('')

function handleGenerate() {
  validationNotice.value = ''
  if (!subject.value.trim()) {
    validationNotice.value = 'Vui lòng nhập chủ đề bạn muốn AI tạo bài quiz.'
    return
  }

  generating.value = true
  window.setTimeout(() => {
    const created = quizStore.generateAiQuiz({
      subject: subject.value,
      questionCount: questionCount.value,
      language: language.value,
      withImages: withImages.value,
    })
    generating.value = false
    void router.push({ name: 'quiz-editor', params: { quizId: created.id } })
  }, 700)
}

function handlePdfUploaded(fileName: string) {
  pdfModalOpen.value = false
  const cleanTitle = fileName.replace(/\.pdf$/i, '').replace(/[_-]+/g, ' ')
  const draft = quizStore.createDraftQuiz(`Quiz từ PDF: ${cleanTitle}`)
  quizStore.generateMockSlidesFromPdf(draft.id, fileName)
  void router.push({ name: 'quiz-editor', params: { quizId: draft.id } })
}

function useRecentTopic(topic: string) {
  subject.value = topic
  validationNotice.value = ''
}
</script>

<template>
  <div class="quiz-app quiz-dark-bg ai-gen-page q-pattern-bg">
    <header class="ai-topbar">
      <div class="ai-topbar-left">
        <QuizBrandLogo compact />
        <RouterLink to="/quiz" class="ai-back-link">
          <ArrowLeft :size="15" />
          <span>Quay lại Quiz Hub</span>
        </RouterLink>
      </div>
      <span class="ai-preview-pill">
        <Sparkles :size="14" />
        <span>Mô phỏng AI Generator · Mock Preview</span>
      </span>
    </header>

    <main class="ai-center">
      <div class="ai-glyph-rain" aria-hidden="true">
        <span>01</span><span>AI</span><span>?</span><span>✓</span><span>Q</span><span>⚡</span><span>10</span><span>★</span>
      </div>

      <h1 class="ai-heading">A.I.</h1>
      <p class="ai-lead">Nhập chủ đề bất kỳ để tạo ngay bộ câu hỏi trắc nghiệm tương tác</p>

      <form class="ai-form" @submit.prevent="handleGenerate">
        <input
          v-model="subject"
          type="text"
          class="ai-subject-input"
          placeholder="Ví dụ: Lập trình Vue 3, Lịch sử Việt Nam, Ngữ pháp IELTS..."
          @input="validationNotice = ''"
        />

        <p v-if="validationNotice" class="ai-notice">{{ validationNotice }}</p>

        <div class="ai-options-row">
          <select v-model="language" class="ai-select" aria-label="Ngôn ngữ câu hỏi">
            <option value="vi">Tiếng Việt</option>
            <option value="auto">Tự động nhận diện ngôn ngữ</option>
            <option value="en">Tiếng Anh (English)</option>
          </select>

          <select v-model.number="questionCount" class="ai-select" aria-label="Số lượng câu hỏi">
            <option :value="4">4 câu hỏi</option>
            <option :value="8">8 câu hỏi</option>
            <option :value="12">12 câu hỏi</option>
          </select>

          <select v-model="withImages" class="ai-select" aria-label="Tùy chọn hình ảnh">
            <option :value="true">Có hình ảnh minh họa</option>
            <option :value="false">Không có hình ảnh</option>
          </select>
        </div>

        <button type="submit" class="q-btn-3d q-btn-cyan ai-submit-btn" :disabled="generating">
          <Zap :size="18" fill="currentColor" />
          <span>{{ generating ? 'AI đang tạo bộ câu hỏi...' : 'Tạo Quiz bằng AI' }}</span>
        </button>
      </form>

      <button type="button" class="ai-pdf-trigger" @click="pdfModalOpen = true">
        <FileUp :size="17" />
        <span>Tải lên tệp PDF và chọn câu hỏi AI tạo từ tài liệu của bạn</span>
      </button>

      <section class="ai-recent">
        <span class="ai-recent-label">Chủ đề tạo gần đây:</span>
        <div class="ai-recent-chips">
          <button
            v-for="topic in quizStore.recentAiTopics"
            :key="topic"
            type="button"
            class="ai-chip"
            @click="useRecentTopic(topic)"
          >
            {{ topic }}
          </button>
        </div>
      </section>
    </main>

    <QuizPdfUploadModal
      :open="pdfModalOpen"
      @close="pdfModalOpen = false"
      @uploaded="handlePdfUploaded"
    />
  </div>
</template>

<style scoped>
.ai-gen-page {
  position: relative;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.ai-topbar {
  height: 62px;
  padding: 0 22px;
  background: #133338;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.ai-topbar-left {
  display: flex;
  align-items: center;
  gap: 14px;
}

.ai-back-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.09);
  color: #d8eef1;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
}

.ai-back-link:hover {
  background: rgba(255, 255, 255, 0.16);
  color: #ffffff;
}

.ai-preview-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 999px;
  background: rgba(111, 238, 255, 0.14);
  color: #8cefff;
  font-size: 12px;
  font-weight: 800;
}

.ai-center {
  position: relative;
  flex: 1;
  width: min(100%, 720px);
  margin: 0 auto;
  padding: 56px 20px 64px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
}

.ai-glyph-rain {
  position: absolute;
  inset: 12px 0 auto;
  display: flex;
  justify-content: space-between;
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
  font-size: 15px;
  font-weight: 700;
  color: rgba(111, 238, 255, 0.18);
  pointer-events: none;
  user-select: none;
}

.ai-heading {
  margin: 0 0 8px;
  font-size: clamp(44px, 7vw, 68px);
  font-weight: 900;
  letter-spacing: -0.02em;
  color: #ffffff;
  text-shadow: 0 4px 0 rgba(0, 0, 0, 0.3);
}

.ai-lead {
  margin: 0 0 28px;
  font-size: 18px;
  font-weight: 700;
  color: #cce7ea;
}

.ai-form {
  width: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 16px;
}

.ai-subject-input {
  width: 100%;
  padding: 16px 24px;
  border-radius: 999px;
  border: 4px solid #0b1618;
  background: #fffae6;
  color: #0b1618;
  font-size: 17px;
  font-weight: 800;
  box-shadow: 0 5px 0 rgba(0, 0, 0, 0.35);
}

.ai-subject-input:focus {
  outline: none;
  box-shadow: 0 0 0 4px rgba(111, 238, 255, 0.45), 0 5px 0 rgba(0, 0, 0, 0.35);
}

.ai-notice {
  margin: -6px 0 0;
  color: #ffc2d1;
  font-size: 13px;
  font-weight: 800;
}

.ai-options-row {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
}

.ai-select {
  padding: 11px 14px;
  border-radius: 12px;
  border: 2px solid rgba(255, 255, 255, 0.18);
  background: #133338;
  color: #fffae6;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}

.ai-submit-btn {
  margin-top: 6px;
  padding: 13px 34px;
  font-size: 17px;
}

.ai-pdf-trigger {
  margin-top: 26px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 10px 18px;
  border-radius: 12px;
  border: 1.5px dashed rgba(111, 238, 255, 0.45);
  background: rgba(111, 238, 255, 0.08);
  color: #b7f6ff;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}

.ai-pdf-trigger:hover {
  background: rgba(111, 238, 255, 0.16);
  color: #ffffff;
}

.ai-recent {
  margin-top: 34px;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}

.ai-recent-label {
  font-size: 13px;
  font-weight: 700;
  color: #93bbc2;
}

.ai-recent-chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 8px;
}

.ai-chip {
  padding: 6px 13px;
  border-radius: 999px;
  border: 1px solid rgba(255, 255, 255, 0.18);
  background: rgba(255, 255, 255, 0.06);
  color: #e4f3f5;
  font-size: 13px;
  font-weight: 700;
  cursor: pointer;
}

.ai-chip:hover {
  background: rgba(255, 255, 255, 0.14);
}

@media (max-width: 640px) {
  .ai-options-row {
    grid-template-columns: 1fr;
  }

  .ai-preview-pill {
    display: none;
  }
}
</style>

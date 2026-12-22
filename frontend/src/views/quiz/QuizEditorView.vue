<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { AlertCircle, ArrowLeft, ArrowRight, BookOpen, Eye, Plus, Settings } from 'lucide-vue-next'
import QuizBrandLogo from '../../components/quiz/QuizBrandLogo.vue'
import QuizPdfUploadModal from '../../components/quiz/QuizPdfUploadModal.vue'
import QuizSettingsModal from '../../components/quiz/QuizSettingsModal.vue'
import QuizSlideEditorPanel from '../../components/quiz/QuizSlideEditorPanel.vue'
import QuizSlideTypePicker from '../../components/quiz/QuizSlideTypePicker.vue'
import { SLIDE_TYPE_META, isSlideValid } from '../../data/mock-quizzes'
import type { QuizSettings, QuizSlide, QuizSlideType } from '../../models/quiz'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

const route = useRoute()
const router = useRouter()
const quizStore = useQuizStore()

const activeSlideId = ref<string | null>(null)
const showSlidePicker = ref(false)
const settingsOpen = ref(false)
const pdfModalOpen = ref(false)
const nowTick = ref(Date.now())
let tickTimer: number | null = null

const quizId = computed(() => String(route.params.quizId ?? ''))

const quiz = computed(() => {
  const existing = quizStore.getQuizById(quizId.value)
  return existing ?? null
})

const linkedCourseId = computed<number | null>(() => {
  const fromQuery = Number(route.query.courseId)
  if (Number.isFinite(fromQuery) && fromQuery > 0) return fromQuery
  const fromQuiz = quiz.value?.courseId
  return typeof fromQuiz === 'number' && Number.isFinite(fromQuiz) && fromQuiz > 0 ? fromQuiz : null
})

const linkedLessonId = computed<number | null>(() => {
  const fromQuery = Number(route.query.lessonId)
  if (Number.isFinite(fromQuery) && fromQuery > 0) return fromQuery
  const fromQuiz = quiz.value?.lessonId
  return typeof fromQuiz === 'number' && Number.isFinite(fromQuiz) && fromQuiz > 0 ? fromQuiz : null
})

const returnToTarget = computed<'lesson' | 'course' | 'quiz'>(() => {
  if (route.query.returnTo === 'lesson' && linkedCourseId.value && linkedLessonId.value) {
    return 'lesson'
  }
  if (linkedCourseId.value) {
    return 'course'
  }
  return 'quiz'
})

watch(
  quizId,
  (id) => {
    if (id === 'new') {
      const qCourseId = Number(route.query.courseId)
      const qLessonId = Number(route.query.lessonId)
      const created =
        Number.isFinite(qCourseId) && qCourseId > 0 && Number.isFinite(qLessonId) && qLessonId > 0
          ? quizStore.createLessonQuiz({
              courseId: qCourseId,
              lessonId: qLessonId,
            })
          : quizStore.createDraftQuiz('Bài Quiz mới của tôi')
      void router.replace({
        name: 'quiz-editor',
        params: { quizId: created.id },
        query: route.query,
      })
      return
    }
    const target = quizStore.getQuizById(id)
    if (!target) return
    if (target.slides.length === 0) {
      activeSlideId.value = null
      showSlidePicker.value = true
    } else {
      activeSlideId.value = target.slides[0]?.id ?? null
      showSlidePicker.value = false
    }
  },
  { immediate: true },
)

const activeSlideIndex = computed(() => {
  if (!quiz.value || !activeSlideId.value) return -1
  return quiz.value.slides.findIndex((s) => s.id === activeSlideId.value)
})

const activeSlide = computed<QuizSlide | null>(() => {
  if (!quiz.value || activeSlideIndex.value < 0) return null
  return quiz.value.slides[activeSlideIndex.value] ?? null
})

const invalidSlideIds = computed(() => {
  if (!quiz.value) return new Set<string>()
  return new Set(quiz.value.slides.filter((s) => !isSlideValid(s)).map((s) => s.id))
})

const canPreview = computed(() => {
  if (!quiz.value) return false
  return quiz.value.slides.length > 0
})

const savedAgoText = computed(() => {
  if (!quizStore.lastSavedAt) return 'Tự động lưu nháp cục bộ'
  const seconds = Math.max(1, Math.floor((nowTick.value - quizStore.lastSavedAt) / 1000))
  if (seconds < 5) return 'Đã lưu vài giây trước'
  if (seconds < 60) return `Đã lưu cách đây ${seconds} giây`
  const mins = Math.floor(seconds / 60)
  return `Đã lưu cách đây ${mins} phút`
})

function handleAddSlide(type: QuizSlideType) {
  if (!quiz.value) return
  const created = quizStore.addSlide(quiz.value.id, type)
  if (created) {
    activeSlideId.value = created.id
    showSlidePicker.value = false
  }
}

function handleSelectSlide(slideId: string) {
  activeSlideId.value = slideId
  showSlidePicker.value = false
}

function handleUpdateSlide(updated: QuizSlide) {
  if (!quiz.value) return
  quizStore.updateSlide(quiz.value.id, updated.id, updated)
}

function handleDuplicateSlide() {
  if (!quiz.value || !activeSlide.value) return
  const copy = quizStore.duplicateSlide(quiz.value.id, activeSlide.value.id)
  if (copy) {
    activeSlideId.value = copy.id
  }
}

function handleDeleteSlide() {
  if (!quiz.value || !activeSlide.value) return
  const oldIndex = activeSlideIndex.value
  quizStore.deleteSlide(quiz.value.id, activeSlide.value.id)
  const remaining = quiz.value.slides
  if (remaining.length === 0) {
    activeSlideId.value = null
    showSlidePicker.value = true
  } else {
    const nextSlide = remaining[Math.min(oldIndex, remaining.length - 1)]
    activeSlideId.value = nextSlide?.id ?? null
  }
}

function handlePdfUploaded(fileName: string) {
  pdfModalOpen.value = false
  if (!quiz.value) return
  const added = quizStore.generateMockSlidesFromPdf(quiz.value.id, fileName)
  if (added.length > 0 && added[0]) {
    activeSlideId.value = added[0].id
    showSlidePicker.value = false
  }
}

function handleSaveSettings(updated: QuizSettings) {
  if (!quiz.value) return
  quizStore.updateQuizSettings(quiz.value.id, updated)
}

function handleDone() {
  if (returnToTarget.value === 'lesson' && linkedCourseId.value && linkedLessonId.value) {
    void router.push({
      name: 'teacher-lesson-detail',
      params: { courseId: linkedCourseId.value, lessonId: linkedLessonId.value },
    })
    return
  }
  if (returnToTarget.value === 'course' && linkedCourseId.value) {
    void router.push({
      name: 'teacher-course-detail',
      params: { courseId: linkedCourseId.value },
      query: { tab: 'content' },
    })
    return
  }
  if (!quiz.value) {
    void router.push({ name: 'quiz-hub' })
    return
  }
  void router.push({ name: 'quiz-detail', params: { quizId: quiz.value.id } })
}

function handlePreview() {
  if (!quiz.value || !canPreview.value) return
  void router.push({
    name: 'quiz-play',
    params: { quizId: quiz.value.id },
    query: { preview: '1' },
  })
}

onMounted(() => {
  tickTimer = window.setInterval(() => {
    nowTick.value = Date.now()
  }, 5000)
})

onUnmounted(() => {
  if (tickTimer !== null) window.clearInterval(tickTimer)
})
</script>

<template>
  <div class="quiz-app quiz-dark-bg editor-shell">
    <!-- Top Bar matching Figma image 2-11 -->
    <header class="editor-topbar">
      <div class="topbar-left">
        <QuizBrandLogo compact />
        <button type="button" class="q-editor-btn q-editor-btn-done" @click="handleDone">
          <ArrowLeft v-if="returnToTarget !== 'quiz'" :size="15" />
          <span>
            {{
              returnToTarget === 'lesson'
                ? 'Hoàn tất & về bài học'
                : returnToTarget === 'course'
                  ? 'Hoàn tất & về khóa học'
                  : 'Hoàn tất'
            }}
          </span>
        </button>
        <button
          type="button"
          class="q-editor-btn q-editor-btn-preview"
          :disabled="!canPreview"
          @click="handlePreview"
        >
          <Eye :size="16" />
          <span>Xem trước</span>
        </button>
      </div>

      <div v-if="quiz" class="topbar-center-group">
        <button
          type="button"
          class="topbar-title-btn"
          title="Nhấn để mở cài đặt tiêu đề & ảnh bìa"
          @click="settingsOpen = true"
        >
          {{ quiz.settings.title }}
        </button>
        <span
          v-if="quiz.lessonName"
          class="topbar-lesson-badge"
          :title="`Gắn với bài học: ${quiz.lessonName}`"
        >
          <BookOpen :size="12" />
          <span>{{ quiz.lessonName }}</span>
        </span>
      </div>

      <div class="topbar-right">
        <span class="autosave-text">{{ savedAgoText }}</span>
      </div>
    </header>

    <!-- Main Workspace -->
    <main v-if="quiz" class="editor-workspace">
      <QuizSlideTypePicker
        v-if="showSlidePicker || !activeSlide"
        @select-type="handleAddSlide"
        @open-pdf-modal="pdfModalOpen = true"
      />

      <QuizSlideEditorPanel
        v-else
        :key="activeSlide.id"
        :slide="activeSlide"
        :slide-number="activeSlideIndex + 1"
        @update="handleUpdateSlide"
        @duplicate="handleDuplicateSlide"
        @delete="handleDeleteSlide"
      />
    </main>

    <main v-else class="editor-not-found">
      <h2>Không tìm thấy bài Quiz này</h2>
      <p>Bài quiz có thể đã bị xóa hoặc đường dẫn không hợp lệ.</p>
      <RouterLink to="/quiz" class="q-btn-3d q-btn-cyan">Quay lại Quiz Hub</RouterLink>
    </main>

    <!-- Bottom Filmstrip Bar matching Figma image 2-11 -->
    <footer v-if="quiz" class="editor-bottombar">
      <button type="button" class="settings-bar-btn" @click="settingsOpen = true">
        <Settings :size="15" />
        <span>Cài đặt</span>
      </button>

      <div class="filmstrip-scroll" role="tablist" aria-label="Danh sách slide">
        <button
          v-for="(slide, idx) in quiz.slides"
          :key="slide.id"
          type="button"
          role="tab"
          class="slide-thumb"
          :class="{ active: !showSlidePicker && activeSlideId === slide.id }"
          :title="`${idx + 1}. ${SLIDE_TYPE_META[slide.type].title}`"
          @click="handleSelectSlide(slide.id)"
        >
          <span class="thumb-index">{{ idx + 1 }}</span>
          <span class="thumb-type-dot" :style="{ backgroundColor: SLIDE_TYPE_META[slide.type].iconBg }" />
          <span class="thumb-snippet">
            {{ slide.question.trim() || SLIDE_TYPE_META[slide.type].title }}
          </span>
          <span
            v-if="invalidSlideIds.has(slide.id)"
            class="thumb-invalid-badge"
            title="Slide này còn thiếu nội dung bắt buộc"
          >
            <AlertCircle :size="14" fill="#FF6790" color="#FFFFFF" />
          </span>
        </button>
      </div>

      <div class="add-slide-group">
        <span class="add-slide-hint">
          Thêm slide <ArrowRight :size="15" />
        </span>
        <button
          type="button"
          class="add-slide-plus-btn"
          :class="{ active: showSlidePicker }"
          aria-label="Thêm slide mới"
          @click="showSlidePicker = true"
        >
          <Plus :size="22" :stroke-width="3" />
        </button>
      </div>
    </footer>

    <QuizSettingsModal
      v-if="quiz"
      :open="settingsOpen"
      :settings="quiz.settings"
      @close="settingsOpen = false"
      @save="handleSaveSettings"
    />

    <QuizPdfUploadModal
      :open="pdfModalOpen"
      @close="pdfModalOpen = false"
      @uploaded="handlePdfUploaded"
    />
  </div>
</template>

<style scoped>
.editor-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  background: #17444b;
}

.editor-topbar {
  position: sticky;
  top: 0;
  z-index: 40;
  height: 58px;
  padding: 0 18px;
  background: #12363c;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.topbar-center-group {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
}

.topbar-title-btn {
  max-width: 300px;
  padding: 5px 12px;
  border: 1px solid transparent;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.05);
  color: #e2f2f4;
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  cursor: pointer;
}

.topbar-title-btn:hover {
  border-color: rgba(111, 238, 255, 0.35);
  color: #ffffff;
}

.topbar-lesson-badge {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  max-width: 210px;
  padding: 4px 10px;
  border-radius: 999px;
  background: rgba(111, 238, 255, 0.14);
  border: 1px solid rgba(111, 238, 255, 0.28);
  color: #9ff3ff;
  font-size: 11.5px;
  font-weight: 700;
}

.topbar-lesson-badge > span {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.topbar-right {
  display: flex;
  align-items: center;
}

.autosave-text {
  font-size: 12px;
  font-weight: 700;
  color: #8ab4bb;
}

.editor-workspace {
  flex: 1;
  overflow-y: auto;
  padding-bottom: 92px;
}

.editor-not-found {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 40px 20px;
  text-align: center;
}

/* Bottom Bar */
.editor-bottombar {
  position: fixed;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 45;
  height: 74px;
  padding: 0 16px;
  background: #134047;
  border-top: 1px solid rgba(255, 255, 255, 0.12);
  display: flex;
  align-items: center;
  gap: 14px;
}

.settings-bar-btn {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 46px;
  padding: 0 16px;
  border: 0;
  border-radius: 9px;
  background: #0d2b30;
  color: #e4f3f5;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
  flex-shrink: 0;
}

.settings-bar-btn:hover {
  background: #174c54;
}

.filmstrip-scroll {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  gap: 10px;
  overflow-x: auto;
  padding: 8px 4px;
}

.slide-thumb {
  position: relative;
  width: 96px;
  height: 50px;
  padding: 6px 8px;
  border-radius: 8px;
  border: 2px solid rgba(255, 255, 255, 0.14);
  background: #103237;
  color: #cbe3e7;
  text-align: left;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  cursor: pointer;
  flex-shrink: 0;
}

.slide-thumb:hover {
  border-color: rgba(111, 238, 255, 0.55);
}

.slide-thumb.active {
  border-color: #00d2ee;
  background: #143f46;
  box-shadow: 0 0 0 2px rgba(0, 210, 238, 0.25);
}

.thumb-index {
  font-size: 10px;
  font-weight: 900;
  color: #93bbc2;
}

.thumb-type-dot {
  position: absolute;
  top: 6px;
  right: 7px;
  width: 9px;
  height: 9px;
  border-radius: 999px;
  border: 1.5px solid #0b1618;
}

.thumb-snippet {
  font-size: 10px;
  font-weight: 800;
  line-height: 1.2;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  color: #eef9fb;
}

.thumb-invalid-badge {
  position: absolute;
  top: -7px;
  right: -7px;
  display: grid;
  place-items: center;
}

.add-slide-group {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
}

.add-slide-hint {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 14px;
  font-weight: 900;
  color: #ffffff;
}

.add-slide-plus-btn {
  width: 46px;
  height: 46px;
  border: 0;
  border-radius: 10px;
  background: #00b8d4;
  color: #ffffff;
  display: grid;
  place-items: center;
  box-shadow: 0 3px 0 #007e92;
  cursor: pointer;
}

.add-slide-plus-btn:hover,
.add-slide-plus-btn.active {
  background: #17cceb;
}

@media (max-width: 760px) {
  .topbar-title-btn,
  .autosave-text,
  .add-slide-hint {
    display: none;
  }
}
</style>

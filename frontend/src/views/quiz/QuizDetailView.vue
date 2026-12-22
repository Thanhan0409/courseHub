<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ChevronDown,
  ChevronUp,
  Clock,
  Globe,
  HelpCircle,
  Pencil,
  Play,
  Radio,
  Share2,
  Sparkles,
  Star,
  Users,
} from 'lucide-vue-next'
import QuizBrandLogo from '../../components/quiz/QuizBrandLogo.vue'
import { QUIZ_CATEGORIES, SLIDE_TYPE_META } from '../../data/mock-quizzes'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

const route = useRoute()
const router = useRouter()
const quizStore = useQuizStore()

const showQuestions = ref(true)
const copiedNotice = ref(false)

const quiz = computed(() => quizStore.getQuizById(String(route.params.quizId ?? '')) ?? null)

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

const backTarget = computed(() => {
  if (route.query.returnTo === 'lesson' && linkedCourseId.value && linkedLessonId.value) {
    return {
      to: {
        name: 'teacher-lesson-detail',
        params: { courseId: linkedCourseId.value, lessonId: linkedLessonId.value },
      },
      label: 'Quay lại bài học',
    }
  }
  if (linkedCourseId.value) {
    return {
      to: {
        name: 'teacher-course-detail',
        params: { courseId: linkedCourseId.value },
        query: { tab: 'content' },
      },
      label: 'Quay lại khóa học',
    }
  }
  return {
    to: '/quiz',
    label: 'Tất cả Quiz',
  }
})

const editorRouteLocation = computed(() => {
  if (!quiz.value) return '/quiz'
  if (linkedCourseId.value && linkedLessonId.value) {
    return {
      name: 'quiz-editor',
      params: { quizId: quiz.value.id },
      query: {
        returnTo: route.query.returnTo === 'lesson' ? 'lesson' : 'course',
        courseId: String(linkedCourseId.value),
        lessonId: String(linkedLessonId.value),
      },
    }
  }
  return { name: 'quiz-editor', params: { quizId: quiz.value.id } }
})

const estimatedMinutes = computed(() => {
  if (!quiz.value) return 0
  const totalSec = quiz.value.slides.reduce((sum, s) => sum + s.timeLimitSeconds + 8, 0)
  return Math.max(1, Math.round(totalSec / 60))
})

const categoryLabel = computed(() => {
  if (!quiz.value) return ''
  return QUIZ_CATEGORIES.find((c) => c.id === quiz.value?.settings.category)?.label ?? 'Khác'
})

async function copySharePin() {
  if (!quiz.value) return
  try {
    await navigator.clipboard.writeText(quiz.value.pin)
  } catch {
    // Fallback silent in non-secure context
  }
  copiedNotice.value = true
  window.setTimeout(() => {
    copiedNotice.value = false
  }, 2000)
}
</script>

<template>
  <div class="quiz-app quiz-light-bg detail-page">
    <header class="detail-topbar">
      <div class="detail-topbar-inner">
        <div class="topbar-left">
          <QuizBrandLogo compact />
          <RouterLink :to="backTarget.to" class="back-pill">
            <ArrowLeft :size="15" />
            <span>{{ backTarget.label }}</span>
          </RouterLink>
        </div>

        <RouterLink v-if="quiz" :to="editorRouteLocation" class="edit-top-link">
          <Pencil :size="14" />
          <span>Mở trong Trình soạn</span>
        </RouterLink>
      </div>
    </header>

    <main v-if="quiz" class="detail-main">
      <!-- Centered Cover Card matching quiz.com Detail page -->
      <section class="detail-hero">
        <div class="cover-frame">
          <img :src="quiz.settings.coverImage" :alt="quiz.settings.title" class="cover-img" />
          <span class="cover-pin-chip">PIN: {{ quiz.pin }}</span>
          <span v-if="quiz.isAiGenerated" class="cover-ai-chip">
            <Sparkles :size="13" /> Tạo bởi A.I.
          </span>
        </div>

        <div class="detail-meta-block">
          <div class="author-row">
            <span class="author-avatar">{{ quiz.authorName.slice(0, 1).toUpperCase() }}</span>
            <span class="author-name">{{ quiz.authorName }}</span>
            <span class="author-handle">{{ quiz.authorHandle }}</span>
            <span class="role-badge">
              {{ quiz.authorRole === 'teacher' ? 'Giảng viên' : 'Học viên' }}
            </span>
          </div>

          <h1 class="detail-title">{{ quiz.settings.title }}</h1>

          <div class="stats-row">
            <span class="stat-pill star">
              <Star :size="15" fill="currentColor" />
              {{ quiz.rating.toFixed(1) }} ({{ quiz.ratingCount }} đánh giá)
            </span>
            <span class="stat-pill">
              <HelpCircle :size="15" />
              {{ quiz.slides.length }} câu hỏi / slide
            </span>
            <span class="stat-pill">
              <Clock :size="15" />
              ~{{ estimatedMinutes }} phút
            </span>
            <span class="stat-pill">
              <Users :size="15" />
              {{ quiz.playCount.toLocaleString('vi-VN') }} lượt chơi
            </span>
            <span class="stat-pill">
              <Globe :size="15" />
              {{ quiz.settings.language === 'en' ? 'Tiếng Anh' : 'Tiếng Việt' }}
            </span>
          </div>

          <div class="cta-row">
            <button
              type="button"
              class="q-btn-3d q-btn-emerald"
              :disabled="quiz.slides.length === 0"
              @click="router.push({ name: 'quiz-play', params: { quizId: quiz.id } })"
            >
              <Play :size="17" fill="currentColor" />
              <span>Chơi ngay (Học viên)</span>
            </button>

            <button
              type="button"
              class="q-btn-3d q-btn-cyan"
              :disabled="quiz.slides.length === 0"
              @click="router.push({ name: 'quiz-lobby', params: { quizId: quiz.id } })"
            >
              <Radio :size="17" />
              <span>Mở phòng trực tiếp (Host PIN)</span>
            </button>

            <button type="button" class="q-btn-3d q-btn-cream" @click="copySharePin">
              <Share2 :size="16" />
              <span>{{ copiedNotice ? 'Đã chép mã PIN!' : `Chia sẻ PIN ${quiz.pin}` }}</span>
            </button>
          </div>

          <p class="detail-desc">{{ quiz.settings.description }}</p>

          <div class="tag-row">
            <span class="tag-chip primary">{{ categoryLabel }}</span>
            <span v-for="tag in quiz.tags" :key="tag" class="tag-chip">#{{ tag }}</span>
          </div>
        </div>
      </section>

      <!-- Questions Preview Accordion -->
      <section class="questions-preview">
        <button
          type="button"
          class="questions-toggle"
          @click="showQuestions = !showQuestions"
        >
          <span>Danh sách câu hỏi ({{ quiz.slides.length }} slide)</span>
          <ChevronUp v-if="showQuestions" :size="20" />
          <ChevronDown v-else :size="20" />
        </button>

        <div v-if="showQuestions" class="question-list">
          <p v-if="quiz.slides.length === 0" class="empty-q-msg">
            Bài quiz chưa có slide nào. Hãy mở Trình soạn để thêm câu hỏi.
          </p>

          <article
            v-for="(slide, idx) in quiz.slides"
            :key="slide.id"
            class="question-preview-card"
          >
            <div class="q-preview-left">
              <span class="q-num">{{ idx + 1 }}</span>
              <img
                v-if="slide.mediaUrl"
                :src="slide.mediaUrl"
                :alt="slide.mediaAlt || slide.question"
                class="q-mini-img"
              />
              <div v-else class="q-mini-placeholder">
                {{ SLIDE_TYPE_META[slide.type].title.slice(0, 2).toUpperCase() }}
              </div>
            </div>

            <div class="q-preview-body">
              <div class="q-preview-badges">
                <span class="type-pill">{{ SLIDE_TYPE_META[slide.type].title }}</span>
                <span class="time-pill">{{ slide.timeLimitSeconds }} giây</span>
              </div>
              <h4>{{ slide.question || '(Chưa nhập nội dung câu hỏi)' }}</h4>

              <div v-if="slide.type === 'buttons'" class="q-choices-mini">
                <span class="choice-chip correct">✓ {{ slide.correctAnswer || 'Chưa nhập' }}</span>
                <span
                  v-for="(f, fIdx) in slide.falseAnswers.filter((x) => x.trim())"
                  :key="fIdx"
                  class="choice-chip"
                >
                  {{ f }}
                </span>
              </div>

              <div v-else-if="slide.type === 'checkboxes'" class="q-choices-mini">
                <span
                  v-for="opt in slide.checkboxOptions.filter((x) => x.text.trim())"
                  :key="opt.id"
                  class="choice-chip"
                  :class="{ correct: opt.isCorrect }"
                >
                  {{ opt.isCorrect ? '✓ ' : '' }}{{ opt.text }}
                </span>
              </div>

              <div v-else-if="slide.type === 'reorder'" class="q-choices-mini">
                <span
                  v-for="(item, rIdx) in slide.reorderItems.filter((x) => x.trim())"
                  :key="rIdx"
                  class="choice-chip"
                >
                  {{ rIdx + 1 }}. {{ item }}
                </span>
              </div>

              <div v-else-if="slide.type === 'range'" class="q-choices-mini">
                <span class="choice-chip correct">
                  Đáp án: {{ slide.rangeCorrectValue ?? '?' }} {{ slide.rangeUnit }}
                </span>
                <span class="choice-chip">
                  Thang: {{ slide.rangeMin }} – {{ slide.rangeMax }} {{ slide.rangeUnit }}
                </span>
              </div>

              <div v-else-if="slide.type === 'type-answer'" class="q-choices-mini">
                <span
                  v-for="(acc, aIdx) in slide.acceptedAnswers.filter((x) => x.trim())"
                  :key="aIdx"
                  class="choice-chip correct"
                >
                  ✓ {{ acc }}
                </span>
              </div>

              <p v-if="slide.funFact" class="q-funfact">
                <strong>Sự thật thú vị:</strong> {{ slide.funFact }}
              </p>
            </div>
          </article>
        </div>
      </section>
    </main>

    <main v-else class="detail-missing">
      <h2>Không tìm thấy bài Quiz</h2>
      <RouterLink to="/quiz" class="q-btn-3d q-btn-emerald">Quay về Quiz Hub</RouterLink>
    </main>
  </div>
</template>

<style scoped>
.detail-page {
  padding-bottom: 72px;
}

.detail-topbar {
  position: sticky;
  top: 0;
  z-index: 30;
  background: rgba(255, 253, 244, 0.96);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid rgba(16, 42, 46, 0.08);
}

.detail-topbar-inner {
  max-width: 980px;
  margin: 0 auto;
  padding: 12px 20px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.back-pill,
.edit-top-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 7px 14px;
  border-radius: 999px;
  background: #e5e3dc;
  color: #19444a;
  font-size: 13px;
  font-weight: 800;
  text-decoration: none;
}

.back-pill:hover,
.edit-top-link:hover {
  background: #d8d5cc;
}

.detail-main {
  max-width: 860px;
  margin: 24px auto 0;
  padding: 0 20px;
}

.cover-frame {
  position: relative;
  padding: 12px;
  border-radius: 22px;
  background: #e5e3dc;
}

.cover-img {
  width: 100%;
  aspect-ratio: 16 / 9;
  object-fit: cover;
  border-radius: 14px;
  display: block;
}

.cover-pin-chip {
  position: absolute;
  bottom: 24px;
  left: 24px;
  padding: 6px 14px;
  border-radius: 999px;
  border: 2.5px solid #0b1618;
  background: #c6ea84;
  color: #0b1618;
  font-size: 14px;
  font-weight: 900;
}

.cover-ai-chip {
  position: absolute;
  top: 24px;
  right: 24px;
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 12px;
  border-radius: 999px;
  border: 2px solid #0b1618;
  background: #6feeff;
  color: #0b1618;
  font-size: 12px;
  font-weight: 900;
}

.detail-meta-block {
  margin-top: 22px;
}

.author-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.author-avatar {
  width: 30px;
  height: 30px;
  border-radius: 999px;
  background: #19444a;
  color: #fffae6;
  font-size: 13px;
  font-weight: 900;
  display: grid;
  place-items: center;
}

.author-name {
  font-size: 14px;
  font-weight: 900;
  color: #102a2e;
}

.author-handle {
  font-size: 13px;
  font-weight: 700;
  color: #6b7d80;
}

.role-badge {
  padding: 2px 9px;
  border-radius: 999px;
  background: #e5e3dc;
  color: #19444a;
  font-size: 11px;
  font-weight: 800;
}

.detail-title {
  margin: 12px 0 14px;
  font-size: clamp(26px, 4vw, 38px);
  font-weight: 900;
  line-height: 1.18;
  color: #0b1618;
}

.stats-row {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 22px;
}

.stat-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 10px;
  background: #eeece4;
  color: #213c40;
  font-size: 13px;
  font-weight: 800;
}

.stat-pill.star {
  background: #fff1d6;
  color: #a15c00;
}

.cta-row {
  display: flex;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 22px;
}

.detail-desc {
  margin: 0 0 16px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.6;
  color: #364e52;
}

.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.tag-chip {
  padding: 5px 12px;
  border-radius: 999px;
  background: #e5e3dc;
  color: #284246;
  font-size: 12px;
  font-weight: 800;
}

.tag-chip.primary {
  background: #19444a;
  color: #fffae6;
}

/* Questions Accordion */
.questions-preview {
  margin-top: 32px;
}

.questions-toggle {
  width: 100%;
  padding: 14px 18px;
  border-radius: 14px;
  border: 2px solid #d7d4cb;
  background: #ffffff;
  color: #0b1618;
  font-size: 16px;
  font-weight: 900;
  display: flex;
  align-items: center;
  justify-content: space-between;
  cursor: pointer;
}

.question-list {
  margin-top: 12px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.empty-q-msg {
  padding: 20px;
  border-radius: 12px;
  background: #eeece4;
  font-weight: 700;
  color: #53696d;
}

.question-preview-card {
  display: flex;
  gap: 16px;
  padding: 16px;
  border-radius: 14px;
  background: #ffffff;
  border: 1.5px solid #e5e3dc;
}

.q-preview-left {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.q-num {
  width: 28px;
  height: 28px;
  border-radius: 999px;
  background: #19444a;
  color: #fffae6;
  font-size: 13px;
  font-weight: 900;
  display: grid;
  place-items: center;
}

.q-mini-img,
.q-mini-placeholder {
  width: 96px;
  height: 60px;
  border-radius: 8px;
  object-fit: cover;
}

.q-mini-placeholder {
  background: #e5e3dc;
  color: #4d6266;
  font-size: 13px;
  font-weight: 900;
  display: grid;
  place-items: center;
}

.q-preview-body {
  flex: 1;
  min-width: 0;
}

.q-preview-badges {
  display: flex;
  gap: 8px;
  margin-bottom: 6px;
}

.type-pill {
  padding: 2px 9px;
  border-radius: 999px;
  background: #daf5f9;
  color: #0b5d69;
  font-size: 11px;
  font-weight: 800;
}

.time-pill {
  padding: 2px 9px;
  border-radius: 999px;
  background: #f2efe6;
  color: #5d6f73;
  font-size: 11px;
  font-weight: 800;
}

.q-preview-body h4 {
  margin: 0 0 10px;
  font-size: 15px;
  font-weight: 900;
  color: #0b1618;
}

.q-choices-mini {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.choice-chip {
  padding: 4px 10px;
  border-radius: 8px;
  background: #f2efe6;
  color: #2f474b;
  font-size: 12px;
  font-weight: 800;
}

.choice-chip.correct {
  background: #d8f5c7;
  color: #1c5c00;
}

.q-funfact {
  margin: 10px 0 0;
  padding: 8px 10px;
  border-radius: 8px;
  background: #faf6e8;
  font-size: 12px;
  font-weight: 700;
  color: #4a5e61;
}

.detail-missing {
  min-height: 60vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
}

@media (max-width: 600px) {
  .question-preview-card {
    flex-direction: column;
  }

  .q-preview-left {
    flex-direction: row;
  }
}
</style>

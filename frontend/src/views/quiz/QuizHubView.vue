<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import {
  BookOpen,
  ChevronLeft,
  ChevronRight,
  Compass,
  FlaskConical,
  Gamepad2,
  Globe,
  GraduationCap,
  HelpCircle,
  Home,
  Landmark,
  Languages,
  Palette,
  Pencil,
  Play,
  Search,
  Sparkles,
  Star,
  Trophy,
  Users,
  X,
} from 'lucide-vue-next'
import QuizBrandLogo from '../../components/quiz/QuizBrandLogo.vue'
import { QUIZ_CATEGORIES } from '../../data/mock-quizzes'
import type { QuizCategoryId, QuizItem } from '../../models/quiz'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

const router = useRouter()
const quizStore = useQuizStore()

const pinInput = ref('')
const pinError = ref('')
const searchOpen = ref(false)
const recentScroller = ref<HTMLElement | null>(null)
const aiScroller = ref<HTMLElement | null>(null)

type CarouselKey = 'recent' | 'ai'

const carouselNav = reactive<Record<CarouselKey, { canBack: boolean; canNext: boolean }>>({
  recent: { canBack: false, canNext: false },
  ai: { canBack: false, canNext: false },
})

let carouselResizeObserver: ResizeObserver | null = null

const categoryIcons: Record<QuizCategoryId, unknown> = {
  all: Home,
  'art-literature': Palette,
  entertainment: Star,
  geography: Globe,
  history: Landmark,
  languages: Languages,
  'science-nature': FlaskConical,
  sports: Trophy,
  trivia: HelpCircle,
}

const activeCategoryLabel = computed(() => {
  return QUIZ_CATEGORIES.find((c) => c.id === quizStore.selectedCategory)?.label ?? 'Trang chủ'
})

function handlePinSubmit() {
  pinError.value = ''
  const raw = pinInput.value.trim()
  if (!raw) {
    pinError.value = 'Nhập mã PIN 6 chữ số (thử: 194 199 hoặc 482 910).'
    return
  }
  const found = quizStore.findQuizByPin(raw)
  if (!found) {
    pinError.value = `Không tìm thấy phòng với mã PIN "${raw}". Thử mã mẫu: 194 199.`
    return
  }
  void router.push({ name: 'quiz-lobby', params: { quizId: found.id } })
}

function openNewEditor() {
  const draft = quizStore.createDraftQuiz('Bài Quiz mới của tôi')
  void router.push({ name: 'quiz-editor', params: { quizId: draft.id } })
}

function openQuizDetail(quiz: QuizItem) {
  void router.push({ name: 'quiz-detail', params: { quizId: quiz.id } })
}

function openQuizPlay(quiz: QuizItem) {
  void router.push({ name: 'quiz-play', params: { quizId: quiz.id } })
}

function openQuizEdit(quiz: QuizItem) {
  void router.push({ name: 'quiz-editor', params: { quizId: quiz.id } })
}

function getCarouselEl(key: CarouselKey): HTMLElement | null {
  return key === 'recent' ? recentScroller.value : aiScroller.value
}

function updateCarouselNav(key: CarouselKey) {
  const el = getCarouselEl(key)
  if (!el) {
    carouselNav[key].canBack = false
    carouselNav[key].canNext = false
    return
  }
  const tolerance = 4
  const maxScroll = Math.max(0, el.scrollWidth - el.clientWidth)
  carouselNav[key].canBack = el.scrollLeft > tolerance
  carouselNav[key].canNext = maxScroll > tolerance && el.scrollLeft < maxScroll - tolerance
}

function syncAllCarousels() {
  void nextTick(() => {
    updateCarouselNav('recent')
    updateCarouselNav('ai')
  })
}

function scrollRow(key: CarouselKey, direction: 1 | -1) {
  const el = getCarouselEl(key)
  if (!el) return
  const firstCard = el.querySelector<HTMLElement>('.quiz-card')
  if (!firstCard) return

  const style = window.getComputedStyle(el)
  const gap = Number.parseFloat(style.columnGap || style.gap) || 16
  const step = firstCard.getBoundingClientRect().width + gap
  if (step <= 0) return

  const visibleCount = Math.max(1, Math.round((el.clientWidth + gap) / step))
  const currentIndex =
    direction > 0
      ? Math.floor((el.scrollLeft + 4) / step)
      : Math.ceil((el.scrollLeft - 4) / step)
  const maxScroll = Math.max(0, el.scrollWidth - el.clientWidth)
  const targetLeft = Math.max(0, Math.min(maxScroll, (currentIndex + direction * visibleCount) * step))

  el.scrollTo({ left: targetLeft, behavior: 'smooth' })
}

function observeCarousels() {
  if (typeof ResizeObserver === 'undefined') return
  carouselResizeObserver?.disconnect()
  carouselResizeObserver = new ResizeObserver(() => {
    updateCarouselNav('recent')
    updateCarouselNav('ai')
  })
  if (recentScroller.value) carouselResizeObserver.observe(recentScroller.value)
  if (aiScroller.value) carouselResizeObserver.observe(aiScroller.value)
}

watch(
  () => [quizStore.selectedCategory, quizStore.searchQuery],
  () => {
    void nextTick(() => {
      if (recentScroller.value) recentScroller.value.scrollLeft = 0
      if (aiScroller.value) aiScroller.value.scrollLeft = 0
      observeCarousels()
      updateCarouselNav('recent')
      updateCarouselNav('ai')
    })
  },
)

watch(
  () => [quizStore.recentlyPublished.length, quizStore.aiGeneratedQuizzes.length],
  () => {
    void nextTick(() => {
      observeCarousels()
      updateCarouselNav('recent')
      updateCarouselNav('ai')
    })
  },
)

onMounted(() => {
  observeCarousels()
  syncAllCarousels()
  window.addEventListener('resize', syncAllCarousels)
})

onUnmounted(() => {
  carouselResizeObserver?.disconnect()
  window.removeEventListener('resize', syncAllCarousels)
})
</script>

<template>
  <div class="quiz-app quiz-light-bg hub-page">
    <!-- Top Header matching Figma image 1 -->
    <header class="hub-header">
      <div class="hub-header-inner">
        <div class="hub-brand-group">
          <QuizBrandLogo />
          <RouterLink to="/" class="hub-back-home" title="Về CourseHub">
            <BookOpen :size="15" />
            <span>CourseHub</span>
          </RouterLink>
        </div>

        <form class="pin-banner" @submit.prevent="handlePinSubmit">
          <label class="pin-label" for="quiz-pin-input">Tham gia game? Nhập mã PIN:</label>
          <div class="pin-input-group">
            <input
              id="quiz-pin-input"
              v-model="pinInput"
              type="text"
              inputmode="numeric"
              maxlength="7"
              placeholder="194 199"
              class="pin-input"
              @input="pinError = ''"
            />
            <button type="submit" class="pin-go-btn" aria-label="Vào phòng bằng mã PIN">
              <ChevronRight :size="18" />
            </button>
          </div>
        </form>

        <div class="hub-actions">
          <button
            class="icon-circle-btn"
            type="button"
            :aria-label="searchOpen ? 'Đóng tìm kiếm' : 'Tìm kiếm bài quiz'"
            @click="searchOpen = !searchOpen"
          >
            <X v-if="searchOpen" :size="18" />
            <Search v-else :size="18" />
          </button>

          <div class="role-toggle" role="group" aria-label="Chế độ hiển thị vai trò">
            <button
              type="button"
              :class="{ active: quizStore.activeRole === 'student' }"
              @click="quizStore.activeRole = 'student'"
            >
              <Gamepad2 :size="14" />
              <span>Học viên</span>
            </button>
            <button
              type="button"
              :class="{ active: quizStore.activeRole === 'teacher' }"
              @click="quizStore.activeRole = 'teacher'"
            >
              <GraduationCap :size="14" />
              <span>Giảng viên</span>
            </button>
          </div>

          <RouterLink to="/auth" class="q-btn-3d q-btn-lime hub-signin-btn">
            Đăng nhập
          </RouterLink>
        </div>
      </div>

      <p v-if="pinError" class="pin-error-banner">
        {{ pinError }}
      </p>

      <div v-if="searchOpen" class="hub-search-bar">
        <div class="hub-search-inner">
          <Search :size="18" class="search-icon" />
          <input
            v-model="quizStore.searchQuery"
            type="search"
            placeholder="Tìm theo tiêu đề, môn học, thẻ chủ đề (ví dụ: Vue 3, Địa lý, Tiếng Anh)..."
            class="hub-search-input"
          />
          <button
            v-if="quizStore.searchQuery"
            type="button"
            class="hub-search-clear"
            @click="quizStore.searchQuery = ''"
          >
            Xóa
          </button>
        </div>
      </div>
    </header>

    <!-- Category Icon Strip -->
    <nav class="category-strip" aria-label="Danh mục Quiz">
      <div class="category-strip-inner">
        <button
          v-for="cat in QUIZ_CATEGORIES"
          :key="cat.id"
          type="button"
          class="category-pill"
          :class="{ active: quizStore.selectedCategory === cat.id }"
          @click="quizStore.selectedCategory = cat.id"
        >
          <span class="cat-icon-badge" :style="{ backgroundColor: cat.accent }">
            <component :is="categoryIcons[cat.id]" :size="20" :stroke-width="2.4" />
          </span>
          <span class="cat-label">{{ cat.label }}</span>
        </button>
      </div>
    </nav>

    <main class="hub-main">
      <!-- Two Hero CTA Cards matching Figma image 1 -->
      <section class="hero-grid" aria-label="Tạo bài quiz nhanh">
        <article class="hero-card">
          <div class="hero-art" aria-hidden="true">
            <svg viewBox="0 0 180 165" class="hero-svg">
              <circle cx="92" cy="58" r="27" fill="#FFFAE6" stroke="#0B1618" stroke-width="4" />
              <path d="M68 48 C72 24, 112 22, 117 44 C105 38, 82 38, 68 48 Z" fill="#19444A" stroke="#FFFAE6" stroke-width="3" />
              <circle cx="83" cy="58" r="3.5" fill="#19444A" />
              <circle cx="101" cy="58" r="3.5" fill="#19444A" />
              <path d="M86 70 Q92 75 98 70" fill="none" stroke="#19444A" stroke-width="3" stroke-linecap="round" />
              <path d="M56 124 C56 96, 128 96, 128 124 L120 144 L64 144 Z" fill="#FFFAE6" stroke="#0B1618" stroke-width="4" />
              <polygon points="48,136 138,120 156,144 66,158" fill="#FFFAE6" stroke="#0B1618" stroke-width="4" />
              <line x1="138" y1="74" x2="152" y2="62" stroke="#6FEEFF" stroke-width="3" stroke-linecap="round" />
              <line x1="148" y1="90" x2="164" y2="86" stroke="#C6EA84" stroke-width="3" stroke-linecap="round" />
              <circle cx="42" cy="48" r="4" fill="#FFC679" />
              <path d="M132 36 L136 46 L146 50 L136 54 L132 64 L128 54 L118 50 L128 46 Z" fill="#FFFAE6" />
            </svg>
          </div>
          <div class="hero-copy">
            <h2>Tạo bài quiz</h2>
            <p>
              {{
                quizStore.activeRole === 'teacher'
                  ? 'Soạn 9 dạng câu hỏi tương tác · Hỗ trợ tối đa 300 học viên'
                  : 'Tự tạo bộ đề ôn tập và mời bạn bè cùng thi đấu miễn phí'
              }}
            </p>
            <button type="button" class="q-btn-3d q-btn-emerald" @click="openNewEditor">
              Trình soạn Quiz
            </button>
          </div>
        </article>

        <article class="hero-card">
          <div class="hero-art" aria-hidden="true">
            <svg viewBox="0 0 180 165" class="hero-svg">
              <circle cx="88" cy="60" r="27" fill="#FFFAE6" stroke="#0B1618" stroke-width="4" />
              <path d="M65 48 C70 25, 110 26, 114 48 C100 40, 79 42, 65 48 Z" fill="#19444A" stroke="#FFFAE6" stroke-width="3" />
              <circle cx="80" cy="60" r="3.5" fill="#19444A" />
              <circle cx="98" cy="60" r="3.5" fill="#19444A" />
              <path d="M83 72 Q90 77 97 72" fill="none" stroke="#19444A" stroke-width="3" stroke-linecap="round" />
              <path d="M52 146 C52 104, 118 100, 122 146 Z" fill="#FFFAE6" stroke="#0B1618" stroke-width="4" />
              <path d="M122 104 L142 74 M128 110 L152 84" stroke="#FFFAE6" stroke-width="7" stroke-linecap="round" />
              <path d="M36 44 L40 54 L50 58 L40 62 L36 72 L32 62 L22 58 L32 54 Z" fill="#6FEEFF" />
              <circle cx="144" cy="48" r="5" fill="#FFC679" />
              <circle cx="154" cy="118" r="4" fill="#FF94AB" />
            </svg>
          </div>
          <div class="hero-copy">
            <h2>A.I.</h2>
            <p>Tạo bộ câu hỏi tự động từ bất kỳ chủ đề nào hoặc tải lên tệp PDF</p>
            <RouterLink to="/quiz/ai-generator" class="q-btn-3d q-btn-cyan">
              <Sparkles :size="16" />
              <span>Tạo Quiz bằng AI</span>
            </RouterLink>
          </div>
        </article>
      </section>

      <!-- Recently Published Section -->
      <section class="quiz-shelf">
        <div class="shelf-head">
          <div>
            <h3>
              {{
                quizStore.selectedCategory === 'all'
                  ? 'Mới xuất bản gần đây'
                  : `Danh mục: ${activeCategoryLabel}`
              }}
            </h3>
            <span class="shelf-sub">
              Hiển thị {{ quizStore.recentlyPublished.length }} bộ quiz · Nhấn vào thẻ để xem chi tiết hoặc chơi ngay
            </span>
          </div>
          <button
            v-if="quizStore.selectedCategory !== 'all' || quizStore.searchQuery"
            type="button"
            class="shelf-reset-btn"
            @click="
              () => {
                quizStore.selectedCategory = 'all'
                quizStore.searchQuery = ''
              }
            "
          >
            Xem tất cả
          </button>
        </div>

        <div v-if="quizStore.recentlyPublished.length === 0" class="empty-shelf">
          <Compass :size="36" />
          <p>Chưa tìm thấy bài quiz phù hợp với bộ lọc hiện tại.</p>
          <button type="button" class="q-btn-3d q-btn-emerald" @click="openNewEditor">
            Tạo bài quiz đầu tiên
          </button>
        </div>

        <div v-else class="carousel-wrap">
          <Transition name="carousel-fade">
            <button
              v-if="carouselNav.recent.canBack"
              type="button"
              class="carousel-nav-btn carousel-back-btn"
              aria-label="Xem các quiz trước đó"
              @click="scrollRow('recent', -1)"
            >
              <ChevronLeft :size="30" :stroke-width="2.4" />
            </button>
          </Transition>

          <div
            ref="recentScroller"
            class="quiz-carousel"
            @scroll="updateCarouselNav('recent')"
          >
            <article
              v-for="quiz in quizStore.recentlyPublished"
              :key="quiz.id"
              class="quiz-card"
              @click="openQuizDetail(quiz)"
            >
              <div class="quiz-thumb-wrap">
                <img :src="quiz.settings.coverImage" :alt="quiz.settings.title" class="quiz-thumb" />
                <span class="thumb-badge count">{{ quiz.slides.length }} slide</span>
                <span class="thumb-badge pin">PIN {{ quiz.pin }}</span>
                <span v-if="quiz.isAiGenerated" class="thumb-badge ai">
                  <Sparkles :size="11" /> AI
                </span>
              </div>

              <div class="quiz-card-body">
                <h4>{{ quiz.settings.title }}</h4>
                <p class="quiz-card-meta">
                  <span>{{ quiz.authorName }}</span>
                  <span>·</span>
                  <span class="meta-rating"><Star :size="12" fill="currentColor" /> {{ quiz.rating.toFixed(1) }}</span>
                  <span>·</span>
                  <span><Users :size="12" /> {{ quiz.playCount.toLocaleString('vi-VN') }}</span>
                </p>

                <div class="quiz-card-actions" @click.stop>
                  <button type="button" class="card-action play" @click="openQuizPlay(quiz)">
                    <Play :size="13" fill="currentColor" />
                    <span>Chơi ngay</span>
                  </button>
                  <button
                    v-if="quizStore.activeRole === 'teacher'"
                    type="button"
                    class="card-action edit"
                    @click="openQuizEdit(quiz)"
                  >
                    <Pencil :size="13" />
                    <span>Chỉnh sửa</span>
                  </button>
                  <button
                    v-else
                    type="button"
                    class="card-action lobby"
                    @click="router.push({ name: 'quiz-lobby', params: { quizId: quiz.id } })"
                  >
                    <span>Vào phòng</span>
                  </button>
                </div>
              </div>
            </article>
          </div>

          <Transition name="carousel-fade">
            <button
              v-if="carouselNav.recent.canNext"
              type="button"
              class="carousel-nav-btn carousel-next-btn"
              aria-label="Xem các quiz tiếp theo"
              @click="scrollRow('recent', 1)"
            >
              <ChevronRight :size="30" :stroke-width="2.4" />
            </button>
          </Transition>
        </div>
      </section>

      <!-- AI Generated & Popular Section -->
      <section v-if="quizStore.aiGeneratedQuizzes.length > 0" class="quiz-shelf">
        <div class="shelf-head">
          <div>
            <h3>Quiz phổ biến tạo bởi A.I.</h3>
            <span class="shelf-sub">Khởi tạo nhanh từ chủ đề hoặc PDF và tùy biến thêm trong trình soạn</span>
          </div>
          <RouterLink to="/quiz/ai-generator" class="shelf-link">Tạo thêm bằng AI →</RouterLink>
        </div>

        <div class="carousel-wrap">
          <Transition name="carousel-fade">
            <button
              v-if="carouselNav.ai.canBack"
              type="button"
              class="carousel-nav-btn carousel-back-btn"
              aria-label="Xem các quiz AI trước đó"
              @click="scrollRow('ai', -1)"
            >
              <ChevronLeft :size="30" :stroke-width="2.4" />
            </button>
          </Transition>

          <div
            ref="aiScroller"
            class="quiz-carousel"
            @scroll="updateCarouselNav('ai')"
          >
            <article
              v-for="quiz in quizStore.aiGeneratedQuizzes"
              :key="`ai-${quiz.id}`"
              class="quiz-card"
              @click="openQuizDetail(quiz)"
            >
              <div class="quiz-thumb-wrap">
                <img :src="quiz.settings.coverImage" :alt="quiz.settings.title" class="quiz-thumb" />
                <span class="thumb-badge count">{{ quiz.slides.length }} slide</span>
                <span class="thumb-badge ai"><Sparkles :size="11" /> AI</span>
              </div>
              <div class="quiz-card-body">
                <h4>{{ quiz.settings.title }}</h4>
                <p class="quiz-card-meta">
                  <span>{{ quiz.authorName }}</span>
                  <span>·</span>
                  <span><Users :size="12" /> {{ quiz.playCount.toLocaleString('vi-VN') }} lượt chơi</span>
                </p>
              </div>
            </article>
          </div>

          <Transition name="carousel-fade">
            <button
              v-if="carouselNav.ai.canNext"
              type="button"
              class="carousel-nav-btn carousel-next-btn"
              aria-label="Xem các quiz AI tiếp theo"
              @click="scrollRow('ai', 1)"
            >
              <ChevronRight :size="30" :stroke-width="2.4" />
            </button>
          </Transition>
        </div>
      </section>
    </main>
  </div>
</template>

<style scoped>
.hub-page {
  padding-bottom: 64px;
}

.hub-header {
  position: sticky;
  top: 0;
  z-index: 40;
  background: rgba(255, 253, 244, 0.96);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid rgba(16, 42, 46, 0.08);
}

.hub-header-inner {
  max-width: 1320px;
  margin: 0 auto;
  padding: 12px 20px;
  display: flex;
  align-items: center;
  gap: 16px;
}

.hub-brand-group {
  display: flex;
  align-items: center;
  gap: 10px;
}

.hub-back-home {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 5px 10px;
  border-radius: 999px;
  background: #e5e3dc;
  color: #19444a;
  font-size: 12px;
  font-weight: 800;
  text-decoration: none;
}

.hub-back-home:hover {
  background: #d7d4cb;
}

.pin-banner {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 14px;
  padding: 10px 20px;
  border-radius: 14px;
  background: #ffa49c;
  background: linear-gradient(90deg, #ffaba4 0%, #ff97a6 100%);
}

.pin-label {
  font-weight: 900;
  font-size: 15px;
  color: #0b1618;
  white-space: nowrap;
}

.pin-input-group {
  display: flex;
  align-items: center;
  background: #ffffff;
  border: 3px solid #0b1618;
  border-radius: 999px;
  padding: 2px 4px 2px 14px;
  width: min(100%, 230px);
}

.pin-input {
  width: 100%;
  border: 0;
  outline: none;
  background: transparent;
  font-size: 16px;
  font-weight: 900;
  letter-spacing: 0.08em;
  text-align: center;
  color: #0b1618;
}

.pin-input::placeholder {
  color: #9aa2a4;
}

.pin-go-btn {
  width: 32px;
  height: 32px;
  border-radius: 999px;
  border: 0;
  background: #19444a;
  color: #fffae6;
  display: grid;
  place-items: center;
  cursor: pointer;
  flex-shrink: 0;
}

.pin-go-btn:hover {
  background: #23616a;
}

.pin-error-banner {
  max-width: 1320px;
  margin: 0 auto 8px;
  padding: 0 20px;
  text-align: center;
  color: #b4234a;
  font-size: 13px;
  font-weight: 800;
}

.hub-actions {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-shrink: 0;
}

.icon-circle-btn {
  width: 42px;
  height: 42px;
  border-radius: 999px;
  border: 0;
  background: #e5e3dc;
  color: #102a2e;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.icon-circle-btn:hover {
  background: #d8d5cc;
}

.role-toggle {
  display: inline-flex;
  padding: 3px;
  border-radius: 999px;
  background: #e5e3dc;
  gap: 2px;
}

.role-toggle button {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 12px;
  border: 0;
  border-radius: 999px;
  background: transparent;
  color: #365054;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.role-toggle button.active {
  background: #19444a;
  color: #fffae6;
}

.hub-signin-btn {
  padding: 8px 20px;
  font-size: 14px;
}

.hub-search-bar {
  border-top: 1px solid rgba(16, 42, 46, 0.08);
  padding: 10px 20px;
  background: #fffae6;
}

.hub-search-inner {
  max-width: 780px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 16px;
  border-radius: 999px;
  border: 2px solid #0b1618;
  background: #ffffff;
}

.search-icon {
  color: #4f666a;
}

.hub-search-input {
  flex: 1;
  border: 0;
  outline: none;
  font-size: 14px;
  font-weight: 700;
}

.hub-search-clear {
  border: 0;
  background: #e5e3dc;
  border-radius: 999px;
  padding: 4px 10px;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

/* Categories */
.category-strip {
  max-width: 1320px;
  margin: 10px auto 0;
  padding: 0 20px;
}

.category-strip-inner {
  display: flex;
  align-items: stretch;
  justify-content: space-between;
  gap: 10px;
  overflow-x: auto;
  padding: 6px 0 10px;
}

.category-pill {
  position: relative;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  min-width: 86px;
  padding: 6px 8px 10px;
  border: 0;
  background: transparent;
  color: #465b5e;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
  flex-shrink: 0;
}

.cat-icon-badge {
  width: 40px;
  height: 40px;
  border-radius: 13px;
  border: 2.5px solid #0b1618;
  color: #0b1618;
  display: grid;
  place-items: center;
  box-shadow: 0 2px 0 #0b1618;
  transition: transform 0.14s ease;
}

.category-pill:hover .cat-icon-badge {
  transform: translateY(-2px);
}

.category-pill.active {
  color: #0b1618;
}

.category-pill.active::after {
  content: '';
  position: absolute;
  bottom: 0;
  left: 18px;
  right: 18px;
  height: 3.5px;
  border-radius: 999px;
  background: #0b1618;
}

.cat-label {
  white-space: nowrap;
}

/* Main */
.hub-main {
  max-width: 1320px;
  margin: 14px auto 0;
  padding: 0 20px;
}

.hero-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 18px;
}

.hero-card {
  border-radius: 18px;
  background: #19444a;
  color: #fffae6;
  padding: 26px 32px;
  display: flex;
  align-items: center;
  gap: 24px;
  min-height: 230px;
  box-shadow: 0 10px 26px rgba(19, 51, 56, 0.15);
}

.hero-art {
  width: 170px;
  flex-shrink: 0;
}

.hero-svg {
  width: 100%;
  height: auto;
  display: block;
}

.hero-copy {
  flex: 1;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
}

.hero-copy h2 {
  margin: 0 0 8px;
  font-size: clamp(26px, 3vw, 38px);
  font-weight: 900;
  letter-spacing: -0.02em;
  color: #ffffff;
}

.hero-copy p {
  margin: 0 0 20px;
  max-width: 290px;
  font-size: 15px;
  font-weight: 700;
  line-height: 1.45;
  color: #d7ecee;
}

/* Quiz Shelves */
.quiz-shelf {
  margin-top: 30px;
}

.shelf-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.shelf-head h3 {
  margin: 0;
  font-size: 20px;
  font-weight: 900;
  color: #0b1618;
}

.shelf-sub {
  font-size: 13px;
  font-weight: 700;
  color: #5d7074;
}

.shelf-reset-btn,
.shelf-link {
  border: 0;
  background: transparent;
  color: #008657;
  font-size: 14px;
  font-weight: 800;
  text-decoration: none;
  cursor: pointer;
}

.carousel-wrap {
  position: relative;
}

.quiz-carousel {
  --cards-per-view: 4;
  --card-gap: 16px;
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: calc(
    (100% - (var(--cards-per-view) - 1) * var(--card-gap)) / var(--cards-per-view)
  );
  gap: var(--card-gap);
  overflow-x: auto;
  scroll-snap-type: x mandatory;
  scroll-behavior: smooth;
  padding: 4px 0 6px;
  scrollbar-width: none;
  -ms-overflow-style: none;
}

.quiz-carousel::-webkit-scrollbar {
  display: none;
}

.carousel-nav-btn {
  position: absolute;
  top: 50%;
  transform: translateY(-50%);
  z-index: 5;
  width: 56px;
  height: 56px;
  border-radius: 999px;
  border: 0;
  background: rgba(255, 253, 244, 0.72);
  backdrop-filter: blur(6px);
  color: #102a2e;
  display: grid;
  place-items: center;
  box-shadow: 0 6px 18px rgba(16, 42, 46, 0.18);
  cursor: pointer;
  transition: background-color 0.18s ease, transform 0.16s ease, box-shadow 0.18s ease;
}

.carousel-nav-btn:hover {
  background: rgba(255, 253, 244, 0.92);
  transform: translateY(-50%) scale(1.06);
  box-shadow: 0 8px 22px rgba(16, 42, 46, 0.24);
}

.carousel-nav-btn:active {
  transform: translateY(-50%) scale(0.97);
}

.carousel-next-btn {
  right: 8px;
}

.carousel-back-btn {
  left: 8px;
}

.carousel-fade-enter-active,
.carousel-fade-leave-active {
  transition: opacity 0.2s ease, transform 0.2s ease;
}

.carousel-fade-enter-from,
.carousel-fade-leave-to {
  opacity: 0;
  transform: translateY(-50%) scale(0.9);
}

.quiz-card {
  scroll-snap-align: start;
  border-radius: 14px;
  background: #ffffff;
  border: 2px solid #e5e3dc;
  overflow: hidden;
  cursor: pointer;
  transition: transform 0.16s ease, box-shadow 0.16s ease, border-color 0.16s ease;
  display: flex;
  flex-direction: column;
}

.quiz-card:hover {
  transform: translateY(-3px);
  border-color: #19444a;
  box-shadow: 0 12px 24px rgba(19, 51, 56, 0.12);
}

.quiz-thumb-wrap {
  position: relative;
  aspect-ratio: 16 / 10;
  overflow: hidden;
  background: #19444a;
}

.quiz-thumb {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.thumb-badge {
  position: absolute;
  padding: 3px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 800;
  display: inline-flex;
  align-items: center;
  gap: 3px;
}

.thumb-badge.count {
  bottom: 8px;
  left: 8px;
  background: rgba(3, 29, 33, 0.85);
  color: #fffae6;
}

.thumb-badge.pin {
  bottom: 8px;
  right: 8px;
  background: #c6ea84;
  color: #0b1618;
}

.thumb-badge.ai {
  top: 8px;
  right: 8px;
  background: #6feeff;
  color: #0b1618;
}

.quiz-card-body {
  padding: 12px 14px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  flex: 1;
}

.quiz-card-body h4 {
  margin: 0;
  font-size: 15px;
  font-weight: 900;
  line-height: 1.35;
  color: #102a2e;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.quiz-card-meta {
  margin: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 5px;
  font-size: 12px;
  font-weight: 700;
  color: #627579;
}

.meta-rating {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  color: #d98200;
}

.quiz-card-actions {
  margin-top: auto;
  padding-top: 6px;
  display: flex;
  gap: 8px;
}

.card-action {
  flex: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 7px 10px;
  border-radius: 9px;
  border: 0;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.card-action.play {
  background: #00a76d;
  color: #ffffff;
}

.card-action.play:hover {
  background: #008657;
}

.card-action.edit,
.card-action.lobby {
  background: #eef1ef;
  color: #19444a;
}

.card-action.edit:hover,
.card-action.lobby:hover {
  background: #dfe5e2;
}

.empty-shelf {
  padding: 44px 20px;
  border-radius: 18px;
  border: 2px dashed #c8c5bc;
  text-align: center;
  color: #5a6d70;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
}

@media (max-width: 1080px) {
  .hub-header-inner {
    flex-wrap: wrap;
  }

  .pin-banner {
    order: 3;
    flex: 1 1 100%;
  }

  .hero-grid {
    grid-template-columns: 1fr;
  }

  .quiz-carousel {
    --cards-per-view: 3;
  }
}

@media (max-width: 768px) {
  .quiz-carousel {
    --cards-per-view: 2;
  }
}

@media (max-width: 640px) {
  .hero-card {
    flex-direction: column;
    padding: 22px 20px;
  }

  .hero-art {
    width: 128px;
  }

  .pin-banner {
    flex-direction: column;
    gap: 8px;
  }

  .role-toggle span {
    display: none;
  }

  .hub-signin-btn {
    padding: 8px 14px;
    font-size: 13px;
  }

  .carousel-nav-btn {
    width: 48px;
    height: 48px;
  }
}

@media (max-width: 480px) {
  .quiz-carousel {
    --cards-per-view: 1;
  }
}
</style>

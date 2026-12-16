<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  Check,
  Download,
  Equal,
  FastForward,
  FileBarChart2,
  MapPin,
  Pause,
  Play,
  RotateCcw,
  Star,
  Trophy,
  X,
} from 'lucide-vue-next'
import type { QuizAnswerRecord, QuizLobbyPlayer, QuizSlide } from '../../models/quiz'
import { useQuizStore } from '../../stores/quiz'
import '../../styles/quiz.css'

type PlayPhase = 'question' | 'feedback' | 'scoreboard' | 'podium' | 'report'

interface ReorderPlayItem {
  id: string
  text: string
  colorIdx: number
}

interface ScoreboardEntry extends QuizLobbyPlayer {
  previousScore: number
  displayScore: number
  lastDelta: number
  previousRank: number
  rankDelta: number
}

const route = useRoute()
const router = useRouter()
const quizStore = useQuizStore()

const isPreviewMode = computed(() => route.query.preview === '1')
const quiz = computed(() => quizStore.getQuizById(String(route.params.quizId ?? '')) ?? null)

const slideThemes = ['#19444A', '#47425D', '#72454E', '#224867']

const currentIndex = ref(0)
const phase = ref<PlayPhase>('question')
const paused = ref(false)
const remainingSeconds = ref(20)
const livePoints = ref(1000)
const userRating = ref(5)
const ratingSubmitted = ref(false)

// Per-slide answer state
const buttonOptions = ref<string[]>([])
const selectedButton = ref<string | null>(null)
const selectedCheckboxIds = ref<string[]>([])
const orderedItems = ref<ReorderPlayItem[]>([])
const reorderListRef = ref<HTMLElement | null>(null)
const draggingReorderId = ref<string | null>(null)
const dragStartY = ref(0)
const dragOffsetY = ref(0)
const rangeGuess = ref(0)
const typedAnswer = ref('')
const pinGuess = ref<{ x: number; y: number } | null>(null)

// Scoring & report history
const totalScore = ref(0)
const lastEarnedPoints = ref(0)
const lastWasCorrect = ref(false)
const answerRecords = ref<QuizAnswerRecord[]>([])
const scoreboardPlayers = ref<ScoreboardEntry[]>([])
const scoreboardAnimating = ref(false)
const scoreboardRevealed = ref(false)

let countdownInterval: number | null = null
let scoreboardDelayTimer: number | null = null
let scoreboardRafId: number | null = null

const currentSlide = computed<QuizSlide | null>(() => {
  if (!quiz.value) return null
  return quiz.value.slides[currentIndex.value] ?? null
})

const currentThemeBg = computed(() => {
  return slideThemes[currentIndex.value % slideThemes.length] ?? '#19444A'
})

const timerPercent = computed(() => {
  if (!currentSlide.value || currentSlide.value.timeLimitSeconds <= 0) return 0
  return Math.max(0, Math.min(100, (remainingSeconds.value / currentSlide.value.timeLimitSeconds) * 100))
})

const rankedPlayers = computed(() => {
  return [...scoreboardPlayers.value].sort(
    (a, b) => b.score - a.score || a.previousRank - b.previousRank,
  )
})

const displayRankedPlayers = computed(() => {
  return [...scoreboardPlayers.value].sort(
    (a, b) => b.displayScore - a.displayScore || a.previousRank - b.previousRank,
  )
})

const accuracyPercent = computed(() => {
  const gradable = answerRecords.value.filter((r) => r.slideType !== 'info')
  if (gradable.length === 0) return 100
  const correctCount = gradable.filter((r) => r.isCorrect).length
  return Math.round((correctCount / gradable.length) * 100)
})

function shuffleArray<T>(items: T[]): T[] {
  const arr = [...items]
  for (let i = arr.length - 1; i > 0; i -= 1) {
    const j = Math.floor(Math.random() * (i + 1))
    const tmp = arr[i]!
    arr[i] = arr[j]!
    arr[j] = tmp
  }
  return arr
}

function cleanupReorderDrag() {
  draggingReorderId.value = null
  dragOffsetY.value = 0
  window.removeEventListener('pointermove', onReorderPointerMove)
  window.removeEventListener('pointerup', onReorderPointerUp)
  window.removeEventListener('pointercancel', onReorderPointerUp)
}

function stopTimer() {
  if (countdownInterval !== null) {
    window.clearInterval(countdownInterval)
    countdownInterval = null
  }
}

function stopScoreboardAnimation() {
  if (scoreboardDelayTimer !== null) {
    window.clearTimeout(scoreboardDelayTimer)
    scoreboardDelayTimer = null
  }
  if (scoreboardRafId !== null) {
    window.cancelAnimationFrame(scoreboardRafId)
    scoreboardRafId = null
  }
  scoreboardAnimating.value = false
}

function startScoreboardAnimation() {
  stopScoreboardAnimation()
  scoreboardRevealed.value = false
  scoreboardAnimating.value = true

  // Start from previous scores so user sees the before-state & delta pop-in
  scoreboardPlayers.value = scoreboardPlayers.value.map((player) => ({
    ...player,
    displayScore: player.previousScore,
  }))

  scoreboardDelayTimer = window.setTimeout(() => {
    scoreboardRevealed.value = true
    const durationMs = 980
    const startTime = performance.now()

    const step = (now: number) => {
      const progress = Math.min(1, (now - startTime) / durationMs)
      const eased = 1 - Math.pow(1 - progress, 3)

      scoreboardPlayers.value = scoreboardPlayers.value.map((player) => ({
        ...player,
        displayScore:
          progress >= 1
            ? player.score
            : Math.round(player.previousScore + (player.score - player.previousScore) * eased),
      }))

      if (progress < 1) {
        scoreboardRafId = window.requestAnimationFrame(step)
      } else {
        scoreboardRafId = null
        scoreboardAnimating.value = false
      }
    }

    scoreboardRafId = window.requestAnimationFrame(step)
  }, 340)
}

function initSession() {
  stopTimer()
  stopScoreboardAnimation()
  currentIndex.value = 0
  totalScore.value = 0
  answerRecords.value = []
  ratingSubmitted.value = false
  userRating.value = 5

  quizStore.resetLobby()
  scoreboardPlayers.value = quizStore.lobbyPlayers.map((p, idx) => ({
    ...p,
    score: 0,
    previousScore: 0,
    displayScore: 0,
    lastDelta: 0,
    previousRank: idx,
    rankDelta: 0,
  }))

  if (quiz.value && quiz.value.slides.length > 0) {
    setupSlide(0)
  }
}

function setupSlide(index: number) {
  stopTimer()
  cleanupReorderDrag()
  const slide = quiz.value?.slides[index]
  if (!slide) {
    phase.value = 'podium'
    return
  }

  currentIndex.value = index
  phase.value = 'question'
  paused.value = false
  remainingSeconds.value = slide.timeLimitSeconds
  livePoints.value = slide.type === 'info' ? 0 : 1000
  selectedButton.value = null
  selectedCheckboxIds.value = []
  typedAnswer.value = ''
  pinGuess.value = null
  lastEarnedPoints.value = 0
  lastWasCorrect.value = false

  if (slide.type === 'buttons') {
    const choices = [slide.correctAnswer, ...slide.falseAnswers].filter((c) => c.trim().length > 0)
    buttonOptions.value = quiz.value?.settings.shuffleAnswers ? shuffleArray(choices) : choices
  } else if (slide.type === 'reorder') {
    const validItems: ReorderPlayItem[] = slide.reorderItems
      .filter((item) => item.trim().length > 0)
      .map((text, idx) => ({
        id: `${slide.id}-ro-${idx}`,
        text,
        colorIdx: idx % 4,
      }))
    const shuffled = shuffleArray(validItems)
    if (
      shuffled.length > 1 &&
      shuffled.every((item, idx) => item.text === validItems[idx]?.text)
    ) {
      const first = shuffled[0]!
      shuffled[0] = shuffled[1]!
      shuffled[1] = first
    }
    orderedItems.value = shuffled
  } else if (slide.type === 'range') {
    rangeGuess.value = Math.round((slide.rangeMin + slide.rangeMax) / 2)
  }

  countdownInterval = window.setInterval(() => {
    if (paused.value || phase.value !== 'question') return
    remainingSeconds.value = Math.max(0, Number((remainingSeconds.value - 0.2).toFixed(1)))
    if (slide.type !== 'info') {
      const ratio = remainingSeconds.value / Math.max(1, slide.timeLimitSeconds)
      livePoints.value = Math.max(500, Math.round(500 + 500 * ratio))
    }
    if (remainingSeconds.value <= 0) {
      if (slide.type === 'info') {
        advanceFromFeedback()
      } else {
        evaluateSubmission(true)
      }
    }
  }, 200)
}

function selectButtonAnswer(choice: string) {
  if (phase.value !== 'question') return
  selectedButton.value = choice
  evaluateSubmission(false)
}

function toggleCheckbox(id: string) {
  if (phase.value !== 'question') return
  if (selectedCheckboxIds.value.includes(id)) {
    selectedCheckboxIds.value = selectedCheckboxIds.value.filter((x) => x !== id)
  } else {
    selectedCheckboxIds.value = [...selectedCheckboxIds.value, id]
  }
}

function moveOrderItem(index: number, delta: number) {
  if (phase.value !== 'question') return
  const nextIndex = index + delta
  if (nextIndex < 0 || nextIndex >= orderedItems.value.length) return
  const arr = [...orderedItems.value]
  const current = arr[index]!
  arr[index] = arr[nextIndex]!
  arr[nextIndex] = current
  orderedItems.value = arr
}

function onReorderPointerDown(itemId: string, event: PointerEvent) {
  if (phase.value !== 'question' || event.button !== 0) return
  event.preventDefault()
  draggingReorderId.value = itemId
  dragStartY.value = event.clientY
  dragOffsetY.value = 0
  window.addEventListener('pointermove', onReorderPointerMove)
  window.addEventListener('pointerup', onReorderPointerUp)
  window.addEventListener('pointercancel', onReorderPointerUp)
}

function onReorderPointerMove(event: PointerEvent) {
  const dragId = draggingReorderId.value
  const listEl = reorderListRef.value
  if (!dragId || !listEl) return

  dragOffsetY.value = event.clientY - dragStartY.value

  const fromIdx = orderedItems.value.findIndex((item) => item.id === dragId)
  if (fromIdx === -1) return

  const cardEls = Array.from(listEl.querySelectorAll<HTMLElement>('[data-reorder-id]'))
  const draggedEl = cardEls[fromIdx]
  if (!draggedEl) return

  const style = window.getComputedStyle(listEl)
  const gap = Number.parseFloat(style.rowGap || style.gap) || 12
  const dragVisualCenter = draggedEl.offsetTop + draggedEl.offsetHeight / 2 + dragOffsetY.value

  if (fromIdx > 0) {
    const prevEl = cardEls[fromIdx - 1]
    const prevItem = orderedItems.value[fromIdx - 1]
    if (prevEl && prevItem) {
      const prevCenter = prevEl.offsetTop + prevEl.offsetHeight / 2
      if (dragVisualCenter < prevCenter) {
        const oldPrevTop = prevEl.offsetTop
        const shift = draggedEl.offsetTop - prevEl.offsetTop
        const arr = [...orderedItems.value]
        arr[fromIdx] = prevItem
        arr[fromIdx - 1] = orderedItems.value[fromIdx]!
        orderedItems.value = arr
        dragStartY.value -= shift
        dragOffsetY.value = event.clientY - dragStartY.value

        void nextTick(() => {
          const movedEl = listEl.querySelector<HTMLElement>(`[data-reorder-id="${prevItem.id}"]`)
          if (movedEl && typeof movedEl.animate === 'function') {
            const deltaY = oldPrevTop - movedEl.offsetTop
            movedEl.animate(
              [{ transform: `translateY(${deltaY}px)` }, { transform: 'translateY(0)' }],
              { duration: 170, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' },
            )
          }
        })
        return
      }
    }
  }

  if (fromIdx < orderedItems.value.length - 1) {
    const nextEl = cardEls[fromIdx + 1]
    const nextItem = orderedItems.value[fromIdx + 1]
    if (nextEl && nextItem) {
      const nextCenter = nextEl.offsetTop + nextEl.offsetHeight / 2
      if (dragVisualCenter > nextCenter) {
        const oldNextTop = nextEl.offsetTop
        const shift = nextEl.offsetHeight + gap
        const arr = [...orderedItems.value]
        arr[fromIdx] = nextItem
        arr[fromIdx + 1] = orderedItems.value[fromIdx]!
        orderedItems.value = arr
        dragStartY.value += shift
        dragOffsetY.value = event.clientY - dragStartY.value

        void nextTick(() => {
          const movedEl = listEl.querySelector<HTMLElement>(`[data-reorder-id="${nextItem.id}"]`)
          if (movedEl && typeof movedEl.animate === 'function') {
            const deltaY = oldNextTop - movedEl.offsetTop
            movedEl.animate(
              [{ transform: `translateY(${deltaY}px)` }, { transform: 'translateY(0)' }],
              { duration: 170, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' },
            )
          }
        })
      }
    }
  }
}

function onReorderPointerUp() {
  cleanupReorderDrag()
}

function isReorderSlotCorrect(idx: number): boolean {
  const slide = currentSlide.value
  if (!slide || slide.type !== 'reorder') return false
  const expected = slide.reorderItems.filter((x) => x.trim().length > 0)
  return orderedItems.value[idx]?.text === expected[idx]
}

function dropStudentPin(event: MouseEvent) {
  if (phase.value !== 'question') return
  const el = event.currentTarget as HTMLElement
  const rect = el.getBoundingClientRect()
  const x = Math.round(((event.clientX - rect.left) / rect.width) * 100)
  const y = Math.round(((event.clientY - rect.top) / rect.height) * 100)
  pinGuess.value = { x: Math.max(4, Math.min(96, x)), y: Math.max(4, Math.min(96, y)) }
}

function evaluateSubmission(timedOut: boolean) {
  const slide = currentSlide.value
  if (!slide || phase.value !== 'question') return
  stopTimer()
  cleanupReorderDrag()

  const elapsed = Number(Math.max(0.5, slide.timeLimitSeconds - remainingSeconds.value).toFixed(1))
  let isCorrect = false
  let earned = 0
  let submittedSummary = timedOut ? 'Hết giờ' : ''
  let correctSummary = ''

  if (slide.type === 'buttons') {
    correctSummary = slide.correctAnswer
    submittedSummary = selectedButton.value ?? 'Chưa chọn'
    isCorrect = !timedOut && selectedButton.value === slide.correctAnswer
    earned = isCorrect ? livePoints.value : 0
  } else if (slide.type === 'checkboxes') {
    const correctIds = slide.checkboxOptions
      .filter((opt) => opt.text.trim() && opt.isCorrect)
      .map((opt) => opt.id)
      .sort()
    const pickedSorted = [...selectedCheckboxIds.value].sort()
    correctSummary = slide.checkboxOptions
      .filter((o) => o.isCorrect && o.text.trim())
      .map((o) => o.text)
      .join(', ')
    submittedSummary =
      slide.checkboxOptions
        .filter((o) => selectedCheckboxIds.value.includes(o.id))
        .map((o) => o.text)
        .join(', ') || 'Chưa chọn'
    isCorrect =
      !timedOut &&
      correctIds.length === pickedSorted.length &&
      correctIds.every((id, i) => id === pickedSorted[i])
    earned = isCorrect ? livePoints.value : 0
  } else if (slide.type === 'reorder') {
    const expected = slide.reorderItems.filter((x) => x.trim().length > 0)
    const submittedTexts = orderedItems.value.map((item) => item.text)
    correctSummary = expected.join(' → ')
    submittedSummary = submittedTexts.join(' → ')
    isCorrect =
      !timedOut &&
      expected.length === submittedTexts.length &&
      expected.every((val, idx) => val === submittedTexts[idx])
    earned = isCorrect ? livePoints.value : 0
  } else if (slide.type === 'range') {
    const target = slide.rangeCorrectValue ?? slide.rangeMin
    const span = Math.max(1, slide.rangeMax - slide.rangeMin)
    const diff = Math.abs(rangeGuess.value - target)
    correctSummary = `${target} ${slide.rangeUnit}`.trim()
    submittedSummary = timedOut ? 'Hết giờ' : `${rangeGuess.value} ${slide.rangeUnit}`.trim()
    if (!timedOut) {
      if (slide.rangeRequireExact) {
        isCorrect = diff === 0
        earned = isCorrect ? livePoints.value : 0
      } else {
        const proximity = Math.max(0, 1 - diff / (span * 0.25))
        isCorrect = proximity >= 0.4
        earned = isCorrect ? Math.round(livePoints.value * Math.max(0.5, proximity)) : 0
      }
    }
  } else if (slide.type === 'pinpoint' || slide.type === 'location') {
    const target = slide.type === 'pinpoint' ? slide.pinpointTarget : slide.locationTarget
    correctSummary =
      slide.type === 'location'
        ? slide.locationTarget?.label ?? 'Tọa độ chuẩn'
        : `(${target?.x ?? 50}%, ${target?.y ?? 50}%)`
    if (!timedOut && pinGuess.value && target) {
      const dist = Math.hypot(pinGuess.value.x - target.x, pinGuess.value.y - target.y)
      submittedSummary = `(${pinGuess.value.x}%, ${pinGuess.value.y}%)`
      isCorrect = dist <= 16
      earned = isCorrect ? Math.round(livePoints.value * Math.max(0.55, 1 - dist / 28)) : 0
    } else {
      submittedSummary = 'Chưa ghim vị trí'
    }
  } else if (slide.type === 'type-answer') {
    const normalized = typedAnswer.value.trim().toLowerCase()
    const accepted = slide.acceptedAnswers.map((a) => a.trim().toLowerCase()).filter(Boolean)
    correctSummary = slide.acceptedAnswers.filter((a) => a.trim()).join(' / ')
    submittedSummary = typedAnswer.value.trim() || 'Chưa nhập'
    isCorrect = !timedOut && normalized.length > 0 && accepted.includes(normalized)
    earned = isCorrect ? livePoints.value : 0
  } else if (slide.type === 'info') {
    isCorrect = true
    earned = 0
    correctSummary = 'Slide thông tin'
    submittedSummary = 'Đã xem'
  }

  lastWasCorrect.value = isCorrect
  lastEarnedPoints.value = earned
  totalScore.value += earned

  answerRecords.value.push({
    slideId: slide.id,
    slideIndex: currentIndex.value + 1,
    question: slide.question,
    slideType: slide.type,
    isCorrect,
    pointsEarned: earned,
    responseTimeSeconds: elapsed,
    submittedSummary,
    correctSummary,
  })

  // Update scoreboard (player + simulated bots) while preserving previous score/rank for animation
  const previousOrder = [...scoreboardPlayers.value].sort(
    (a, b) => b.score - a.score || a.previousRank - b.previousRank,
  )
  const prevRankMap = new Map(previousOrder.map((p, idx) => [p.id, idx]))

  const updatedEntries: ScoreboardEntry[] = scoreboardPlayers.value.map((player) => {
    const prevScore = player.score
    const prevRank = prevRankMap.get(player.id) ?? player.previousRank
    let delta = 0
    if (player.isCurrentUser) {
      delta = earned
    } else if (slide.type !== 'info') {
      const botGotIt = Math.random() > 0.35
      delta = botGotIt ? Math.round(520 + Math.random() * 440) : 0
    }
    const nextScore = prevScore + delta
    return {
      ...player,
      previousScore: prevScore,
      displayScore: prevScore,
      score: nextScore,
      lastDelta: delta,
      previousRank: prevRank,
      rankDelta: 0,
    }
  })

  const nextOrder = [...updatedEntries].sort(
    (a, b) => b.score - a.score || a.previousRank - b.previousRank,
  )
  const nextRankMap = new Map(nextOrder.map((p, idx) => [p.id, idx]))

  scoreboardPlayers.value = updatedEntries.map((player) => {
    const nextRank = nextRankMap.get(player.id) ?? player.previousRank
    return {
      ...player,
      rankDelta: player.previousRank - nextRank,
    }
  })

  phase.value = 'feedback'
}

function advanceFromFeedback() {
  if (!quiz.value) return
  const isLast = currentIndex.value >= quiz.value.slides.length - 1
  if (isLast) {
    phase.value = 'podium'
    return
  }
  if (quiz.value.settings.showLeaderboard && currentSlide.value?.type !== 'info') {
    phase.value = 'scoreboard'
    startScoreboardAnimation()
    return
  }
  setupSlide(currentIndex.value + 1)
}

function nextSlideFromScoreboard() {
  stopScoreboardAnimation()
  setupSlide(currentIndex.value + 1)
}

function skipCurrentStep() {
  if (phase.value === 'question') {
    if (currentSlide.value?.type === 'info') {
      advanceFromFeedback()
    } else {
      evaluateSubmission(true)
    }
  } else if (phase.value === 'feedback') {
    advanceFromFeedback()
  } else if (phase.value === 'scoreboard') {
    nextSlideFromScoreboard()
  }
}

function downloadCsvReport() {
  if (!quiz.value) return
  const headers = ['STT', 'Câu hỏi', 'Kết quả', 'Điểm', 'Thời gian (s)', 'Bạn chọn', 'Đáp án đúng']
  const rows = answerRecords.value.map((r) => [
    String(r.slideIndex),
    `"${r.question.replace(/"/g, '""')}"`,
    r.isCorrect ? 'Đúng' : 'Sai',
    String(r.pointsEarned),
    String(r.responseTimeSeconds),
    `"${r.submittedSummary.replace(/"/g, '""')}"`,
    `"${r.correctSummary.replace(/"/g, '""')}"`,
  ])
  const csv = [headers.join(','), ...rows.map((row) => row.join(','))].join('\n')
  const blob = new Blob([`\uFEFF${csv}`], { type: 'text/csv;charset=utf-8;' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = `bao-cao-quiz-${quiz.value.id}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

function exitPlay() {
  if (isPreviewMode.value && quiz.value) {
    void router.push({ name: 'quiz-editor', params: { quizId: quiz.value.id } })
    return
  }
  if (quiz.value) {
    void router.push({ name: 'quiz-detail', params: { quizId: quiz.value.id } })
    return
  }
  void router.push({ name: 'quiz-hub' })
}

watch(
  () => route.params.quizId,
  () => {
    initSession()
  },
)

onMounted(() => {
  initSession()
})

onUnmounted(() => {
  stopTimer()
  stopScoreboardAnimation()
  cleanupReorderDrag()
})
</script>

<template>
  <div
    class="quiz-app play-shell q-pattern-bg"
    :style="{ backgroundColor: currentThemeBg }"
  >
    <!-- Top Control Bar matching quiz.com -->
    <header class="play-topbar">
      <div class="play-top-left">
        <button type="button" class="play-ctrl-pill" @click="exitPlay">
          <ArrowLeft :size="15" />
          <span>{{ isPreviewMode ? 'Quay lại Trình soạn' : 'Thoát' }}</span>
        </button>
        <span v-if="quiz" class="play-pin-tag">PIN {{ quiz.pin }}</span>
        <span v-if="quiz" class="play-quiz-name">{{ quiz.settings.title }}</span>
      </div>

      <div v-if="quiz" class="play-top-right">
        <span class="slide-counter">
          Slide {{ Math.min(currentIndex + 1, quiz.slides.length) }}/{{ quiz.slides.length }}
        </span>
        <button
          v-if="phase === 'question'"
          type="button"
          class="play-icon-btn"
          :title="paused ? 'Tiếp tục' : 'Tạm dừng'"
          @click="paused = !paused"
        >
          <Play v-if="paused" :size="16" />
          <Pause v-else :size="16" />
        </button>
        <button
          v-if="phase !== 'podium' && phase !== 'report'"
          type="button"
          class="play-icon-btn"
          title="Bỏ qua / Tiếp theo"
          @click="skipCurrentStep"
        >
          <FastForward :size="16" />
        </button>
      </div>
    </header>

    <!-- QUESTION & FEEDBACK STAGE (Split 2-column layout matching quiz.com) -->
    <main v-if="quiz && currentSlide && (phase === 'question' || phase === 'feedback')" class="play-stage">
      <div class="play-left-col">
        <span v-if="isPreviewMode" class="preview-ribbon">CHẾ ĐỘ XEM TRƯỚC</span>

        <h1 class="q-play-stroke play-question-heading">
          {{ currentSlide.question || 'Câu hỏi chưa có nội dung' }}
        </h1>

        <div class="play-answer-block">
          <!-- 1. BUTTONS -->
          <div v-if="currentSlide.type === 'buttons'" class="answer-stack buttons-stack">
          <button
            v-for="(choice, idx) in buttonOptions"
            :key="`${currentSlide.id}-${idx}`"
            type="button"
            class="q-answer-pill"
            :class="[
              `color-${idx % 4}`,
              {
                selected: selectedButton === choice,
                'correct-reveal': phase === 'feedback' && choice === currentSlide.correctAnswer,
                dimmed:
                  phase === 'feedback' &&
                  choice !== currentSlide.correctAnswer &&
                  selectedButton !== choice,
              },
            ]"
            :disabled="phase !== 'question'"
            @click="selectButtonAnswer(choice)"
          >
            <span>{{ choice }}</span>
            <span
              v-if="phase === 'feedback' && choice === currentSlide.correctAnswer"
              class="pill-mark ok"
            >
              <Check :size="16" :stroke-width="3.2" />
            </span>
            <span
              v-else-if="phase === 'feedback' && selectedButton === choice && choice !== currentSlide.correctAnswer"
              class="pill-mark bad"
            >
              <X :size="16" :stroke-width="3.2" />
            </span>
          </button>
        </div>

        <!-- 2. CHECKBOXES -->
        <div v-else-if="currentSlide.type === 'checkboxes'" class="answer-stack">
          <button
            v-for="(opt, idx) in currentSlide.checkboxOptions.filter((o) => o.text.trim())"
            :key="opt.id"
            type="button"
            class="q-answer-pill"
            :class="[
              `color-${idx % 4}`,
              {
                selected: selectedCheckboxIds.includes(opt.id),
                'correct-reveal': phase === 'feedback' && opt.isCorrect,
                dimmed:
                  phase === 'feedback' &&
                  !opt.isCorrect &&
                  !selectedCheckboxIds.includes(opt.id),
              },
            ]"
            :disabled="phase !== 'question'"
            @click="toggleCheckbox(opt.id)"
          >
            <span>{{ opt.text }}</span>
            <span class="cb-indicator">
              <Check
                v-if="
                  (phase === 'question' && selectedCheckboxIds.includes(opt.id)) ||
                  (phase === 'feedback' && opt.isCorrect)
                "
                :size="16"
                :stroke-width="3.2"
              />
            </span>
          </button>

          <button
            v-if="phase === 'question'"
            type="button"
            class="q-btn-3d q-btn-emerald mt-2"
            :disabled="selectedCheckboxIds.length === 0"
            @click="evaluateSubmission(false)"
          >
            Gửi đáp án ({{ selectedCheckboxIds.length }} lựa chọn)
          </button>
        </div>

        <!-- 3. REORDER (Drag & Drop matching quiz.com) -->
        <div v-else-if="currentSlide.type === 'reorder'" class="answer-stack">
          <p v-if="phase === 'question'" class="reorder-drag-hint">
            Kéo thả các thẻ để sắp xếp đúng thứ tự từ trên xuống dưới
          </p>

          <div ref="reorderListRef" class="reorder-drag-list" role="list">
            <div
              v-for="(item, idx) in orderedItems"
              :key="item.id"
              :data-reorder-id="item.id"
              class="reorder-drag-card"
              :class="[
                `color-${item.colorIdx}`,
                {
                  'is-dragging': draggingReorderId === item.id,
                  'is-locked': phase !== 'question',
                  'slot-correct': phase === 'feedback' && isReorderSlotCorrect(idx),
                  'slot-wrong': phase === 'feedback' && !isReorderSlotCorrect(idx),
                },
              ]"
              :style="
                draggingReorderId === item.id
                  ? { transform: `translateY(${dragOffsetY}px) scale(1.035)` }
                  : undefined
              "
              :tabindex="phase === 'question' ? 0 : -1"
              role="listitem"
              :aria-label="`Vị trí ${idx + 1}: ${item.text}. Nhấn giữ để kéo thả hoặc dùng phím mũi tên lên xuống.`"
              @pointerdown="onReorderPointerDown(item.id, $event)"
              @keydown.up.prevent="moveOrderItem(idx, -1)"
              @keydown.down.prevent="moveOrderItem(idx, 1)"
            >
              <span class="reorder-card-label">{{ item.text }}</span>

              <span v-if="phase === 'question'" class="reorder-handle" aria-hidden="true">
                <Equal :size="20" :stroke-width="2.4" />
              </span>
              <span
                v-else-if="isReorderSlotCorrect(idx)"
                class="pill-mark ok"
                aria-label="Đúng vị trí"
              >
                <Check :size="16" :stroke-width="3.2" />
              </span>
              <span v-else class="pill-mark bad" aria-label="Sai vị trí">
                <X :size="16" :stroke-width="3.2" />
              </span>
            </div>
          </div>

          <p v-if="phase === 'feedback' && !lastWasCorrect" class="reorder-correct-reveal">
            Thứ tự đúng:
            <strong>
              {{ currentSlide.reorderItems.filter((x) => x.trim().length > 0).join(' → ') }}
            </strong>
          </p>

          <button
            v-if="phase === 'question'"
            type="button"
            class="q-btn-3d q-btn-emerald mt-2"
            @click="evaluateSubmission(false)"
          >
            Xác nhận thứ tự
          </button>
        </div>

        <!-- 4. RANGE -->
        <div v-else-if="currentSlide.type === 'range'" class="range-play-card">
          <div class="range-guess-value">
            {{ rangeGuess }} <span>{{ currentSlide.rangeUnit }}</span>
          </div>
          <input
            v-model.number="rangeGuess"
            type="range"
            :min="currentSlide.rangeMin"
            :max="currentSlide.rangeMax"
            :disabled="phase !== 'question'"
            class="range-play-slider"
          />
          <div class="range-play-bounds">
            <span>{{ currentSlide.rangeMin }} {{ currentSlide.rangeUnit }}</span>
            <span v-if="phase === 'feedback'" class="range-answer-badge">
              Đáp án đúng: {{ currentSlide.rangeCorrectValue }} {{ currentSlide.rangeUnit }}
            </span>
            <span>{{ currentSlide.rangeMax }} {{ currentSlide.rangeUnit }}</span>
          </div>

          <button
            v-if="phase === 'question'"
            type="button"
            class="q-btn-3d q-btn-emerald mt-2"
            @click="evaluateSubmission(false)"
          >
            Chốt giá trị ước lượng
          </button>
        </div>

        <!-- 5. TYPE ANSWER -->
        <form
          v-else-if="currentSlide.type === 'type-answer'"
          class="type-answer-form"
          @submit.prevent="evaluateSubmission(false)"
        >
          <input
            v-model="typedAnswer"
            type="text"
            :disabled="phase !== 'question'"
            placeholder="Gõ đáp án của bạn..."
            class="type-answer-input"
          />
          <p v-if="phase === 'feedback'" class="type-answer-reveal">
            Đáp án đúng: <strong>{{ currentSlide.acceptedAnswers.filter((a) => a.trim()).join(' / ') }}</strong>
          </p>
          <button
            v-if="phase === 'question'"
            type="submit"
            class="q-btn-3d q-btn-emerald"
            :disabled="!typedAnswer.trim()"
          >
            Gửi đáp án
          </button>
        </form>

        <!-- 6. PINPOINT / LOCATION -->
        <div v-else-if="currentSlide.type === 'pinpoint' || currentSlide.type === 'location'" class="pin-play-card">
          <p class="pin-instruction">
            {{
              pinGuess
                ? `Bạn đã ghim tại tọa độ (${pinGuess.x}%, ${pinGuess.y}%).`
                : 'Nhấn trực tiếp lên khung hình minh họa để ghim câu trả lời của bạn!'
            }}
          </p>
          <button
            v-if="phase === 'question'"
            type="button"
            class="q-btn-3d q-btn-emerald"
            :disabled="!pinGuess"
            @click="evaluateSubmission(false)"
          >
            Xác nhận vị trí ghim
          </button>
        </div>

        <!-- 7. INFO SLIDE -->
        <div v-else-if="currentSlide.type === 'info'" class="info-play-card">
          <p>Slide thông tin · Không tính điểm</p>
          <button type="button" class="q-btn-3d q-btn-cyan" @click="advanceFromFeedback">
            Tiếp tục →
          </button>
        </div>
        </div>

        <!-- Timer & Live Points Bar -->
        <div v-if="currentSlide.type !== 'info'" class="timer-panel">
          <div class="q-timer-track">
            <div
              class="q-timer-fill"
              :class="{ warning: remainingSeconds <= 5 }"
              :style="{ width: `${timerPercent}%` }"
            />
          </div>
          <div class="timer-stats">
            <span>{{ Math.ceil(remainingSeconds) }}s</span>
            <strong class="points-ticker">
              {{ phase === 'feedback' ? `+${lastEarnedPoints} điểm` : `${livePoints} điểm` }}
            </strong>
          </div>
        </div>

        <!-- Feedback Banner & Next CTA -->
        <div v-if="phase === 'feedback'" class="feedback-banner" :class="lastWasCorrect ? 'ok' : 'wrong'">
          <div>
            <strong>{{ lastWasCorrect ? 'Chính xác! Tuyệt vời!' : 'Chưa chính xác rồi!' }}</strong>
            <span>Bạn nhận được +{{ lastEarnedPoints }} điểm · Tổng: {{ totalScore }} điểm</span>
          </div>
          <button type="button" class="q-btn-3d q-btn-cream" @click="advanceFromFeedback">
            Tiếp tục →
          </button>
        </div>
      </div>

      <!-- Right Media + Fun Fact Column -->
      <div class="play-right-col">
        <div
          class="play-media-frame"
          :class="{
            clickable:
              phase === 'question' &&
              (currentSlide.type === 'pinpoint' || currentSlide.type === 'location'),
          }"
          @click="
            (currentSlide.type === 'pinpoint' || currentSlide.type === 'location') &&
              dropStudentPin($event)
          "
        >
          <svg
            v-if="currentSlide.type === 'location'"
            viewBox="0 0 800 460"
            class="play-media-img"
            aria-label="Bản đồ thế giới"
          >
            <rect width="800" height="460" fill="#174a5b" />
            <path d="M60 110 L210 90 L255 155 L215 215 L155 210 L110 175 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
            <path d="M210 235 L285 250 L295 360 L240 420 L210 340 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
            <path d="M355 95 L465 90 L480 165 L390 170 L350 140 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
            <path d="M375 180 L485 185 L505 320 L440 375 L390 300 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
            <path d="M475 95 L695 100 L725 225 L625 265 L545 235 L495 170 Z" fill="#4aa48f" stroke="#0d2f3a" stroke-width="3" />
            <path d="M640 300 L745 310 L735 390 L655 380 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          </svg>

          <img
            v-else-if="currentSlide.mediaUrl"
            :src="currentSlide.mediaUrl"
            :alt="currentSlide.mediaAlt || currentSlide.question"
            class="play-media-img"
          />

          <div v-else class="play-media-fallback">
            <span>{{ quiz.settings.title }}</span>
          </div>

          <!-- Student Pin -->
          <div
            v-if="pinGuess && (currentSlide.type === 'pinpoint' || currentSlide.type === 'location')"
            class="stage-pin student"
            :style="{ left: `${pinGuess.x}%`, top: `${pinGuess.y}%` }"
          >
            <MapPin :size="28" fill="#6FEEFF" color="#0B1618" />
            <span>Bạn</span>
          </div>

          <!-- Correct Target Pin on Reveal -->
          <div
            v-if="
              phase === 'feedback' &&
              ((currentSlide.type === 'pinpoint' && currentSlide.pinpointTarget) ||
                (currentSlide.type === 'location' && currentSlide.locationTarget))
            "
            class="stage-pin target"
            :style="{
              left: `${(currentSlide.type === 'pinpoint' ? currentSlide.pinpointTarget?.x : currentSlide.locationTarget?.x) ?? 50}%`,
              top: `${(currentSlide.type === 'pinpoint' ? currentSlide.pinpointTarget?.y : currentSlide.locationTarget?.y) ?? 50}%`,
            }"
          >
            <MapPin :size="30" fill="#C6EA84" color="#0B1618" />
            <span>Đáp án đúng</span>
          </div>

          <!-- Fun Fact Overlay on Feedback matching quiz.com -->
          <div v-if="phase === 'feedback' && currentSlide.funFact" class="funfact-overlay">
            <span class="funfact-kicker">SỰ THẬT THÚ VỊ</span>
            <p class="q-play-stroke funfact-text">{{ currentSlide.funFact }}</p>
          </div>
        </div>

        <div class="player-footer-badge">
          <span class="mini-av" :style="{ backgroundColor: quizStore.currentPlayerBg }">
            {{ quizStore.currentPlayerEmoji }}
          </span>
          <strong>{{ quizStore.currentPlayerName }}</strong>
          <span class="score-chip">{{ totalScore }} điểm</span>
        </div>
      </div>
    </main>

    <!-- BETWEEN-QUESTION SCOREBOARD matching quiz.com -->
    <main v-else-if="quiz && phase === 'scoreboard'" class="scoreboard-stage">
      <h2 class="q-play-stroke stage-title">Bảng xếp hạng tạm thời</h2>

      <TransitionGroup name="rank-swap" tag="div" class="rank-list">
        <div
          v-for="(player, idx) in displayRankedPlayers"
          :key="player.id"
          class="rank-pill"
          :class="{
            me: player.isCurrentUser,
            climbed: scoreboardRevealed && player.rankDelta > 0,
            counting: scoreboardAnimating && player.lastDelta > 0,
          }"
        >
          <span class="rank-num">#{{ idx + 1 }}</span>
          <span class="mini-av" :style="{ backgroundColor: player.avatarBg }">
            {{ player.avatarEmoji }}
          </span>
          <span class="rank-name">
            <span>{{ player.name }}</span>
            <em v-if="player.isCurrentUser" class="rank-me-tag">BẠN</em>
            <span
              v-if="scoreboardRevealed && player.rankDelta > 0"
              class="rank-move-badge up"
            >
              ↑{{ player.rankDelta }}
            </span>
            <span
              v-else-if="scoreboardRevealed && player.rankDelta < 0"
              class="rank-move-badge down"
            >
              ↓{{ Math.abs(player.rankDelta) }}
            </span>
          </span>

          <div class="rank-score-wrap">
            <span
              v-if="player.lastDelta > 0"
              class="rank-delta-pill"
              :class="{ active: scoreboardRevealed }"
            >
              +{{ player.lastDelta.toLocaleString('vi-VN') }}
            </span>
            <strong class="rank-score">
              {{ player.displayScore.toLocaleString('vi-VN') }}
            </strong>
          </div>
        </div>
      </TransitionGroup>

      <button type="button" class="q-btn-3d q-btn-cyan mt-4" @click="nextSlideFromScoreboard">
        Câu hỏi tiếp theo →
      </button>
    </main>

    <!-- FINAL PODIUM matching quiz.com -->
    <main v-else-if="quiz && phase === 'podium'" class="podium-stage">
      <Trophy :size="48" class="trophy-icon" />
      <h1 class="q-play-stroke stage-title">Kết quả chung cuộc</h1>
      <p class="podium-sub">
        Độ chính xác của bạn: <strong>{{ accuracyPercent }}%</strong> · Tổng điểm:
        <strong>{{ totalScore.toLocaleString('vi-VN') }}</strong>
      </p>

      <div class="podium-grid">
        <div
          v-for="(player, idx) in rankedPlayers.slice(0, 3)"
          :key="player.id"
          class="podium-col"
          :class="`place-${idx + 1}`"
        >
          <div class="podium-avatar" :style="{ backgroundColor: player.avatarBg }">
            {{ player.avatarEmoji }}
          </div>
          <strong class="podium-name">{{ player.name }}</strong>
          <div class="podium-block">
            <span class="podium-rank">{{ idx + 1 }}</span>
            <span class="podium-pts">{{ player.score.toLocaleString('vi-VN') }} đ</span>
          </div>
        </div>
      </div>

      <!-- 5-star rating bar matching quiz.com -->
      <div class="rating-box">
        <span>{{ ratingSubmitted ? 'Cảm ơn bạn đã đánh giá bài quiz này!' : 'Bạn chấm bài quiz này mấy sao?' }}</span>
        <div class="star-row">
          <button
            v-for="s in 5"
            :key="s"
            type="button"
            class="star-btn"
            @click="
              () => {
                userRating = s
                ratingSubmitted = true
              }
            "
          >
            <Star
              :size="26"
              :fill="s <= userRating ? '#FFC679' : 'none'"
              :color="s <= userRating ? '#FFC679' : '#8fb7bd'"
            />
          </button>
        </div>
      </div>

      <div class="podium-actions">
        <button type="button" class="q-btn-3d q-btn-cream" @click="phase = 'report'">
          <FileBarChart2 :size="17" />
          <span>Xem báo cáo chi tiết</span>
        </button>
        <button type="button" class="q-btn-3d q-btn-cyan" @click="initSession">
          <RotateCcw :size="17" />
          <span>Chơi lại</span>
        </button>
        <button type="button" class="q-btn-3d q-btn-emerald" @click="exitPlay">
          Hoàn tất
        </button>
      </div>
    </main>

    <!-- REPORT TABLE matching quiz.com View Report -->
    <main v-else-if="quiz && phase === 'report'" class="report-stage">
      <div class="report-head">
        <div>
          <h2>Báo cáo chi tiết từng câu hỏi</h2>
          <p>{{ quiz.settings.title }} · {{ quizStore.currentPlayerName }} · {{ totalScore }} điểm ({{ accuracyPercent }}%)</p>
        </div>
        <div class="report-head-actions">
          <button type="button" class="q-btn-3d q-btn-cream" @click="downloadCsvReport">
            <Download :size="16" />
            <span>Tải CSV</span>
          </button>
          <button type="button" class="q-btn-3d q-btn-emerald" @click="phase = 'podium'">
            Quay lại Bục vinh quang
          </button>
        </div>
      </div>

      <div class="report-table-wrap">
        <table class="report-table">
          <thead>
            <tr>
              <th>#</th>
              <th>Câu hỏi</th>
              <th>Trạng thái</th>
              <th>Bạn trả lời</th>
              <th>Đáp án đúng</th>
              <th>Thời gian</th>
              <th>Điểm</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="rec in answerRecords" :key="`${rec.slideId}-${rec.slideIndex}`">
              <td>{{ rec.slideIndex }}</td>
              <td class="q-cell">{{ rec.question }}</td>
              <td>
                <span class="status-pill" :class="rec.isCorrect ? 'ok' : 'bad'">
                  {{ rec.isCorrect ? 'Đúng' : 'Sai' }}
                </span>
              </td>
              <td>{{ rec.submittedSummary }}</td>
              <td>{{ rec.correctSummary }}</td>
              <td>{{ rec.responseTimeSeconds }}s</td>
              <td><strong>+{{ rec.pointsEarned }}</strong></td>
            </tr>
          </tbody>
        </table>
      </div>
    </main>
  </div>
</template>

<style scoped>
.play-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
  color: #fffae6;
  transition: background-color 0.35s ease;
}

.play-topbar {
  height: 58px;
  padding: 0 18px;
  background: rgba(19, 51, 56, 0.92);
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.play-top-left,
.play-top-right {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.play-ctrl-pill {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border: 0;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
}

.play-pin-tag {
  padding: 4px 10px;
  border-radius: 999px;
  background: #c6ea84;
  color: #0b1618;
  font-size: 12px;
  font-weight: 900;
}

.play-quiz-name {
  font-size: 14px;
  font-weight: 800;
  color: #d7ecee;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.slide-counter {
  font-size: 13px;
  font-weight: 900;
  color: #fffae6;
}

.play-icon-btn {
  width: 34px;
  height: 34px;
  border: 0;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.12);
  color: #ffffff;
  display: grid;
  place-items: center;
  cursor: pointer;
}

/* Main Split Stage */
.play-stage {
  flex: 1;
  width: min(100%, 1260px);
  margin: 0 auto;
  padding: 26px 22px 42px;
  display: grid;
  grid-template-columns: minmax(320px, 44%) minmax(340px, 56%);
  gap: 28px;
  align-items: center;
}

.play-left-col {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.preview-ribbon {
  align-self: flex-start;
  padding: 4px 10px;
  border-radius: 999px;
  background: #ffc679;
  color: #0b1618;
  font-size: 11px;
  font-weight: 900;
}

.play-question-heading {
  margin: 0;
  font-size: clamp(22px, 2.7vw, 31px);
  font-weight: 900;
  line-height: 1.25;
}

.answer-stack {
  display: flex;
  flex-direction: column;
  gap: 11px;
}

.pill-mark {
  width: 28px;
  height: 28px;
  border-radius: 999px;
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.pill-mark.ok {
  background: #ffffff;
  color: #008657;
}

.pill-mark.bad {
  background: #0b1618;
  color: #ff94ab;
}

.cb-indicator {
  width: 26px;
  height: 26px;
  border-radius: 7px;
  border: 2.5px solid #0b1618;
  background: rgba(255, 255, 255, 0.65);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.reorder-drag-hint {
  margin: -4px 0 2px;
  font-size: 13px;
  font-weight: 800;
  color: rgba(255, 250, 230, 0.85);
}

.reorder-drag-list {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.reorder-drag-card {
  position: relative;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  min-height: 60px;
  padding: 14px 18px;
  border-radius: 12px;
  border: 3px solid #0b1618;
  box-shadow: 0 3px 0 #0b1618;
  color: #0b1618;
  font-size: 15px;
  font-weight: 900;
  line-height: 1.35;
  cursor: grab;
  user-select: none;
  touch-action: none;
  transition: box-shadow 0.16s ease, filter 0.14s ease, opacity 0.2s ease;
}

.reorder-drag-card.color-0 { background: var(--q-mint); }
.reorder-drag-card.color-1 { background: var(--q-lime); }
.reorder-drag-card.color-2 { background: var(--q-amber); }
.reorder-drag-card.color-3 { background: var(--q-coral); }

.reorder-drag-card:hover:not(.is-locked):not(.is-dragging) {
  filter: brightness(1.03);
}

.reorder-drag-card.is-dragging {
  z-index: 25;
  cursor: grabbing;
  box-shadow: 0 16px 32px rgba(0, 0, 0, 0.45), 0 4px 0 #0b1618;
  transition: none;
}

.reorder-drag-card.is-locked {
  cursor: default;
}

.reorder-drag-card.slot-correct {
  box-shadow: 0 0 0 3px #c6ea84, 0 3px 0 #0b1618;
}

.reorder-drag-card.slot-wrong {
  opacity: 0.72;
}

.reorder-card-label {
  flex: 1;
  text-align: left;
}

.reorder-handle {
  display: grid;
  place-items: center;
  color: rgba(11, 22, 24, 0.65);
  flex-shrink: 0;
}

.reorder-correct-reveal {
  margin: 2px 0 0;
  padding: 10px 14px;
  border-radius: 10px;
  background: rgba(3, 29, 33, 0.52);
  font-size: 13px;
  font-weight: 700;
  color: #d6f5c9;
}

.range-play-card,
.type-answer-form,
.pin-play-card,
.info-play-card {
  padding: 18px;
  border-radius: 18px;
  background: rgba(3, 29, 33, 0.42);
  border: 2px solid rgba(255, 255, 255, 0.14);
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.range-guess-value {
  text-align: center;
  font-size: 38px;
  font-weight: 900;
  color: #c6ea84;
}

.range-guess-value span {
  font-size: 20px;
}

.range-play-slider {
  width: 100%;
  accent-color: #c6ea84;
}

.range-play-bounds {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  font-weight: 800;
}

.range-answer-badge {
  color: #c6ea84;
}

.type-answer-input {
  width: 100%;
  padding: 14px 18px;
  border-radius: 999px;
  border: 3px solid #0b1618;
  background: #fffae6;
  color: #0b1618;
  font-size: 17px;
  font-weight: 900;
}

.type-answer-reveal {
  margin: 0;
  font-size: 14px;
  color: #c6ea84;
}

.pin-instruction {
  margin: 0;
  font-size: 14px;
  font-weight: 700;
  color: #e4f3f5;
}

/* Timer */
.timer-panel {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.timer-stats {
  display: flex;
  justify-content: space-between;
  font-size: 14px;
  font-weight: 900;
}

.points-ticker {
  color: #ffc679;
}

.feedback-banner {
  padding: 14px 16px;
  border-radius: 14px;
  border: 2.5px solid #0b1618;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}

.feedback-banner.ok {
  background: #276e20;
}

.feedback-banner.wrong {
  background: #8b2844;
}

.feedback-banner strong {
  display: block;
  font-size: 16px;
}

.feedback-banner span {
  font-size: 13px;
  color: #eef9fb;
}

/* Right Media Frame */
.play-right-col {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.play-media-frame {
  position: relative;
  border-radius: 22px;
  border: 5px solid #0b1618;
  background: #0b1618;
  overflow: hidden;
  aspect-ratio: 16 / 10;
  box-shadow: 0 12px 30px rgba(0, 0, 0, 0.35);
}

.play-media-frame.clickable {
  cursor: crosshair;
}

.play-media-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.play-media-fallback {
  width: 100%;
  height: 100%;
  display: grid;
  place-items: center;
  padding: 24px;
  text-align: center;
  font-size: 24px;
  font-weight: 900;
  background: linear-gradient(135deg, #163c41, #23616a);
}

.stage-pin {
  position: absolute;
  transform: translate(-50%, -85%);
  display: flex;
  flex-direction: column;
  align-items: center;
  pointer-events: none;
}

.stage-pin span {
  padding: 2px 8px;
  border-radius: 999px;
  background: #0b1618;
  color: #ffffff;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}

.funfact-overlay {
  position: absolute;
  inset: 0;
  background: rgba(3, 18, 20, 0.74);
  padding: 24px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  gap: 10px;
}

.funfact-kicker {
  padding: 4px 12px;
  border-radius: 999px;
  background: #ffc679;
  color: #0b1618;
  font-size: 11px;
  font-weight: 900;
  letter-spacing: 0.08em;
}

.funfact-text {
  margin: 0;
  font-size: clamp(16px, 2vw, 22px);
  font-weight: 900;
  line-height: 1.4;
}

.player-footer-badge {
  align-self: flex-end;
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 6px 14px 6px 7px;
  border-radius: 999px;
  background: rgba(3, 29, 33, 0.72);
  border: 2px solid rgba(255, 255, 255, 0.14);
}

.mini-av {
  width: 30px;
  height: 30px;
  border-radius: 999px;
  border: 2px solid #0b1618;
  display: grid;
  place-items: center;
  font-size: 15px;
}

.score-chip {
  padding: 2px 9px;
  border-radius: 999px;
  background: #c6ea84;
  color: #0b1618;
  font-size: 12px;
  font-weight: 900;
}

/* Scoreboard */
.scoreboard-stage,
.podium-stage {
  flex: 1;
  width: min(100%, 760px);
  margin: 0 auto;
  padding: 40px 20px 56px;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.stage-title {
  margin: 0 0 18px;
  font-size: clamp(28px, 4.5vw, 42px);
  font-weight: 900;
}

.rank-list {
  position: relative;
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.rank-pill {
  position: relative;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 18px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.12);
  border: 2.5px solid #0b1618;
  transition: box-shadow 0.28s ease, background-color 0.28s ease;
}

.rank-pill.me {
  background: linear-gradient(90deg, #ff94ab, #ffc679);
  color: #0b1618;
  box-shadow: 0 4px 0 #0b1618;
}

.rank-pill.climbed {
  z-index: 2;
  box-shadow: 0 0 0 3px rgba(198, 234, 132, 0.72), 0 8px 20px rgba(0, 0, 0, 0.28);
}

.rank-swap-move {
  transition: transform 0.56s cubic-bezier(0.22, 1, 0.36, 1);
}

.rank-num {
  width: 34px;
  font-weight: 900;
  font-size: 16px;
}

.rank-name {
  flex: 1;
  text-align: left;
  font-weight: 900;
  font-size: 16px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 8px;
}

.rank-me-tag {
  font-style: normal;
  padding: 2px 8px;
  border-radius: 999px;
  background: #0b1618;
  color: #fffae6;
  font-size: 10px;
}

.rank-move-badge {
  display: inline-flex;
  align-items: center;
  padding: 2px 8px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 900;
  animation: badgePop 0.32s cubic-bezier(0.22, 1, 0.36, 1);
}

.rank-move-badge.up {
  background: #c6ea84;
  color: #124000;
}

.rank-move-badge.down {
  background: rgba(11, 22, 24, 0.35);
  color: #ffd3de;
}

.rank-score-wrap {
  display: inline-flex;
  align-items: center;
  gap: 10px;
}

.rank-delta-pill {
  padding: 3px 10px;
  border-radius: 999px;
  background: #00a76d;
  color: #ffffff;
  font-size: 12px;
  font-weight: 900;
  border: 2px solid #0b1618;
  transform: scale(0.88);
  opacity: 0.85;
  transition: transform 0.26s cubic-bezier(0.22, 1, 0.36, 1), opacity 0.26s ease;
}

.rank-delta-pill.active {
  transform: scale(1);
  opacity: 1;
}

.rank-score {
  min-width: 64px;
  text-align: right;
  font-size: 19px;
  font-weight: 900;
  font-variant-numeric: tabular-nums;
  transition: transform 0.2s ease;
}

.rank-pill.counting .rank-score {
  transform: scale(1.08);
}

@keyframes badgePop {
  0% {
    opacity: 0;
    transform: translateY(6px) scale(0.8);
  }
  100% {
    opacity: 1;
    transform: translateY(0) scale(1);
  }
}

/* Podium */
.trophy-icon {
  color: #ffc679;
  margin-bottom: 6px;
}

.podium-sub {
  margin: 0 0 26px;
  font-size: 16px;
  color: #d7ecee;
}

.podium-grid {
  width: 100%;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  align-items: end;
  gap: 14px;
  margin-bottom: 26px;
}

.podium-col {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
}

.podium-col.place-1 { order: 2; }
.podium-col.place-2 { order: 1; }
.podium-col.place-3 { order: 3; }

.podium-avatar {
  width: 66px;
  height: 66px;
  border-radius: 999px;
  border: 3.5px solid #0b1618;
  display: grid;
  place-items: center;
  font-size: 32px;
  box-shadow: 0 4px 0 #0b1618;
}

.podium-name {
  font-size: 14px;
  font-weight: 900;
}

.podium-block {
  width: 100%;
  border-radius: 16px 16px 8px 8px;
  border: 3px solid #0b1618;
  background: #23616a;
  padding: 14px 10px;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 4px;
}

.place-1 .podium-block {
  min-height: 138px;
  background: #ffc679;
  color: #0b1618;
}

.place-2 .podium-block {
  min-height: 106px;
  background: #abfdd7;
  color: #0b1618;
}

.place-3 .podium-block {
  min-height: 88px;
  background: #ff94ab;
  color: #0b1618;
}

.podium-rank {
  font-size: 30px;
  font-weight: 900;
  line-height: 1;
}

.podium-pts {
  font-size: 13px;
  font-weight: 900;
}

.rating-box {
  padding: 14px 22px;
  border-radius: 16px;
  background: rgba(3, 29, 33, 0.45);
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  margin-bottom: 24px;
  font-size: 14px;
  font-weight: 800;
}

.star-row {
  display: flex;
  gap: 6px;
}

.star-btn {
  border: 0;
  background: transparent;
  cursor: pointer;
  padding: 2px;
}

.podium-actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
}

/* Report */
.report-stage {
  width: min(100%, 1080px);
  margin: 0 auto;
  padding: 28px 20px 56px;
}

.report-head {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}

.report-head h2 {
  margin: 0 0 4px;
  font-size: 26px;
  font-weight: 900;
}

.report-head p {
  margin: 0;
  font-size: 14px;
  color: #c5e3e7;
}

.report-head-actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}

.report-table-wrap {
  border-radius: 16px;
  overflow-x: auto;
  background: #fffae6;
  color: #0b1618;
  border: 3px solid #0b1618;
}

.report-table {
  width: 100%;
  border-collapse: collapse;
  font-size: 13px;
}

.report-table th,
.report-table td {
  padding: 12px 14px;
  border-bottom: 1px solid #e2decb;
  text-align: left;
}

.report-table th {
  background: #133338;
  color: #fffae6;
  font-weight: 900;
}

.q-cell {
  max-width: 280px;
  font-weight: 800;
}

.status-pill {
  padding: 3px 9px;
  border-radius: 999px;
  font-size: 11px;
  font-weight: 900;
}

.status-pill.ok {
  background: #c6ea84;
  color: #164800;
}

.status-pill.bad {
  background: #ffc4d2;
  color: #8b1332;
}

@media (max-width: 900px) {
  .play-stage {
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 14px;
    padding: 16px 16px 32px;
  }

  .play-left-col,
  .play-right-col {
    display: contents;
  }

  .preview-ribbon {
    order: 0;
    align-self: center;
  }

  .play-media-frame {
    order: 1;
    aspect-ratio: 16 / 9;
    max-height: 260px;
    border-radius: 16px;
    border-width: 3.5px;
  }

  .play-question-heading {
    order: 2;
    text-align: center;
    font-size: clamp(19px, 4.8vw, 24px);
    margin-top: 2px;
  }

  .timer-panel {
    order: 3;
    gap: 4px;
  }

  .play-answer-block {
    order: 4;
  }

  .buttons-stack .q-answer-pill {
    justify-content: center;
    text-align: center;
    padding: 12px 18px;
  }

  .buttons-stack .pill-mark {
    position: absolute;
    right: 14px;
  }

  .feedback-banner {
    order: 5;
  }

  .player-footer-badge {
    order: 6;
    align-self: center;
    margin-top: 4px;
  }

  .play-quiz-name {
    display: none;
  }
}
</style>

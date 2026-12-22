import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import {
  CALCULUS_VARIATION_DEMO_QUIZ_ID,
  MOCK_LOBBY_BOTS,
  MOCK_QUIZZES,
  PRESET_MEDIA_GALLERY,
  createCalculusVariationDemoQuiz,
  createEmptySlide,
  isSlideValid,
} from '../data/mock-quizzes'
import type {
  QuizCategoryId,
  QuizItem,
  QuizLanguage,
  QuizLobbyPlayer,
  QuizSettings,
  QuizSlide,
  QuizSlideType,
} from '../models/quiz'

const STORAGE_KEY = 'coursehub.quizzes.v1'
const CHAPTERS_STORAGE_KEY = 'coursehub.teacher.chapters.v1'
const DEMO_SEED_FLAG_KEY = 'coursehub.demo.quiz.khao-sat-bien-thien.seeded.v1'

export interface CreateLessonQuizOptions {
  courseId: number
  lessonId: number
  courseTitle?: string
  lessonName?: string
  authorName?: string
  title?: string
}

function cloneDeep<T>(value: T): T {
  return JSON.parse(JSON.stringify(value)) as T
}

interface StoredChapterSummary {
  courseId?: number
  lessons?: Array<{ id?: number; lessonName?: string }>
}

function findMatchingLessonInChaptersStorage(): {
  courseId: number
  lessonId: number
  lessonName: string
} | null {
  if (typeof window === 'undefined') return null
  try {
    const raw = window.localStorage.getItem(CHAPTERS_STORAGE_KEY)
    if (!raw) return null
    const parsed = JSON.parse(raw) as { chaptersByCourse?: Record<string, StoredChapterSummary[]> }
    const byCourse = parsed?.chaptersByCourse
    if (!byCourse || typeof byCourse !== 'object') return null

    for (const [courseKey, chapters] of Object.entries(byCourse)) {
      const parsedCourseId = Number(courseKey)
      if (!Number.isFinite(parsedCourseId) || !Array.isArray(chapters)) continue
      for (const chapter of chapters) {
        if (!Array.isArray(chapter?.lessons)) continue
        for (const lesson of chapter.lessons) {
          const name = typeof lesson?.lessonName === 'string' ? lesson.lessonName : ''
          if (
            typeof lesson?.id === 'number' &&
            name.toLocaleLowerCase('vi').includes('khảo sát sự biến thiên')
          ) {
            return {
              courseId: typeof chapter.courseId === 'number' ? chapter.courseId : parsedCourseId,
              lessonId: lesson.id,
              lessonName: name,
            }
          }
        }
      }
    }
  } catch {
    return null
  }
  return null
}

function loadInitialQuizzes(): QuizItem[] {
  if (typeof window === 'undefined') return cloneDeep(MOCK_QUIZZES)
  let list: QuizItem[]
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY)
    if (!raw) {
      list = cloneDeep(MOCK_QUIZZES)
    } else {
      const parsed = JSON.parse(raw) as unknown
      list = Array.isArray(parsed) && parsed.length > 0 ? (parsed as QuizItem[]) : cloneDeep(MOCK_QUIZZES)
    }
  } catch {
    list = cloneDeep(MOCK_QUIZZES)
  }

  // One-time demo attachment for "Bài 1 - Khảo sát sự biến thiên của hàm số" when present in localStorage.
  try {
    const alreadySeeded = window.localStorage.getItem(DEMO_SEED_FLAG_KEY) === '1'
    const existingDemo = list.find((item) => item.id === CALCULUS_VARIATION_DEMO_QUIZ_ID)
    const matchedLesson = findMatchingLessonInChaptersStorage()

    if (!alreadySeeded && !existingDemo && matchedLesson) {
      const demoQuiz = createCalculusVariationDemoQuiz({
        courseId: matchedLesson.courseId,
        lessonId: matchedLesson.lessonId,
        lessonName: matchedLesson.lessonName,
      })
      list = [demoQuiz, ...list]
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(list))
      window.localStorage.setItem(DEMO_SEED_FLAG_KEY, '1')
    }
  } catch {
    // Ignore storage errors in preview mode.
  }

  return list
}

function generatePin(): string {
  const part1 = Math.floor(100 + Math.random() * 900)
  const part2 = Math.floor(100 + Math.random() * 900)
  return `${part1} ${part2}`
}

export const useQuizStore = defineStore('quiz', () => {
  const quizzes = ref<QuizItem[]>(loadInitialQuizzes())
  const selectedCategory = ref<QuizCategoryId>('all')
  const searchQuery = ref('')
  const activeRole = ref<'teacher' | 'student'>('teacher')
  const recentAiTopics = ref<string[]>([
    'Lập trình Spring Boot cơ bản',
    'Lịch sử Việt Nam thời nhà Lý',
    'Ngữ pháp Tiếng Anh B1',
    'Hệ Mặt Trời & Vũ trụ',
  ])

  // Lobby / player state
  const currentPlayerName = ref('Bạn (Học viên)')
  const currentPlayerEmoji = ref('🚀')
  const currentPlayerBg = ref('#6FEEFF')
  const lobbyPlayers = ref<QuizLobbyPlayer[]>(cloneDeep(MOCK_LOBBY_BOTS))

  // Editor transient status
  const lastSavedAt = ref<number | null>(null)

  const filteredQuizzes = computed(() => {
    const query = searchQuery.value.trim().toLowerCase()
    return quizzes.value.filter((quiz) => {
      const matchesCategory =
        selectedCategory.value === 'all' || quiz.settings.category === selectedCategory.value
      const matchesQuery =
        !query ||
        quiz.settings.title.toLowerCase().includes(query) ||
        quiz.settings.description.toLowerCase().includes(query) ||
        quiz.tags.some((tag) => tag.toLowerCase().includes(query))
      return matchesCategory && matchesQuery
    })
  })

  const recentlyPublished = computed(() => filteredQuizzes.value)

  const aiGeneratedQuizzes = computed(() =>
    filteredQuizzes.value.filter((quiz) => quiz.isAiGenerated),
  )

  const popularQuizzes = computed(() =>
    [...filteredQuizzes.value].sort((a, b) => b.playCount - a.playCount),
  )

  function getQuizById(quizId: string): QuizItem | undefined {
    return quizzes.value.find((q) => q.id === quizId)
  }

  function findQuizByPin(rawPin: string): QuizItem | undefined {
    const normalized = rawPin.replace(/\s+/g, '')
    if (!normalized) return undefined
    return quizzes.value.find((q) => q.pin.replace(/\s+/g, '') === normalized)
  }

  function persistQuizzes() {
    if (typeof window === 'undefined') return
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(quizzes.value))
    } catch {
      // Ignore storage quota errors in local preview mode.
    }
  }

  function touchSaved() {
    lastSavedAt.value = Date.now()
    persistQuizzes()
  }

  function getQuizzesByLesson(courseId: number, lessonId: number): QuizItem[] {
    if (!Number.isFinite(courseId) || !Number.isFinite(lessonId)) return []
    return quizzes.value.filter(
      (quiz) => quiz.courseId === courseId && quiz.lessonId === lessonId,
    )
  }

  function getQuizCountByCourse(courseId: number): number {
    if (!Number.isFinite(courseId)) return 0
    return quizzes.value.filter((quiz) => quiz.courseId === courseId).length
  }

  function createLessonQuiz(options: CreateLessonQuizOptions): QuizItem {
    const today = new Date().toISOString().slice(0, 10)
    const id = `quiz-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`
    const existingCount = getQuizzesByLesson(options.courseId, options.lessonId).length
    const baseLessonName = options.lessonName?.trim() || `Bài học #${options.lessonId}`
    const defaultTitle =
      options.title?.trim() ||
      (existingCount === 0
        ? `Quiz: ${baseLessonName}`
        : `Quiz #${existingCount + 1}: ${baseLessonName}`)
    const authorName = options.authorName?.trim() || 'Giảng viên CourseHub'
    const normalizedHandle = authorName
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/[^a-z0-9]+/g, '')

    const newQuiz: QuizItem = {
      id,
      pin: generatePin(),
      courseId: options.courseId,
      lessonId: options.lessonId,
      courseTitle: options.courseTitle?.trim() || undefined,
      lessonName: baseLessonName,
      authorName,
      authorHandle: `@${normalizedHandle || 'teacher'}`,
      authorRole: 'teacher',
      rating: 5.0,
      ratingCount: 1,
      playCount: 0,
      createdAt: today,
      updatedAt: today,
      tags: ['Bài học', 'CourseHub'],
      isAiGenerated: false,
      settings: {
        title: defaultTitle.slice(0, 200),
        description: `Bài kiểm tra ôn tập kiến thức cho bài học “${baseLessonName}”.`,
        category: 'trivia',
        coverImage: PRESET_MEDIA_GALLERY[0]?.url ?? '',
        language: 'vi',
        visibility: 'unlisted',
        shuffleAnswers: true,
        showLeaderboard: true,
        backgroundMusic: false,
      },
      slides: [],
    }

    quizzes.value.unshift(newQuiz)
    touchSaved()
    return newQuiz
  }

  function deleteQuiz(quizId: string): boolean {
    const next = quizzes.value.filter((quiz) => quiz.id !== quizId)
    if (next.length === quizzes.value.length) return false
    quizzes.value = next
    touchSaved()
    return true
  }

  function deleteQuizzesByLesson(courseId: number, lessonId: number) {
    const next = quizzes.value.filter(
      (quiz) => !(quiz.courseId === courseId && quiz.lessonId === lessonId),
    )
    if (next.length !== quizzes.value.length) {
      quizzes.value = next
      touchSaved()
    }
  }

  function deleteQuizzesByLessons(courseId: number, lessonIds: number[]) {
    if (!lessonIds.length) return
    const idSet = new Set(lessonIds)
    const next = quizzes.value.filter(
      (quiz) => !(quiz.courseId === courseId && quiz.lessonId != null && idSet.has(quiz.lessonId)),
    )
    if (next.length !== quizzes.value.length) {
      quizzes.value = next
      touchSaved()
    }
  }

  function syncLessonQuizMetadata(courseId: number, lessonId: number, lessonName: string) {
    let changed = false
    for (const quiz of quizzes.value) {
      if (quiz.courseId === courseId && quiz.lessonId === lessonId && quiz.lessonName !== lessonName) {
        quiz.lessonName = lessonName
        changed = true
      }
    }
    if (changed) {
      persistQuizzes()
    }
  }

  function createDraftQuiz(title = 'Bài Quiz mới chưa đặt tên'): QuizItem {
    const today = new Date().toISOString().slice(0, 10)
    const id = `quiz-${Date.now()}`
    const newQuiz: QuizItem = {
      id,
      pin: generatePin(),
      authorName: activeRole.value === 'teacher' ? 'Alex Morgan' : currentPlayerName.value,
      authorHandle: activeRole.value === 'teacher' ? '@alexmorgan' : '@student_demo',
      authorRole: activeRole.value,
      rating: 5.0,
      ratingCount: 1,
      playCount: 0,
      createdAt: today,
      updatedAt: today,
      tags: ['Mới tạo', 'CourseHub'],
      isAiGenerated: false,
      settings: {
        title,
        description: 'Mô tả ngắn cho bài quiz mới trên CourseHub.',
        category: 'trivia',
        coverImage: PRESET_MEDIA_GALLERY[0]?.url ?? '',
        language: 'vi',
        visibility: 'public',
        shuffleAnswers: true,
        showLeaderboard: true,
        backgroundMusic: true,
      },
      slides: [],
    }
    quizzes.value.unshift(newQuiz)
    touchSaved()
    return newQuiz
  }

  function updateQuizSettings(quizId: string, patch: Partial<QuizSettings>) {
    const target = getQuizById(quizId)
    if (!target) return
    target.settings = { ...target.settings, ...patch }
    target.updatedAt = new Date().toISOString().slice(0, 10)
    touchSaved()
  }

  function addSlide(quizId: string, type: QuizSlideType): QuizSlide | null {
    const target = getQuizById(quizId)
    if (!target) return null
    const slide = createEmptySlide(type)
    target.slides.push(slide)
    touchSaved()
    return slide
  }

  function updateSlide(quizId: string, slideId: string, updated: QuizSlide) {
    const target = getQuizById(quizId)
    if (!target) return
    const index = target.slides.findIndex((s) => s.id === slideId)
    if (index === -1) return
    target.slides[index] = updated
    touchSaved()
  }

  function duplicateSlide(quizId: string, slideId: string): QuizSlide | null {
    const target = getQuizById(quizId)
    if (!target) return null
    const index = target.slides.findIndex((s) => s.id === slideId)
    if (index === -1) return null
    const original = target.slides[index]
    if (!original) return null
    const copy = cloneDeep(original)
    copy.id = `slide-${Date.now()}-${Math.random().toString(36).slice(2, 6)}`
    target.slides.splice(index + 1, 0, copy)
    touchSaved()
    return copy
  }

  function deleteSlide(quizId: string, slideId: string): boolean {
    const target = getQuizById(quizId)
    if (!target) return false
    const index = target.slides.findIndex((s) => s.id === slideId)
    if (index === -1) return false
    target.slides.splice(index, 1)
    touchSaved()
    return true
  }

  function generateMockSlidesFromPdf(quizId: string, fileName: string): QuizSlide[] {
    const target = getQuizById(quizId)
    if (!target) return []
    const cleanName = fileName.replace(/\.pdf$/i, '')
    const generated: QuizSlide[] = [
      {
        ...createEmptySlide('buttons', 'pdf1'),
        question: `Nội dung trọng tâm đầu tiên được rút trích từ tài liệu "${cleanName}" là gì?`,
        mediaUrl: PRESET_MEDIA_GALLERY[0]?.url ?? null,
        correctAnswer: 'Khái niệm nền tảng và mục tiêu áp dụng thực tế',
        falseAnswers: [
          'Chỉ liệt kê thông số không có ví dụ',
          'Nội dung ngoài phạm vi môn học',
          'Ghi chú nháp chưa kiểm chứng',
        ],
        funFact: `Câu hỏi được AI tạo mô phỏng từ tài liệu PDF "${fileName}". Bạn có thể chỉnh sửa lại câu chữ tùy ý.`,
      },
      {
        ...createEmptySlide('checkboxes', 'pdf2'),
        question: `Theo "${cleanName}", những yếu tố nào cần đảm bảo khi triển khai thực tế?`,
        mediaUrl: PRESET_MEDIA_GALLERY[1]?.url ?? null,
        checkboxOptions: [
          { id: `pdf-cb1-${Date.now()}`, text: 'Tính nhất quán và dễ bảo trì', isCorrect: true },
          { id: `pdf-cb2-${Date.now()}`, text: 'Kiểm thử đầy đủ các trường hợp biên', isCorrect: true },
          { id: `pdf-cb3-${Date.now()}`, text: 'Bỏ qua bước đánh giá kết quả', isCorrect: false },
          { id: `pdf-cb4-${Date.now()}`, text: 'Ghi chép tài liệu rõ ràng', isCorrect: true },
        ],
        funFact: 'Chế độ nhiều lựa chọn giúp kiểm tra khả năng tổng hợp nhiều ý trong cùng một đoạn tài liệu.',
      },
      {
        ...createEmptySlide('type-answer', 'pdf3'),
        question: `Từ khóa chính mô tả chủ đề của tài liệu "${cleanName}" là gì?`,
        acceptedAnswers: [cleanName, 'CourseHub'],
        funFact: 'Bạn có thể thêm nhiều biến thể đáp án chấp nhận để học viên trả lời linh hoạt hơn.',
      },
    ]
    target.slides.push(...generated)
    touchSaved()
    return generated
  }

  function generateAiQuiz(options: {
    subject: string
    questionCount: number
    language: QuizLanguage
    withImages: boolean
  }): QuizItem {
    const topic = options.subject.trim() || 'Kiến thức tổng hợp CourseHub'
    if (!recentAiTopics.value.includes(topic)) {
      recentAiTopics.value.unshift(topic)
      if (recentAiTopics.value.length > 6) recentAiTopics.value.pop()
    }

    const today = new Date().toISOString().slice(0, 10)
    const slides: QuizSlide[] = []
    const mediaPool = PRESET_MEDIA_GALLERY

    for (let i = 0; i < options.questionCount; i += 1) {
      const media = options.withImages ? (mediaPool[i % mediaPool.length]?.url ?? null) : null
      if (i % 4 === 0) {
        slides.push({
          ...createEmptySlide('buttons', `ai${i}`),
          question: `Câu ${i + 1}: Đâu là nhận định chính xác nhất về "${topic}"?`,
          mediaUrl: media,
          correctAnswer: `Nguyên lý cốt lõi #${i + 1} của ${topic}`,
          falseAnswers: [
            `Khái niệm dễ gây nhầm lẫn về ${topic}`,
            'Phương án chưa chính xác theo giáo trình',
            'Trường hợp ngoại lệ không áp dụng',
          ],
          funFact: `Mẹo ghi nhớ nhanh về ${topic}: hãy liên hệ lý thuyết với ví dụ thực tế trong bài học!`,
        })
      } else if (i % 4 === 1) {
        slides.push({
          ...createEmptySlide('checkboxes', `ai${i}`),
          question: `Câu ${i + 1}: Chọn những đặc điểm đúng khi tìm hiểu về "${topic}":`,
          mediaUrl: media,
          checkboxOptions: [
            { id: `ai-cb-${i}-1`, text: `Ứng dụng thực tế của ${topic}`, isCorrect: true },
            { id: `ai-cb-${i}-2`, text: 'Cấu trúc rõ ràng, dễ mở rộng', isCorrect: true },
            { id: `ai-cb-${i}-3`, text: 'Không liên quan đến mục tiêu học tập', isCorrect: false },
            { id: `ai-cb-${i}-4`, text: 'Hỗ trợ tư duy phân tích', isCorrect: true },
          ],
          funFact: `Câu hỏi nhiều lựa chọn về ${topic} giúp đánh giá mức độ hiểu sâu hơn trắc nghiệm đơn.`,
        })
      } else if (i % 4 === 2) {
        slides.push({
          ...createEmptySlide('reorder', `ai${i}`),
          question: `Câu ${i + 1}: Sắp xếp quy trình học hiệu quả chủ đề "${topic}" từ bước 1 đến bước 4:`,
          mediaUrl: media,
          reorderItems: [
            'Nắm khái niệm cơ bản',
            'Phân tích ví dụ minh họa',
            'Thực hành giải bài tập',
            'Tổng kết và kiểm tra lại',
          ],
          funFact: 'Học theo chu trình 4 bước giúp tăng khả năng ghi nhớ lâu dài.',
        })
      } else {
        slides.push({
          ...createEmptySlide('type-answer', `ai${i}`),
          question: `Câu ${i + 1}: Gõ tên chủ đề chính của bài quiz này để nhận điểm thưởng:`,
          mediaUrl: media,
          acceptedAnswers: [topic, topic.toLowerCase()],
          funFact: 'Câu hỏi nhập đáp án giúp rèn kỹ năng nhớ chính xác thuật ngữ.',
        })
      }
    }

    const aiQuiz: QuizItem = {
      id: `quiz-ai-${Date.now()}`,
      pin: generatePin(),
      authorName: 'CourseHub AI',
      authorHandle: '@coursehub_ai',
      authorRole: 'teacher',
      rating: 4.9,
      ratingCount: 1,
      playCount: 1,
      createdAt: today,
      updatedAt: today,
      tags: ['AI', topic, 'CourseHub'],
      isAiGenerated: true,
      settings: {
        title: `Quiz AI: ${topic}`,
        description: `Bộ ${options.questionCount} câu hỏi được tạo tự động bằng AI xoay quanh chủ đề "${topic}".`,
        category: 'trivia',
        coverImage: mediaPool[0]?.url ?? '',
        language: options.language,
        visibility: 'public',
        shuffleAnswers: true,
        showLeaderboard: true,
        backgroundMusic: true,
      },
      slides,
    }

    quizzes.value.unshift(aiQuiz)
    touchSaved()
    return aiQuiz
  }

  function joinLobbyOnThisDevice(name: string, emoji: string, bg: string) {
    currentPlayerName.value = name.trim() || 'Người chơi'
    currentPlayerEmoji.value = emoji
    currentPlayerBg.value = bg

    const existing = lobbyPlayers.value.find((p) => p.isCurrentUser)
    if (existing) {
      existing.name = currentPlayerName.value
      existing.avatarEmoji = emoji
      existing.avatarBg = bg
    } else {
      lobbyPlayers.value.unshift({
        id: 'current-user',
        name: currentPlayerName.value,
        avatarEmoji: emoji,
        avatarBg: bg,
        isHost: activeRole.value === 'teacher',
        isCurrentUser: true,
        score: 0,
      })
    }
  }

  function resetLobby() {
    lobbyPlayers.value = [
      {
        id: 'current-user',
        name: currentPlayerName.value,
        avatarEmoji: currentPlayerEmoji.value,
        avatarBg: currentPlayerBg.value,
        isHost: activeRole.value === 'teacher',
        isCurrentUser: true,
        score: 0,
      },
      ...cloneDeep(MOCK_LOBBY_BOTS),
    ]
  }

  function getInvalidSlideIds(quizId: string): string[] {
    const target = getQuizById(quizId)
    if (!target) return []
    return target.slides.filter((s) => !isSlideValid(s)).map((s) => s.id)
  }

  return {
    quizzes,
    selectedCategory,
    searchQuery,
    activeRole,
    recentAiTopics,
    currentPlayerName,
    currentPlayerEmoji,
    currentPlayerBg,
    lobbyPlayers,
    lastSavedAt,
    filteredQuizzes,
    recentlyPublished,
    aiGeneratedQuizzes,
    popularQuizzes,
    getQuizById,
    getQuizzesByLesson,
    getQuizCountByCourse,
    findQuizByPin,
    createDraftQuiz,
    createLessonQuiz,
    updateQuizSettings,
    deleteQuiz,
    deleteQuizzesByLesson,
    deleteQuizzesByLessons,
    syncLessonQuizMetadata,
    addSlide,
    updateSlide,
    duplicateSlide,
    deleteSlide,
    generateMockSlidesFromPdf,
    generateAiQuiz,
    joinLobbyOnThisDevice,
    resetLobby,
    getInvalidSlideIds,
  }
})

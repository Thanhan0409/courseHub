import type {
  QuizCategoryMeta,
  QuizItem,
  QuizLobbyPlayer,
  QuizSlide,
  QuizSlideType,
  QuizVoiceOption,
} from '../models/quiz'

function makeCoverSvg(bg1: string, bg2: string, emoji: string, badge: string, accent: string): string {
  const svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 360">
    <defs>
      <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
        <stop offset="0%" stop-color="${bg1}"/>
        <stop offset="100%" stop-color="${bg2}"/>
      </linearGradient>
    </defs>
    <rect width="640" height="360" fill="url(#g)"/>
    <circle cx="540" cy="70" r="95" fill="${accent}" fill-opacity="0.18"/>
    <circle cx="90" cy="310" r="120" fill="#ffffff" fill-opacity="0.08"/>
    <rect x="28" y="26" rx="14" ry="14" width="176" height="34" fill="#031d21" fill-opacity="0.55"/>
    <text x="116" y="48" font-family="Nunito,Arial,sans-serif" font-size="16" font-weight="800" fill="#fffae6" text-anchor="middle">${badge}</text>
    <text x="320" y="218" font-size="112" text-anchor="middle">${emoji}</text>
  </svg>`
  return `data:image/svg+xml;charset=UTF-8,${encodeURIComponent(svg)}`
}

export const QUIZ_CATEGORIES: QuizCategoryMeta[] = [
  { id: 'all', label: 'Trang chủ', accent: '#FF94AB' },
  { id: 'art-literature', label: 'Nghệ thuật & Văn học', accent: '#E5DCBA' },
  { id: 'entertainment', label: 'Giải trí', accent: '#FFC679' },
  { id: 'geography', label: 'Địa lý', accent: '#ABFDD7' },
  { id: 'history', label: 'Lịch sử', accent: '#EBDAC3' },
  { id: 'languages', label: 'Ngôn ngữ', accent: '#FFFAE6' },
  { id: 'science-nature', label: 'Khoa học & Tự nhiên', accent: '#C6EA84' },
  { id: 'sports', label: 'Thể thao', accent: '#FFA7A0' },
  { id: 'trivia', label: 'Đố vui', accent: '#86CDE2' },
]

export const SLIDE_TYPE_META: Record<
  QuizSlideType,
  { title: string; subtitle: string; iconBg: string; hasLightning?: boolean }
> = {
  buttons: {
    title: 'Trắc nghiệm (1 đáp án)',
    subtitle: 'Một đáp án đúng',
    iconBg: '#C6EA84',
  },
  checkboxes: {
    title: 'Nhiều lựa chọn',
    subtitle: 'Nhiều đáp án đúng',
    iconBg: '#FFFAE6',
  },
  reorder: {
    title: 'Sắp xếp thứ tự',
    subtitle: 'Đặt các đáp án theo đúng thứ tự',
    iconBg: '#ABFDD7',
  },
  range: {
    title: 'Thang đo giá trị',
    subtitle: 'Đoán đáp án trên thang số',
    iconBg: '#FFC679',
  },
  location: {
    title: 'Bản đồ (Địa điểm)',
    subtitle: 'Ghim đáp án trên bản đồ',
    iconBg: '#FF6790',
    hasLightning: true,
  },
  pinpoint: {
    title: 'Chấm điểm trên ảnh',
    subtitle: 'Ghim đáp án lên hình ảnh',
    iconBg: '#86CDE2',
  },
  'type-answer': {
    title: 'Nhập đáp án',
    subtitle: 'Gõ câu trả lời đúng',
    iconBg: '#FFFAE6',
  },
  info: {
    title: 'Slide thông tin',
    subtitle: 'Cung cấp thêm ngữ cảnh',
    iconBg: '#ABFDD7',
  },
}

export const VOICE_OPTIONS: Array<{ value: QuizVoiceOption; label: string }> = [
  { value: 'vi-linh', label: 'Tiếng Việt (Linh)' },
  { value: 'vi-minh', label: 'Tiếng Việt (Minh)' },
  { value: 'en-charles', label: 'English (Charles)' },
  { value: 'off', label: 'Tắt giọng đọc' },
]

export const TIME_LIMIT_OPTIONS: Array<{ value: number; label: string }> = [
  { value: 6, label: 'Rất nhanh (6 giây)' },
  { value: 10, label: 'Nhanh (10 giây)' },
  { value: 20, label: 'Bình thường (20 giây)' },
  { value: 30, label: 'Chậm (30 giây)' },
  { value: 45, label: 'Suy luận sâu (45 giây)' },
  { value: 60, label: 'Mở rộng (60 giây)' },
]

export const PRESET_MEDIA_GALLERY: Array<{ id: string; label: string; url: string }> = [
  {
    id: 'code-screen',
    label: 'Lập trình Web & Vue',
    url: makeCoverSvg('#163c41', '#23616a', '💻', 'FRONTEND', '#6FEEFF'),
  },
  {
    id: 'science-lab',
    label: 'Phòng thí nghiệm Khoa học',
    url: makeCoverSvg('#1c4e40', '#2b7a5b', '🧪', 'KHOA HỌC', '#C6EA84'),
  },
  {
    id: 'world-map',
    label: 'Khám phá Địa lý',
    url: makeCoverSvg('#1d4b6a', '#308490', '🗺️', 'ĐỊA LÝ', '#ABFDD7'),
  },
  {
    id: 'vietnam-history',
    label: 'Di sản & Lịch sử',
    url: makeCoverSvg('#5b3240', '#8b4958', '🏛️', 'LỊCH SỬ', '#FFC679'),
  },
  {
    id: 'solar-system',
    label: 'Hệ Mặt Trời (Chấm điểm)',
    url: makeCoverSvg('#1b1d3a', '#47425d', '🪐', 'VŨ TRỤ', '#FF94AB'),
  },
  {
    id: 'english-chat',
    label: 'Ngôn ngữ & Giao tiếp',
    url: makeCoverSvg('#3c2d5c', '#715f81', '💬', 'NGÔN NGỮ', '#6FEEFF'),
  },
]

export const PRESET_LOCATIONS: Array<{ label: string; x: number; y: number }> = [
  { label: 'Hà Nội, Việt Nam', x: 75, y: 44 },
  { label: 'TP. Hồ Chí Minh, Việt Nam', x: 75, y: 54 },
  { label: 'Tokyo, Nhật Bản', x: 85, y: 36 },
  { label: 'Paris, Pháp', x: 49, y: 30 },
  { label: 'New York, Hoa Kỳ', x: 27, y: 34 },
  { label: 'Sydney, Úc', x: 87, y: 74 },
]

export function createEmptySlide(type: QuizSlideType = 'buttons', idSuffix = ''): QuizSlide {
  const uniqueId = `slide-${Date.now()}-${Math.random().toString(36).slice(2, 6)}${idSuffix}`
  return {
    id: uniqueId,
    type,
    question: '',
    mediaUrl: null,
    mediaAlt: '',
    funFact: '',
    funFactMediaUrl: null,
    questionVoice: 'vi-linh',
    answerVoice: 'vi-linh',
    timeLimitSeconds: type === 'info' ? 6 : 20,
    correctAnswer: '',
    falseAnswers: ['', '', ''],
    checkboxOptions: [
      { id: `${uniqueId}-cb1`, text: '', isCorrect: true },
      { id: `${uniqueId}-cb2`, text: '', isCorrect: false },
      { id: `${uniqueId}-cb3`, text: '', isCorrect: false },
      { id: `${uniqueId}-cb4`, text: '', isCorrect: false },
    ],
    reorderItems: ['', '', '', ''],
    rangeCorrectValue: null,
    rangeMin: 0,
    rangeMax: 50,
    rangeUnit: '',
    rangeRequireExact: false,
    pinpointTarget: null,
    locationTarget: type === 'location' ? { label: 'Hà Nội, Việt Nam', x: 75, y: 44 } : null,
    acceptedAnswers: [''],
  }
}

export function isSlideValid(slide: QuizSlide): boolean {
  if (!slide.question.trim()) return false

  switch (slide.type) {
    case 'buttons':
      return Boolean(slide.correctAnswer.trim()) && slide.falseAnswers.some((item) => item.trim().length > 0)
    case 'checkboxes': {
      const filled = slide.checkboxOptions.filter((opt) => opt.text.trim().length > 0)
      return filled.length >= 2 && filled.some((opt) => opt.isCorrect)
    }
    case 'reorder':
      return slide.reorderItems.filter((item) => item.trim().length > 0).length >= 2
    case 'range':
      return (
        slide.rangeCorrectValue !== null &&
        Number.isFinite(slide.rangeCorrectValue) &&
        slide.rangeMin < slide.rangeMax &&
        slide.rangeCorrectValue >= slide.rangeMin &&
        slide.rangeCorrectValue <= slide.rangeMax
      )
    case 'pinpoint':
      return Boolean(slide.mediaUrl) && slide.pinpointTarget !== null
    case 'location':
      return slide.locationTarget !== null
    case 'type-answer':
      return slide.acceptedAnswers.some((item) => item.trim().length > 0)
    case 'info':
      return true
  }
}

export const MOCK_LOBBY_BOTS: QuizLobbyPlayer[] = [
  {
    id: 'bot-1',
    name: 'Minh Anh',
    avatarEmoji: '🦊',
    avatarBg: '#FFC679',
    isHost: false,
    isCurrentUser: false,
    score: 0,
  },
  {
    id: 'bot-2',
    name: 'Quốc Bảo',
    avatarEmoji: '🐼',
    avatarBg: '#ABFDD7',
    isHost: false,
    isCurrentUser: false,
    score: 0,
  },
  {
    id: 'bot-3',
    name: 'Thu Hà',
    avatarEmoji: '🦄',
    avatarBg: '#FF94AB',
    isHost: false,
    isCurrentUser: false,
    score: 0,
  },
]

export interface DemoLessonQuizTarget {
  courseId: number
  lessonId: number
  courseTitle?: string
  lessonName?: string
}

export const CALCULUS_VARIATION_DEMO_QUIZ_ID = 'quiz-khao-sat-bien-thien'

export function createCalculusVariationDemoQuiz(target?: DemoLessonQuizTarget): QuizItem {
  const today = new Date().toISOString().slice(0, 10)
  const lessonLabel = target?.lessonName?.trim() || 'Bài 1 – Khảo sát sự biến thiên của hàm số'

  return {
    id: CALCULUS_VARIATION_DEMO_QUIZ_ID,
    pin: '202 612',
    courseId: target?.courseId ?? null,
    lessonId: target?.lessonId ?? null,
    courseTitle: target?.courseTitle?.trim() || 'Giải tích 12 & Luyện thi THPT Quốc gia toàn diện',
    lessonName: lessonLabel,
    authorName: 'Lê An',
    authorHandle: '@lean_teacher',
    authorRole: 'teacher',
    rating: 5.0,
    ratingCount: 1,
    playCount: 0,
    createdAt: today,
    updatedAt: today,
    tags: ['Giải tích 12', 'Đạo hàm', 'Sự biến thiên', 'THPT Quốc gia'],
    isAiGenerated: false,
    settings: {
      title: 'Quiz: Khảo sát sự biến thiên của hàm số',
      description:
        'Bộ 6 câu hỏi trắc nghiệm & tương tác giúp ôn tập tính đơn điệu, bảng biến thiên và cực trị của hàm số theo chuẩn đề thi THPT Quốc gia.',
      category: 'science-nature',
      coverImage: makeCoverSvg('#1e1b4b', '#3730a3', '📈', 'GIẢI TÍCH 12', '#818CF8'),
      language: 'vi',
      visibility: 'unlisted',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'math1'),
        id: 'math-ksbt-s1',
        question: 'Cho hàm số y = x³ - 3x² + 2. Hàm số nghịch biến trên khoảng nào dưới đây?',
        mediaUrl: makeCoverSvg('#1e1b4b', '#312e81', '📉', 'TÍNH ĐƠN ĐIỆU', '#A5B4FC'),
        mediaAlt: 'Xét khoảng nghịch biến hàm bậc 3',
        correctAnswer: '(0; 2)',
        falseAnswers: ['(-∞; 0)', '(2; +∞)', '(-2; 0)'],
        funFact:
          "Ta có y' = 3x² - 6x = 3x(x - 2). Giải bất phương trình y' < 0 thu được 0 < x < 2, suy ra hàm số nghịch biến trên khoảng (0; 2).",
        timeLimitSeconds: 30,
      },
      {
        ...createEmptySlide('buttons', 'math2'),
        id: 'math-ksbt-s2',
        question: 'Hàm số y = (2x - 1) / (x + 1) có tính đơn điệu như thế nào?',
        mediaUrl: makeCoverSvg('#134e4a', '#0f766e', '➗', 'HÀM PHÂN THỨC', '#5EEAD4'),
        mediaAlt: 'Hàm phân thức bậc nhất trên bậc nhất',
        correctAnswer: 'Đồng biến trên (-∞; -1) và (-1; +∞)',
        falseAnswers: [
          'Đồng biến trên ℝ \\ {-1}',
          'Nghịch biến trên (-∞; -1) và (-1; +∞)',
          'Đồng biến trên (-∞; 1) và (1; +∞)',
        ],
        funFact:
          "y' = 3 / (x + 1)² > 0 với mọi x ≠ -1. Lưu ý quan trọng khi thi THPT: KHÔNG dùng ký hiệu hợp (∪) hay ℝ \\ {-1} khi kết luận khoảng đơn điệu!",
        timeLimitSeconds: 30,
      },
      {
        ...createEmptySlide('checkboxes', 'math3'),
        id: 'math-ksbt-s3',
        question: 'Cho hàm số y = x⁴ - 2x² + 3. Chọn TẤT CẢ các khẳng định đúng về sự biến thiên của hàm số:',
        mediaUrl: makeCoverSvg('#3b0764', '#6b21a8', '〰️', 'HÀM TRÙNG PHƯƠNG', '#E879F9'),
        mediaAlt: 'Hàm trùng phương bậc 4',
        checkboxOptions: [
          { id: 'math-cb-1', text: 'Hàm số đồng biến trên khoảng (-1; 0)', isCorrect: true },
          { id: 'math-cb-2', text: 'Hàm số đồng biến trên khoảng (1; +∞)', isCorrect: true },
          { id: 'math-cb-3', text: 'Hàm số có 3 điểm cực trị', isCorrect: true },
          { id: 'math-cb-4', text: 'Hàm số nghịch biến trên khoảng (1; +∞)', isCorrect: false },
        ],
        funFact:
          "y' = 4x³ - 4x = 4x(x - 1)(x + 1) đổi dấu qua 3 nghiệm x = -1, 0, 1 nên hàm số có 3 cực trị và đồng biến trên (-1; 0) cũng như (1; +∞).",
        timeLimitSeconds: 45,
      },
      {
        ...createEmptySlide('reorder', 'math4'),
        id: 'math-ksbt-s4',
        question: 'Sắp xếp đúng thứ tự 4 bước chuẩn khi khảo sát sự biến thiên của hàm số y = f(x):',
        mediaUrl: makeCoverSvg('#172554', '#1d4ed8', '🧭', 'QUY TRÌNH 4 BƯỚC', '#93C5FD'),
        mediaAlt: 'Quy trình khảo sát sự biến thiên',
        reorderItems: [
          'Tìm tập xác định D của hàm số',
          "Tính đạo hàm y' và tìm điểm làm y' = 0 hoặc không xác định",
          "Lập bảng biến thiên (xét dấu y' và chiều biến thiên)",
          'Kết luận khoảng đồng biến, nghịch biến và cực trị',
        ],
        funFact:
          'Luôn tìm tập xác định D ở bước đầu tiên để không bị bỏ sót các điểm gián đoạn hoặc tiệm cận khi lập bảng biến thiên.',
        timeLimitSeconds: 45,
      },
      {
        ...createEmptySlide('range', 'math5'),
        id: 'math-ksbt-s5',
        question: 'Tìm giá trị cực đại y_CĐ của hàm số y = -x³ + 3x + 4 (chọn trên thang 0 – 12):',
        mediaUrl: makeCoverSvg('#4c1d95', '#5b21b6', '⛰️', 'GIÁ TRỊ CỰC ĐẠI', '#C4B5FD'),
        mediaAlt: 'Tìm giá trị cực đại của hàm bậc 3',
        rangeCorrectValue: 6,
        rangeMin: 0,
        rangeMax: 12,
        rangeUnit: '',
        rangeRequireExact: true,
        funFact:
          "y' = -3x² + 3 = 0 ⇔ x = ±1. Đạo hàm đổi dấu từ dương sang âm khi qua x = 1, nên hàm số đạt cực đại tại x = 1 với y_CĐ = y(1) = -1 + 3 + 4 = 6.",
        timeLimitSeconds: 45,
      },
      {
        ...createEmptySlide('type-answer', 'math6'),
        id: 'math-ksbt-s6',
        question: 'Hàm số y = x³ - 3x² + 5 đạt cực tiểu tại x bằng bao nhiêu? (Nhập số nguyên)',
        mediaUrl: makeCoverSvg('#064e3b', '#047857', '🎯', 'ĐIỂM CỰC TIỂU', '#6EE7B7'),
        mediaAlt: 'Tìm điểm cực tiểu của hàm số',
        acceptedAnswers: ['2', 'x = 2', 'x=2'],
        funFact:
          "Ta có y' = 3x² - 6x = 3x(x - 2). Đạo hàm đổi dấu từ âm sang dương qua x = 2 nên hàm số đạt cực tiểu tại x = 2 (với y_CT = 1).",
        timeLimitSeconds: 30,
      },
    ],
  }
}

export const MOCK_QUIZZES: QuizItem[] = [
  {
    id: 'quiz-vue-ts',
    pin: '194 199',
    authorName: 'Alex Morgan',
    authorHandle: '@alexmorgan',
    authorRole: 'teacher',
    rating: 4.9,
    ratingCount: 128,
    playCount: 1420,
    createdAt: '2026-12-10',
    updatedAt: '2026-12-15',
    tags: ['Vue 3', 'TypeScript', 'Frontend', 'CourseHub'],
    isAiGenerated: false,
    settings: {
      title: 'Thử thách Vue 3 & TypeScript Thực chiến',
      description:
        'Bộ câu hỏi tương tác đa dạng (trắc nghiệm, nhiều lựa chọn, sắp xếp, thang đo, nhập đáp án) giúp học viên ôn tập kiến thức Vue 3 Composition API và TypeScript.',
      category: 'science-nature',
      coverImage: makeCoverSvg('#133338', '#23616a', '⚡', 'VUE 3 + TS', '#6FEEFF'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'q1'),
        id: 'vue-s1',
        question: 'Trong Vue 3 Composition API, hàm nào dùng để tạo biến reactive cho kiểu dữ liệu nguyên thủy (number, string)?',
        mediaUrl: makeCoverSvg('#163c41', '#308490', '🧩', 'COMPOSITION API', '#ABFDD7'),
        mediaAlt: 'Vue 3 Composition API',
        correctAnswer: 'ref()',
        falseAnswers: ['reactiveOnly()', 'useState()', 'createSignal()'],
        funFact: 'ref() bọc giá trị trong một object có thuộc tính .value, và trong <template> Vue tự động unwrap mà không cần viết .value!',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('checkboxes', 'q2'),
        id: 'vue-s2',
        question: 'Những từ khóa hoặc cú pháp nào sau đây HỢP LỆ khi bật strict TypeScript (erasableSyntaxOnly) trong CourseHub?',
        mediaUrl: makeCoverSvg('#263a5c', '#47425d', '🛡️', 'STRICT TS', '#C6EA84'),
        mediaAlt: 'TypeScript Strict Mode',
        checkboxOptions: [
          { id: 'cb1', text: 'import type { QuizSlide } from ...', isCorrect: true },
          { id: 'cb2', text: "type Status = 'draft' | 'published'", isCorrect: true },
          { id: 'cb3', text: 'enum Role { STUDENT, TEACHER }', isCorrect: false },
          { id: 'cb4', text: 'interface Course { id: string }', isCorrect: true },
        ],
        funFact: 'erasableSyntaxOnly khuyến khích dùng union types và import type để mã TypeScript có thể tước bỏ kiểu trực tiếp không cần biên dịch runtime.',
        timeLimitSeconds: 25,
      },
      {
        ...createEmptySlide('reorder', 'q3'),
        id: 'vue-s3',
        question: 'Sắp xếp đúng luồng dữ liệu 1 chiều trong kiến trúc Frontend CourseHub từ giao diện xuống HTTP:',
        mediaUrl: makeCoverSvg('#19444a', '#2b7a5b', '🏗️', 'KIẾN TRÚC FE', '#FFC679'),
        mediaAlt: 'Luồng dữ liệu Frontend',
        reorderItems: ['View / Component (.vue)', 'Pinia Store', 'Service Layer', 'API + HttpClient'],
        funFact: 'Tách biệt rõ Store → Service → API giúp thay thế Mock Data bằng Backend thật mà không phải sửa giao diện.',
        timeLimitSeconds: 30,
      },
      {
        ...createEmptySlide('range', 'q4'),
        id: 'vue-s4',
        question: 'Cổng (port) mặc định của Spring Cloud API Gateway trong dự án CourseHub là bao nhiêu? (Thang 7950 – 8050)',
        mediaUrl: makeCoverSvg('#3b2c4e', '#715f81', '🚪', 'API GATEWAY', '#6FEEFF'),
        mediaAlt: 'API Gateway Port',
        rangeCorrectValue: 8000,
        rangeMin: 7950,
        rangeMax: 8050,
        rangeUnit: 'port',
        rangeRequireExact: false,
        funFact: 'API Gateway chạy ở cổng 8000 và điều hướng /api/auth, /api/users, /api/courses đến các service 8081–8083.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('type-answer', 'q5'),
        id: 'vue-s5',
        question: 'Thư viện quản lý trạng thái (State Management) chính thức được sử dụng cùng Vue 3 trong CourseHub tên là gì?',
        mediaUrl: makeCoverSvg('#493142', '#72454e', '🍍', 'STATE STORE', '#FFC679'),
        mediaAlt: 'Pinia Store',
        acceptedAnswers: ['Pinia', 'pinia'],
        funFact: 'Pinia thay thế Vuex với cú pháp Setup Store gọn nhẹ, hỗ trợ TypeScript tự nhiên và tích hợp sẵn DevTools.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('info', 'q6'),
        id: 'vue-s6',
        question: 'Mẹo nhỏ: Khi sử dụng Pinia Setup Store, bạn chỉ cần định nghĩa ref(), computed() và function như trong <script setup>!',
        mediaUrl: makeCoverSvg('#194e40', '#00a76d', '💡', 'MẸO HAY', '#FFFAE6'),
        mediaAlt: 'Pinia Tip',
        timeLimitSeconds: 8,
      },
    ],
  },
  {
    id: 'quiz-vietnam-geo',
    pin: '482 910',
    authorName: 'Nguyễn Minh Quân',
    authorHandle: '@minhquan_geo',
    authorRole: 'teacher',
    rating: 4.8,
    ratingCount: 94,
    playCount: 985,
    createdAt: '2026-12-09',
    updatedAt: '2026-12-14',
    tags: ['Địa lý', 'Việt Nam', 'Bản đồ', 'Khám phá'],
    isAiGenerated: false,
    settings: {
      title: 'Khám phá Địa lý & Danh lam Việt Nam',
      description: 'Thử tài kiến thức về các đỉnh núi, sông ngòi, thành phố và di sản thiên nhiên nổi tiếng khắp dải đất hình chữ S.',
      category: 'geography',
      coverImage: makeCoverSvg('#144955', '#2c8a98', '🌏', 'ĐỊA LÝ VN', '#ABFDD7'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'g1'),
        id: 'geo-s1',
        question: 'Đỉnh núi nào được mệnh danh là "Nóc nhà Đông Dương"?',
        mediaUrl: makeCoverSvg('#1b4f58', '#308490', '🏔️', 'TÂY BẮC', '#C6EA84'),
        mediaAlt: 'Fansipan',
        correctAnswer: 'Fansipan',
        falseAnswers: ['Bạch Mã', 'Ngọc Linh', 'Langbiang'],
        funFact: 'Đỉnh Fansipan thuộc dãy Hoàng Liên Sơn (Lào Cai) có độ cao 3.147,3 mét so với mực nước biển.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('location', 'g2'),
        id: 'geo-s2',
        question: 'Hãy ghim vị trí Thủ đô Hà Nội trên bản đồ thế giới!',
        mediaUrl: null,
        mediaAlt: 'Bản đồ thế giới',
        locationTarget: { label: 'Hà Nội, Việt Nam', x: 75, y: 44 },
        funFact: 'Hà Nội nằm ở vùng Đồng bằng sông Hồng, có hơn 1.000 năm lịch sử kể từ Chiếu dời đô năm 1010.',
        timeLimitSeconds: 25,
      },
      {
        ...createEmptySlide('range', 'g3'),
        id: 'geo-s3',
        question: 'Đường bờ biển Việt Nam dài khoảng bao nhiêu km? (Ước lượng trên thang 2000 – 4500 km)',
        mediaUrl: makeCoverSvg('#0d4d61', '#00a2ca', '🏖️', 'BIỂN ĐẢO', '#6FEEFF'),
        mediaAlt: 'Biển Việt Nam',
        rangeCorrectValue: 3260,
        rangeMin: 2000,
        rangeMax: 4500,
        rangeUnit: 'km',
        rangeRequireExact: false,
        funFact: 'Việt Nam có đường bờ biển dài khoảng 3.260 km trải dài từ Móng Cái (Quảng Ninh) đến Hà Tiên (Kiên Giang).',
        timeLimitSeconds: 20,
      },
    ],
  },
  {
    id: 'quiz-ai-history',
    pin: '731 205',
    authorName: 'CourseHub AI',
    authorHandle: '@coursehub_ai',
    authorRole: 'teacher',
    rating: 4.7,
    ratingCount: 61,
    playCount: 640,
    createdAt: '2026-12-12',
    updatedAt: '2026-12-12',
    tags: ['Lịch sử', 'AI Generated', 'Thế giới'],
    isAiGenerated: true,
    settings: {
      title: 'Những cột mốc Lịch sử Công nghệ Thế giới',
      description: 'Bài quiz được tạo bằng AI tổng hợp các phát minh làm thay đổi nhân loại từ máy in Gutenberg đến Internet và AI hiện đại.',
      category: 'history',
      coverImage: makeCoverSvg('#4d2e42', '#82465b', '🏛️', 'LỊCH SỬ · AI', '#FFC679'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'h1'),
        id: 'his-s1',
        question: 'Ai là người phát minh ra World Wide Web (WWW) vào năm 1989?',
        mediaUrl: makeCoverSvg('#2b3654', '#47425d', '🌐', 'WEB 1989', '#6FEEFF'),
        mediaAlt: 'World Wide Web',
        correctAnswer: 'Tim Berners-Lee',
        falseAnswers: ['Alan Turing', 'Vint Cerf', 'Linus Torvalds'],
        funFact: 'Tim Berners-Lee đã viết trình duyệt web và máy chủ web đầu tiên tại CERN trên máy tính NeXT.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('reorder', 'h2'),
        id: 'his-s2',
        question: 'Sắp xếp các phát minh theo thứ tự thời gian từ SỚM nhất đến MUỘN nhất:',
        mediaUrl: makeCoverSvg('#493342', '#72454e', '⏳', 'DÒNG THỜI GIAN', '#FFC679'),
        mediaAlt: 'Timeline công nghệ',
        reorderItems: ['Máy in Gutenberg', 'Bóng đèn sợi đốt', 'ARPANET (Tiền thân Internet)', 'Điện thoại thông minh iPhone'],
        funFact: 'Khoảng cách giữa phát minh máy in (1440) và iPhone (2007) là hơn 560 năm tiến hóa công nghệ thông tin!',
        timeLimitSeconds: 25,
      },
    ],
  },
  {
    id: 'quiz-english-ielts',
    pin: '550 812',
    authorName: 'Lê Thảo Vy',
    authorHandle: '@thaovy_eng',
    authorRole: 'teacher',
    rating: 4.9,
    ratingCount: 152,
    playCount: 2180,
    createdAt: '2026-12-08',
    updatedAt: '2026-12-13',
    tags: ['Tiếng Anh', 'Từ vựng', 'Giao tiếp'],
    isAiGenerated: false,
    settings: {
      title: 'Từ vựng Tiếng Anh Công sở & Phỏng vấn IT',
      description: 'Luyện nhanh các cụm từ tiếng Anh chuyên ngành phần mềm và giao tiếp hằng ngày trong dự án quốc tế.',
      category: 'languages',
      coverImage: makeCoverSvg('#352a59', '#6d5789', '💬', 'NGÔN NGỮ', '#FF94AB'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: false,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'e1'),
        id: 'eng-s1',
        question: 'Thuật ngữ "Technical Debt" trong phát triển phần mềm có nghĩa gần nhất là gì?',
        mediaUrl: makeCoverSvg('#352a59', '#715f81', '🧾', 'IT ENGLISH', '#ABFDD7'),
        mediaAlt: 'Technical Debt',
        correctAnswer: 'Chi phí bảo trì phát sinh do chọn giải pháp làm nhanh thay vì tối ưu',
        falseAnswers: [
          'Ngân sách mua bản quyền phần mềm',
          'Số lượng bug chưa được kiểm thử viên phát hiện',
          'Thời gian trễ của máy chủ API',
        ],
        funFact: 'Thuật ngữ Technical Debt do Ward Cunningham đặt ra năm 1992 để giải thích tầm quan trọng của việc refactor code.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('type-answer', 'e2'),
        id: 'eng-s2',
        question: 'Trong Git, viết tắt "PR" là đại diện cho cụm từ tiếng Anh nào? (2 từ)',
        mediaUrl: makeCoverSvg('#1c3c55', '#308490', '🔀', 'GIT WORKFLOW', '#6FEEFF'),
        mediaAlt: 'Git PR',
        acceptedAnswers: ['Pull Request', 'pull request'],
        funFact: 'Trên GitHub gọi là Pull Request (PR), còn trên GitLab gọi là Merge Request (MR).',
        timeLimitSeconds: 20,
      },
    ],
  },
  {
    id: 'quiz-solar-pinpoint',
    pin: '619 304',
    authorName: 'Trần Hoàng Nam',
    authorHandle: '@hoangnam_sci',
    authorRole: 'teacher',
    rating: 4.6,
    ratingCount: 47,
    playCount: 530,
    createdAt: '2026-12-11',
    updatedAt: '2026-12-11',
    tags: ['Khoa học', 'Thiên văn', 'Pinpoint'],
    isAiGenerated: true,
    settings: {
      title: 'Khám phá Vũ trụ & Hệ Mặt Trời',
      description: 'Thử sức với câu hỏi chấm điểm trực tiếp trên hình ảnh và trắc nghiệm thiên văn học thú vị.',
      category: 'science-nature',
      coverImage: makeCoverSvg('#151a36', '#47425d', '🪐', 'VŨ TRỤ · AI', '#6FEEFF'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('pinpoint', 'p1'),
        id: 'sci-s1',
        question: 'Hãy chấm điểm chính xác vào hành tinh có vành đai (Sao Thổ) ở chính giữa hình ảnh!',
        mediaUrl: makeCoverSvg('#151a36', '#3c3457', '🪐', 'CHẤM ĐIỂM', '#FFC679'),
        mediaAlt: 'Sao Thổ',
        pinpointTarget: { x: 50, y: 54 },
        funFact: 'Vành đai Sao Thổ chủ yếu được tạo thành từ hàng tỷ mảnh băng và đá vũ trụ phản chiếu ánh sáng Mặt Trời.',
        timeLimitSeconds: 20,
      },
      {
        ...createEmptySlide('buttons', 'p2'),
        id: 'sci-s2',
        question: 'Hành tinh nào nóng nhất trong Hệ Mặt Trời?',
        mediaUrl: makeCoverSvg('#4d2631', '#8b4135', '☀️', 'HỆ MẶT TRỜI', '#FFA7A0'),
        mediaAlt: 'Sao Kim',
        correctAnswer: 'Sao Kim (Venus)',
        falseAnswers: ['Sao Thủy (Mercury)', 'Sao Hỏa (Mars)', 'Sao Mộc (Jupiter)'],
        funFact: 'Dù Sao Thủy gần Mặt Trời hơn, Sao Kim có bầu khí quyển CO₂ siêu dày gây hiệu ứng nhà kính lên tới ~465°C!',
        timeLimitSeconds: 20,
      },
    ],
  },
  {
    id: 'quiz-art-trivia',
    pin: '802 415',
    authorName: 'Phạm Khánh Linh',
    authorHandle: '@khanhlinh_art',
    authorRole: 'student',
    rating: 4.8,
    ratingCount: 83,
    playCount: 890,
    createdAt: '2026-12-07',
    updatedAt: '2026-12-10',
    tags: ['Nghệ thuật', 'Đố vui', 'Văn hóa'],
    isAiGenerated: false,
    settings: {
      title: 'Đố vui Nghệ thuật, Điện ảnh & Âm nhạc',
      description: 'Thư giãn sau giờ học với các câu hỏi nhanh về hội họa kinh điển, phim hoạt hình và âm nhạc quốc tế.',
      category: 'entertainment',
      coverImage: makeCoverSvg('#542d4c', '#906791', '🎨', 'GIẢI TRÍ', '#FF94AB'),
      language: 'vi',
      visibility: 'public',
      shuffleAnswers: true,
      showLeaderboard: true,
      backgroundMusic: true,
    },
    slides: [
      {
        ...createEmptySlide('buttons', 'a1'),
        id: 'art-s1',
        question: 'Bức tranh nổi tiếng "Đêm đầy sao" (The Starry Night) là kiệt tác của danh họa nào?',
        mediaUrl: makeCoverSvg('#1b365d', '#3a6ea5', '🌌', 'HỘI HỌA', '#FFC679'),
        mediaAlt: 'The Starry Night',
        correctAnswer: 'Vincent van Gogh',
        falseAnswers: ['Claude Monet', 'Pablo Picasso', 'Leonardo da Vinci'],
        funFact: 'Van Gogh vẽ "Đêm đầy sao" vào tháng 6 năm 1889, miêu tả khung cảnh nhìn từ cửa sổ phòng ông tại Saint-Rémy-de-Provence.',
        timeLimitSeconds: 20,
      },
    ],
  },
]

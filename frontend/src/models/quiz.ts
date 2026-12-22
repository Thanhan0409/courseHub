export type QuizCategoryId =
  | 'all'
  | 'art-literature'
  | 'entertainment'
  | 'geography'
  | 'history'
  | 'languages'
  | 'science-nature'
  | 'sports'
  | 'trivia'

export type QuizSlideType =
  | 'buttons'
  | 'checkboxes'
  | 'reorder'
  | 'range'
  | 'location'
  | 'pinpoint'
  | 'type-answer'
  | 'info'

export type QuizVoiceOption =
  | 'vi-linh'
  | 'vi-minh'
  | 'en-charles'
  | 'off'

export type QuizVisibility = 'public' | 'unlisted' | 'private'

export type QuizLanguage = 'vi' | 'en' | 'auto'

export interface QuizCheckboxOption {
  id: string
  text: string
  isCorrect: boolean
}

export interface QuizPinPoint {
  x: number
  y: number
}

export interface QuizLocationTarget {
  label: string
  x: number
  y: number
}

export interface QuizSlide {
  id: string
  type: QuizSlideType
  question: string
  mediaUrl: string | null
  mediaAlt: string
  funFact: string
  funFactMediaUrl: string | null
  questionVoice: QuizVoiceOption
  answerVoice: QuizVoiceOption
  timeLimitSeconds: number
  // buttons (single correct answer + false answers)
  correctAnswer: string
  falseAnswers: string[]
  // checkboxes (multiple correct answers)
  checkboxOptions: QuizCheckboxOption[]
  // reorder (ordered items)
  reorderItems: string[]
  // range (scale)
  rangeCorrectValue: number | null
  rangeMin: number
  rangeMax: number
  rangeUnit: string
  rangeRequireExact: boolean
  // pinpoint (pin on image)
  pinpointTarget: QuizPinPoint | null
  // location (pin on map)
  locationTarget: QuizLocationTarget | null
  // type-answer (accepted text answers)
  acceptedAnswers: string[]
}

export interface QuizSettings {
  title: string
  description: string
  category: Exclude<QuizCategoryId, 'all'>
  coverImage: string
  language: QuizLanguage
  visibility: QuizVisibility
  shuffleAnswers: boolean
  showLeaderboard: boolean
  backgroundMusic: boolean
}

export interface QuizItem {
  id: string
  pin: string
  courseId?: number | null
  lessonId?: number | null
  courseTitle?: string
  lessonName?: string
  authorName: string
  authorHandle: string
  authorRole: 'teacher' | 'student'
  rating: number
  ratingCount: number
  playCount: number
  createdAt: string
  updatedAt: string
  tags: string[]
  isAiGenerated: boolean
  settings: QuizSettings
  slides: QuizSlide[]
}

export interface QuizLobbyPlayer {
  id: string
  name: string
  avatarEmoji: string
  avatarBg: string
  isHost: boolean
  isCurrentUser: boolean
  score: number
}

export interface QuizAnswerRecord {
  slideId: string
  slideIndex: number
  question: string
  slideType: QuizSlideType
  isCorrect: boolean
  pointsEarned: number
  responseTimeSeconds: number
  submittedSummary: string
  correctSummary: string
}

export interface QuizCategoryMeta {
  id: QuizCategoryId
  label: string
  accent: string
}

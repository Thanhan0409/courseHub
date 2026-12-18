export type LessonMediaKind = 'VIDEO' | 'DOCUMENT'
export type LessonResourceProvider = 'CLOUDINARY' | 'YOUTUBE' | 'EXTERNAL'
export type LessonPrimaryType = 'VIDEO' | 'DOCUMENT'

export interface LessonResource {
  id: number
  lessonId: number
  mediaKind: LessonMediaKind
  provider: LessonResourceProvider
  providerAssetId: string | null
  providerPublicId: string | null
  sourceUrl: string
  fileName: string
  fileFormat: string | null
  fileSizeBytes: number | null
}

export interface LessonResourceInput {
  id?: number
  mediaKind: LessonMediaKind
  provider: LessonResourceProvider
  providerAssetId?: string | null
  providerPublicId?: string | null
  sourceUrl: string
  fileName: string
  fileFormat?: string | null
  fileSizeBytes?: number | null
}

export interface Lesson {
  id: number
  chapterId: number
  lessonName: string
  displayOrder: number
  description: string
  objectives: string[]
  primaryType: LessonPrimaryType
  durationText: string
  isPreview: boolean
  resources: LessonResource[]
  createdAt: string
  updatedAt: string
}

export interface Chapter {
  id: number
  courseId: number
  chapterName: string
  displayOrder: number
  lessons: Lesson[]
  createdAt: string
  updatedAt: string
}

export interface ChapterFormInput {
  chapterName: string
}

export interface LessonFormInput {
  chapterId: number
  lessonName: string
  description: string
  objectives: string[]
  primaryType: LessonPrimaryType
  durationText: string
  isPreview: boolean
  videoResource: LessonResourceInput | null
  documentResources: LessonResourceInput[]
}

export interface CourseChapterStats {
  chapterCount: number
  lessonCount: number
  videoCount: number
  documentCount: number
  previewCount: number
}

export interface LocatedLesson {
  chapter: Chapter
  lesson: Lesson
  chapterIndex: number
  lessonIndex: number
  globalOrder: number
}

export type LessonMediaKindDto = 'VIDEO' | 'DOCUMENT'
export type LessonResourceProviderDto = 'CLOUDINARY' | 'YOUTUBE' | 'EXTERNAL'
export type CloudinaryUploadPurposeDto = 'LESSON_VIDEO' | 'LESSON_DOCUMENT' | 'COURSE_THUMBNAIL'

export interface ChapterRequestDto {
  chapterName: string
}

export interface ReorderChaptersRequestDto {
  orderedChapterIds: number[]
}

export interface LessonResourceRequestDto {
  mediaKind: LessonMediaKindDto
  provider: LessonResourceProviderDto
  providerAssetId?: string | null
  providerPublicId?: string | null
  sourceUrl: string
  fileName: string
  fileFormat?: string | null
  fileSizeBytes?: number | null
}

export interface LessonRequestDto {
  chapterId?: number
  lessonName: string
  description: string | null
  isPreview: boolean
  resources: LessonResourceRequestDto[]
}

export interface ReorderLessonRequestDto {
  targetChapterId: number
  targetIndex: number
}

export interface LessonResourceResponseDto {
  id: number
  lessonId: number
  mediaKind: LessonMediaKindDto
  provider: LessonResourceProviderDto
  providerAssetId: string | null
  providerPublicId: string | null
  sourceUrl: string
  fileName: string
  fileFormat: string | null
  fileSizeBytes: number | null
}

export interface LessonResponseDto {
  id: number
  chapterId: number
  lessonName: string
  displayOrder: number
  description: string | null
  isPreview: boolean
  resources: LessonResourceResponseDto[]
  createdAt: string
  updatedAt: string
}

export interface ChapterResponseDto {
  id: number
  courseId: number
  chapterName: string
  displayOrder: number
  lessons: LessonResponseDto[]
  createdAt: string
  updatedAt: string
}

export interface CourseChaptersStatsDto {
  chapterCount: number
  lessonCount: number
  videoCount: number
  documentCount: number
  previewCount: number
}

export interface CourseChaptersResponseDto {
  courseId: number
  stats: CourseChaptersStatsDto
  chapters: ChapterResponseDto[]
}

export interface CloudinaryUploadSignatureRequestDto {
  purpose: CloudinaryUploadPurposeDto
}

export interface CloudinaryUploadSignatureResponseDto {
  cloudName: string
  apiKey: string
  timestamp: number
  folder: string
  resourceType: string
  signature: string
  uploadUrl: string
  maxFileSizeBytes: number
}

export interface CloudinaryDirectUploadResponseDto {
  asset_id?: string
  public_id: string
  secure_url?: string
  url?: string
  format?: string
  bytes?: number
  original_filename?: string
  resource_type?: string
  error?: {
    message?: string
  }
}

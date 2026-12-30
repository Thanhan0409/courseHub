export type CourseStatusDto = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'HIDDEN'
export type CourseSortDto = 'updated_desc' | 'updated_asc' | 'name_asc'
export type ThumbnailProviderDto = 'CLOUDINARY' | 'EXTERNAL'

export interface CategoryResponseDto {
  id: number
  name: string
  description: string | null
}

export interface ThumbnailRequestDto {
  provider: ThumbnailProviderDto
  sourceUrl: string
  providerAssetId?: string | null
  providerPublicId?: string | null
  fileFormat?: string | null
  fileSizeBytes?: number | null
}

export interface ThumbnailResponseDto {
  provider: ThumbnailProviderDto
  sourceUrl: string
  providerAssetId: string | null
  providerPublicId: string | null
  fileFormat: string | null
  fileSizeBytes: number | null
}

export interface CourseReviewResponseDto {
  id: number
  reviewStatus: string
  reviewNote: string | null
  submittedAt: string | null
  reviewedAt: string | null
}

export interface CourseRequestDto {
  courseName: string
  description: string | null
  price: number
  categoryIds: number[]
  thumbnail: ThumbnailRequestDto | null
}

export interface CourseResponseDto {
  id: number
  courseName: string
  description: string | null
  price: number
  status: CourseStatusDto
  teacherId: number
  createdDate: string
  updatedDate: string
  lessonCount: number
  categories: CategoryResponseDto[]
  thumbnail: ThumbnailResponseDto | null
  latestReview: CourseReviewResponseDto | null
}

export interface TeacherCourseSummaryDto {
  total: number
  draft: number
  pending: number
  published: number
  rejected: number
  hidden: number
}

export interface TeacherCoursePageDto {
  items: CourseResponseDto[]
  page: number
  size: number
  totalItems: number
  totalPages: number
  summary: TeacherCourseSummaryDto
}

export type CourseStatus = 'Đã xuất bản' | 'Chờ duyệt' | 'Bản nháp' | 'Bị từ chối' | 'Đã ẩn'
export type CourseStatusCode = 'DRAFT' | 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'HIDDEN'

export type CourseStatusFilter = CourseStatus | 'Tất cả trạng thái'
export type CourseSort = 'Mới cập nhật' | 'Cũ nhất' | 'Tên A–Z'
export type CourseAccent = 'art' | 'code' | 'brand' | 'time' | 'photo' | 'content'

export interface CourseCategory {
  id: number
  name: string
  description: string | null
}

export interface CourseThumbnail {
  provider: 'CLOUDINARY' | 'EXTERNAL'
  sourceUrl: string
  providerAssetId: string | null
  providerPublicId: string | null
  fileFormat: string | null
  fileSizeBytes: number | null
}

export interface CourseReview {
  id: number
  reviewStatus: string
  reviewNote: string | null
  submittedAt: string | null
  reviewedAt: string | null
}

export interface Course {
  id: number
  title: string
  description: string
  category: string
  categories: CourseCategory[]
  categoryIds: number[]
  price: number
  students: number
  status: CourseStatus
  statusCode: CourseStatusCode
  teacherId: number
  createdAt: string
  updatedAt: string
  accent: CourseAccent
  thumbnail: CourseThumbnail | null
  latestReview: CourseReview | null
  review?: string
}

export interface CourseSummary {
  total: number
  draft: number
  pending: number
  published: number
  rejected: number
  hidden: number
}

export interface TeacherCoursePage {
  items: Course[]
  page: number
  size: number
  totalItems: number
  totalPages: number
  summary: CourseSummary
}

export interface CourseFormInput {
  title: string
  description: string
  price: number
  categoryIds: number[]
  thumbnailUrl: string
}

export interface CourseLesson {
  id: number
  title: string
  type: 'Video' | 'Tài liệu' | 'Quiz'
  duration?: string
  preview?: boolean
}

export interface CourseSection {
  id: number
  title: string
  lessons: CourseLesson[]
}

export interface EnrolledStudent {
  id: number
  name: string
  email: string
  enrolledAt: string
  progress: number
  access: 'Đang học' | 'Hoàn thành' | 'Chưa bắt đầu'
}

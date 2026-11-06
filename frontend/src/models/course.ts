export type CourseStatus = 'Đã xuất bản' | 'Chờ duyệt' | 'Bản nháp' | 'Bị từ chối' | 'Đã ẩn'

export type CourseStatusFilter = CourseStatus | 'Tất cả trạng thái'
export type CourseSort = 'Mới cập nhật' | 'Cũ nhất' | 'Tên A–Z'

export interface Course {
  id: number
  title: string
  category: string
  price: number
  students: number
  status: CourseStatus
  updatedAt: string
  accent: 'art' | 'code' | 'brand' | 'time' | 'photo' | 'content'
  review?: string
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

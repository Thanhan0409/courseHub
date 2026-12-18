import type {
  CategoryResponseDto,
  CourseRequestDto,
  CourseResponseDto,
  CourseSortDto,
  CourseStatusDto,
  TeacherCoursePageDto,
} from '../dtos/course.dto'
import { requestJson } from './httpClient'

export interface ListTeacherCoursesParams {
  q?: string
  status?: CourseStatusDto
  sort?: CourseSortDto
  page?: number
  size?: number
}

export const courseApi = {
  listCategories() {
    return requestJson<CategoryResponseDto[]>('/api/courses/categories', { method: 'GET' })
  },

  listTeacherCourses(params: ListTeacherCoursesParams, accessToken: string) {
    const searchParams = new URLSearchParams()
    if (params.q?.trim()) searchParams.set('q', params.q.trim())
    if (params.status) searchParams.set('status', params.status)
    if (params.sort) searchParams.set('sort', params.sort)
    if (params.page !== undefined) searchParams.set('page', String(params.page))
    if (params.size !== undefined) searchParams.set('size', String(params.size))

    const queryString = searchParams.toString()
    const path = queryString ? `/api/courses/teacher?${queryString}` : '/api/courses/teacher'
    return requestJson<TeacherCoursePageDto>(path, { method: 'GET', accessToken })
  },

  getTeacherCourse(courseId: number, accessToken: string) {
    return requestJson<CourseResponseDto>(`/api/courses/teacher/${courseId}`, {
      method: 'GET',
      accessToken,
    })
  },

  createTeacherCourse(request: CourseRequestDto, accessToken: string) {
    return requestJson<CourseResponseDto>('/api/courses/teacher', {
      method: 'POST',
      body: request,
      accessToken,
    })
  },

  updateTeacherCourse(courseId: number, request: CourseRequestDto, accessToken: string) {
    return requestJson<CourseResponseDto>(`/api/courses/teacher/${courseId}`, {
      method: 'PUT',
      body: request,
      accessToken,
    })
  },

  deleteTeacherCourse(courseId: number, accessToken: string) {
    return requestJson<void>(`/api/courses/teacher/${courseId}`, {
      method: 'DELETE',
      accessToken,
    })
  },

  submitTeacherCourse(courseId: number, accessToken: string) {
    return requestJson<CourseResponseDto>(`/api/courses/teacher/${courseId}/submit`, {
      method: 'POST',
      accessToken,
    })
  },

  hideTeacherCourse(courseId: number, accessToken: string) {
    return requestJson<CourseResponseDto>(`/api/courses/teacher/${courseId}/hide`, {
      method: 'POST',
      accessToken,
    })
  },

  unhideTeacherCourse(courseId: number, accessToken: string) {
    return requestJson<CourseResponseDto>(`/api/courses/teacher/${courseId}/unhide`, {
      method: 'POST',
      accessToken,
    })
  },
}

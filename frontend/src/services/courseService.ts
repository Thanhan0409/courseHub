import { courseApi } from '../api/courseApi'
import {
  toCategory,
  toCourse,
  toCourseRequestDto,
  toCourseSortDto,
  toCourseStatusDto,
  toTeacherCoursePage,
} from '../mappers/courseMapper'
import type {
  Course,
  CourseCategory,
  CourseFormInput,
  CourseSort,
  CourseStatusFilter,
  TeacherCoursePage,
} from '../models/course'

export interface TeacherCourseListQuery {
  query: string
  status: CourseStatusFilter
  sort: CourseSort
  page: number
  pageSize: number
}

export const courseService = {
  async listCategories(): Promise<CourseCategory[]> {
    const response = await courseApi.listCategories()
    return response.map(toCategory)
  },

  async listTeacherCourses(
    filters: TeacherCourseListQuery,
    accessToken: string,
  ): Promise<TeacherCoursePage> {
    const response = await courseApi.listTeacherCourses(
      {
        q: filters.query,
        status: toCourseStatusDto(filters.status),
        sort: toCourseSortDto(filters.sort),
        page: Math.max(0, filters.page - 1),
        size: filters.pageSize,
      },
      accessToken,
    )
    return toTeacherCoursePage(response)
  },

  async getTeacherCourse(courseId: number, accessToken: string): Promise<Course> {
    const response = await courseApi.getTeacherCourse(courseId, accessToken)
    return toCourse(response)
  },

  async createTeacherCourse(input: CourseFormInput, accessToken: string): Promise<Course> {
    const response = await courseApi.createTeacherCourse(toCourseRequestDto(input), accessToken)
    return toCourse(response)
  },

  async updateTeacherCourse(
    courseId: number,
    input: CourseFormInput,
    accessToken: string,
  ): Promise<Course> {
    const response = await courseApi.updateTeacherCourse(
      courseId,
      toCourseRequestDto(input),
      accessToken,
    )
    return toCourse(response)
  },

  async deleteTeacherCourse(courseId: number, accessToken: string): Promise<void> {
    await courseApi.deleteTeacherCourse(courseId, accessToken)
  },

  async submitTeacherCourse(courseId: number, accessToken: string): Promise<Course> {
    const response = await courseApi.submitTeacherCourse(courseId, accessToken)
    return toCourse(response)
  },

  async hideTeacherCourse(courseId: number, accessToken: string): Promise<Course> {
    const response = await courseApi.hideTeacherCourse(courseId, accessToken)
    return toCourse(response)
  },

  async unhideTeacherCourse(courseId: number, accessToken: string): Promise<Course> {
    const response = await courseApi.unhideTeacherCourse(courseId, accessToken)
    return toCourse(response)
  },
}

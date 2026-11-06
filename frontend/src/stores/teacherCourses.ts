import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import { mockTeacherCourses } from '../data/mock-teacher-courses'
import type { Course, CourseSort, CourseStatusFilter } from '../models/course'

export const useTeacherCoursesStore = defineStore('teacher-courses', () => {
  const query = ref('')
  const status = ref<CourseStatusFilter>('Tất cả trạng thái')
  const sort = ref<CourseSort>('Mới cập nhật')
  const pageSize = ref(5)
  const page = ref(1)
  const openMenuId = ref<number | null>(null)
  const courses = ref<Course[]>(mockTeacherCourses.map(course => ({ ...course })))

  const filtered = computed(() => {
    const normalizedQuery = query.value.trim().toLocaleLowerCase('vi')
    const result = courses.value.filter((course) => {
      const matchesStatus = status.value === 'Tất cả trạng thái' || course.status === status.value
      const matchesQuery = `${course.title} ${course.category}`.toLocaleLowerCase('vi').includes(normalizedQuery)
      return matchesStatus && matchesQuery
    })

    return result.sort((first, second) => {
      if (sort.value === 'Tên A–Z') return first.title.localeCompare(second.title, 'vi')
      const dateDifference = Date.parse(first.updatedAt) - Date.parse(second.updatedAt)
      return sort.value === 'Cũ nhất' ? dateDifference : -dateDifference
    })
  })

  const totalPages = computed(() => Math.max(1, Math.ceil(filtered.value.length / pageSize.value)))
  const visible = computed(() => filtered.value.slice((page.value - 1) * pageSize.value, page.value * pageSize.value))
  const summary = computed(() => ({
    total: courses.value.length,
    published: courses.value.filter(course => course.status === 'Đã xuất bản').length,
    pending: courses.value.filter(course => course.status === 'Chờ duyệt').length,
    students: courses.value.reduce((sum, course) => sum + course.students, 0),
  }))

  function resetPage() {
    page.value = 1
  }

  function resetFilters() {
    query.value = ''
    status.value = 'Tất cả trạng thái'
    sort.value = 'Mới cập nhật'
    resetPage()
  }

  function submitForReview(courseId: number) {
    const course = courses.value.find(item => item.id === courseId)
    if (!course || (course.status !== 'Bản nháp' && course.status !== 'Bị từ chối')) return
    course.status = 'Chờ duyệt'
    course.review = undefined
    course.updatedAt = new Date().toISOString().slice(0, 10)
    openMenuId.value = null
  }

  function hideCourse(courseId: number) {
    const course = courses.value.find(item => item.id === courseId)
    if (!course || course.status !== 'Đã xuất bản') return
    course.status = 'Đã ẩn'
    course.updatedAt = new Date().toISOString().slice(0, 10)
    openMenuId.value = null
  }

  function getCourse(courseId: number) {
    return courses.value.find(course => course.id === courseId)
  }

  return {
    query,
    status,
    sort,
    pageSize,
    page,
    openMenuId,
    courses,
    filtered,
    totalPages,
    visible,
    summary,
    resetPage,
    resetFilters,
    submitForReview,
    hideCourse,
    getCourse,
  }
})

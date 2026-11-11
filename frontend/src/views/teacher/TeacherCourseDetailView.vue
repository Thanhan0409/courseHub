<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { BarChart3, BookOpen, Check, ChevronLeft, ChevronRight, CircleHelp, FileText, Menu, MoreHorizontal, Plus, Search, Users, Video, XCircle } from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import CourseStatusBadge from '../../components/teacher/courses/CourseStatusBadge.vue'
import CoursePagination from '../../components/teacher/courses/CoursePagination.vue'
import { useTeacherCoursesStore } from '../../stores/teacherCourses'
import type { CourseSection, EnrolledStudent } from '../../models/course'
import '../../styles/teacher-courses.css'
import '../../styles/teacher-course-detail.css'

const route = useRoute()
const router = useRouter()
const openLessonMenuId = ref<number | null>(null)
const store = useTeacherCoursesStore()
const sidebarOpen = ref(false)
const activeTab = ref<'overview' | 'content' | 'students'>('overview')
const openSectionIds = ref<number[]>([1])
const dialog = ref<'edit' | 'review' | null>(null)
const studentQuery = ref('')
const studentPage = ref(1)
const pageSize = ref(5)
const courseId = computed(() => Number(route.params.courseId))
const course = computed(() => store.getCourse(courseId.value))

const sections = ref<CourseSection[]>([
  {
    id: 1, title: 'Chương 1 · Nền tảng và tư duy thiết kế', lessons: [
      { id: 1, title: 'Chào mừng đến với khóa học', type: 'Video', duration: '06:20', preview: true },
      { id: 2, title: 'Quy trình thiết kế sản phẩm', type: 'Video', duration: '18:45' },
      { id: 3, title: 'Tài liệu khởi động', type: 'Tài liệu' },
    ]
  },
  {
    id: 2, title: 'Chương 2 · Nghiên cứu và khám phá', lessons: [
      { id: 4, title: 'Lập kế hoạch nghiên cứu người dùng', type: 'Video', duration: '22:10' },
      { id: 5, title: 'Tổng hợp insight', type: 'Video', duration: '15:35' },
      { id: 6, title: 'Kiểm tra kiến thức chương 2', type: 'Quiz' },
    ]
  },
  {
    id: 3, title: 'Chương 3 · Xây dựng và kiểm thử giải pháp', lessons: [
      { id: 7, title: 'Tạo prototype có thể kiểm thử', type: 'Video', duration: '26:40' },
      { id: 8, title: 'Checklist bàn giao thiết kế', type: 'Tài liệu' },
    ]
  },
])

const students = ref<EnrolledStudent[]>([
  { id: 1, name: 'Nguyễn Minh Anh', email: 'minhanh@example.com', enrolledAt: '2026-10-29', progress: 82, access: 'Đang học' },
  { id: 2, name: 'Trần Gia Bảo', email: 'giabao@example.com', enrolledAt: '2026-10-27', progress: 100, access: 'Hoàn thành' },
  { id: 3, name: 'Lê Hoàng Yến', email: 'hoangyen@example.com', enrolledAt: '2026-10-24', progress: 46, access: 'Đang học' },
  { id: 4, name: 'Phạm Quốc Huy', email: 'quochuy@example.com', enrolledAt: '2026-10-21', progress: 0, access: 'Chưa bắt đầu' },
  { id: 5, name: 'Võ Khánh Linh', email: 'khanhlinh@example.com', enrolledAt: '2026-10-18', progress: 64, access: 'Đang học' },
  { id: 6, name: 'Đỗ Thanh Tùng', email: 'thanhtung@example.com', enrolledAt: '2026-10-16', progress: 100, access: 'Hoàn thành' },
  { id: 7, name: 'Bùi Ngọc Hà', email: 'ngocha@example.com', enrolledAt: '2026-10-13', progress: 18, access: 'Đang học' },
  { id: 8, name: 'Dương Đức Anh', email: 'ducanh@example.com', enrolledAt: '2026-10-10', progress: 0, access: 'Chưa bắt đầu' },
])

const filteredStudents = computed(() => students.value.filter(student => `${student.name} ${student.email}`.toLocaleLowerCase('vi').includes(studentQuery.value.trim().toLocaleLowerCase('vi'))))
const totalStudentPages = computed(() => Math.max(1, Math.ceil(filteredStudents.value.length / pageSize.value)))
const visibleStudents = computed(() => filteredStudents.value.slice((studentPage.value - 1) * pageSize.value, studentPage.value * pageSize.value))
const grossRevenue = computed(() => (course.value?.price ?? 0) * (course.value?.students ?? 0))
const totalLessons = computed(() =>
  sections.value.reduce((sum, section) => sum + section.lessons.length, 0),
)

watch(studentQuery, () => { studentPage.value = 1 })

const formatVnd = (value: number) => value === 0 ? 'Miễn phí' : `${value.toLocaleString('vi-VN')} ₫`
const formatDate = (value: string) => new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' }).format(new Date(`${value}T00:00:00`))
const lessonIcon = (type: string) => type === 'Video' ? Video : type === 'Tài liệu' ? FileText : CircleHelp

function submitForReview() {
  if (course.value) store.submitForReview(course.value.id)
  dialog.value = null
}

function updatePageSize(value: number) {
  pageSize.value = value
  studentPage.value = 1
}

function updateOpenSections(sectionId: number, event: Event) {
  const isOpen = (event.currentTarget as HTMLDetailsElement).open
  const openSections = new Set(openSectionIds.value)
  if (isOpen) openSections.add(sectionId)
  else openSections.delete(sectionId)
  openSectionIds.value = [...openSections]
}

function setActiveTab(tab: 'overview' | 'content' | 'students') {
  activeTab.value = tab
}

function viewLesson(lessonId: number) {
  openLessonMenuId.value = null
  router.push({ name: 'teacher-lesson-detail-preview', params: { courseId: courseId.value, lessonId } })
}

function toggleLessonMenu(lessonId: number) {
  openLessonMenuId.value = openLessonMenuId.value === lessonId ? null : lessonId
}

function deleteLesson(lessonId: number) {
  const section = sections.value.find(sec => sec.lessons.some(lesson => lesson.id === lessonId))
  const lessonIndex = section?.lessons.findIndex(lesson => lesson.id === lessonId)
  if (!section || lessonIndex === undefined || lessonIndex < 0) return

  const lesson = section.lessons[lessonIndex]
  if (!window.confirm(`Xóa bài học "${lesson.title}"?`)) return

  section.lessons.splice(lessonIndex, 1)
  openLessonMenuId.value = null
}
</script>

<template>
  <div class="teacher-shell">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <div v-if="course" class="detail-wrap">
        <div class="detail-breadcrumb"><button class="detail-mobile-menu d-lg-none" aria-label="Mở menu"
            @click="sidebarOpen = true">
            <Menu :size="19" />
          </button>
          <RouterLink :to="{ name: 'teacher-courses-preview' }">
            <ChevronLeft :size="15" /> Quay lại danh sách
          </RouterLink><span>Khóa học / {{ course.title }}</span>
        </div>
        <div class="detail-header">
          <div>
            <div class="eyebrow">Chi tiết khóa học</div>
            <div class="title-line">
              <h1>{{ course.title }}</h1>
              <CourseStatusBadge :status="course.status" />
            </div>
            <p class="course-subtitle">{{ course.category }} <span>·</span> Cập nhật lần cuối {{
              formatDate(course.updatedAt) }}</p>
          </div>
          <div class="header-actions"><button class="btn btn-outline-brand" @click="dialog = 'edit'">
              <BookOpen :size="16" /> Chỉnh sửa khóa học
            </button><button v-if="course.status === 'Bản nháp' || course.status === 'Bị từ chối'" class="btn btn-brand"
              @click="dialog = 'review'">
              <Check :size="16" /> Gửi duyệt
            </button></div>
        </div>

        <section v-if="course.status === 'Bị từ chối' && course.review" class="rejection-callout">
          <div class="callout-icon">
            <XCircle :size="19" />
          </div>
          <div><strong>Khóa học cần được chỉnh sửa</strong>
            <p>{{ course.review }}</p>
          </div><button class="callout-link" @click="dialog = 'edit'">Chỉnh sửa ngay
            <ChevronRight :size="15" />
          </button>
        </section>
        <section class="course-hero-card">
          <div class="hero-thumb" :class="`hero-${course.accent}`">
            <div class="thumb-grid">
              <BookOpen :size="38" /><span>PRODUCT<br />DESIGN</span>
            </div>
          </div>
          <div class="hero-copy"><span class="section-kicker">Tổng quan khóa học</span>
            <h2>{{ course.title }}</h2>
            <p>Nắm vững quy trình thiết kế sản phẩm số từ nghiên cứu, định hình ý tưởng đến xây dựng trải nghiệm người
              dùng hoàn chỉnh.</p>
            <div class="hero-meta">
              <div><span>Giá khóa học</span><strong>{{ formatVnd(course.price) }}</strong></div>
              <div><span>Học viên</span><strong>{{ course.students.toLocaleString('vi-VN') }}</strong></div>
              <div><span>Thời lượng</span><strong>{{ sections.length }} chương · {{ totalLessons }} bài</strong></div>
            </div>
          </div>
        </section>

        <nav class="detail-tabs" aria-label="Nội dung chi tiết khóa học" role="tablist"><button type="button" role="tab"
            :aria-selected="activeTab === 'overview'" :class="{ active: activeTab === 'overview' }"
            @click="setActiveTab('overview')">Tổng quan</button><button type="button" role="tab"
            :aria-selected="activeTab === 'content'" :class="{ active: activeTab === 'content' }"
            @click="setActiveTab('content')">Nội dung khóa học</button><button type="button" role="tab"
            :aria-selected="activeTab === 'students'" :class="{ active: activeTab === 'students' }"
            @click="setActiveTab('students')">Học viên <span>{{ course.students.toLocaleString('vi-VN')
            }}</span></button></nav>

        <section v-if="activeTab === 'overview'" class="tab-panel overview-panel">
          <article class="content-card">
            <div class="card-heading">
              <div><span class="section-kicker">Về khóa học</span>
                <h2>Mô tả và mục tiêu học tập</h2>
              </div>
              <FileText :size="20" />
            </div>
            <p>Nắm vững quy trình thiết kế sản phẩm số từ nghiên cứu, định hình ý tưởng đến xây dựng trải nghiệm người
              dùng hoàn chỉnh. Khóa học giúp bạn xây dựng nền tảng vững chắc để tự tin tham gia vào các dự án thực tế và
              phối hợp hiệu quả cùng đội ngũ sản phẩm.</p>
            <h3>Sau khóa học, bạn có thể</h3>
            <ul class="objective-list">
              <li>
                <Check :size="16" /> Hiểu rõ quy trình thiết kế sản phẩm số đầu-cuối.
              </li>
              <li>
                <Check :size="16" /> Tự tin nghiên cứu và phân tích nhu cầu người dùng.
              </li>
              <li>
                <Check :size="16" /> Xây dựng wireframe, prototype và trình bày giải pháp.
              </li>
            </ul>
          </article>
          <article class="stats-card">
            <div class="card-heading">
              <div><span class="section-kicker">Hiệu quả khóa học</span>
                <h2>Số liệu tổng quan</h2>
              </div>
              <BarChart3 :size="20" />
            </div>
            <div class="metric-grid">
              <div><strong>{{ sections.length }}</strong><span>Chương học</span></div>
              <div><strong>{{ totalLessons }}</strong><span>Bài học</span></div>
              <div><strong>{{ course.students.toLocaleString('vi-VN') }}</strong><span>Học viên ghi danh</span></div>
              <div><strong>{{ formatVnd(grossRevenue) }}</strong><span>Doanh thu gộp</span></div>
            </div>
            <p class="metric-note">Doanh thu gộp là số liệu demo, chưa bao gồm các khoản khấu trừ.</p>
          </article>
        </section>

        <section v-else-if="activeTab === 'content'" class="content-panel tab-panel">
          <div class="panel-toolbar">
            <div><span class="section-kicker">Lộ trình học tập</span>
              <h2>Nội dung khóa học</h2>
              <p>{{ sections.length }} chương · {{ totalLessons }} bài học</p>
            </div><button class="btn btn-outline-brand" @click="dialog = 'edit'">
              <BookOpen :size="16" /> Chỉnh sửa nội dung
            </button>
          </div>
          <div class="outline-static">
            <details v-for="(section, index) in sections" :key="section.id" :open="openSectionIds.includes(section.id)"
              @toggle="updateOpenSections(section.id, $event)">
              <summary><span class="section-number">{{ String(index + 1).padStart(2, '0') }}</span><span
                  class="accordion-title"><strong>{{ section.title }}</strong><small>{{ section.lessons.length }} bài
                    học</small></span></summary>
              <div class="lesson-list">
                <div v-for="(lesson, lessonIndex) in section.lessons" :key="lesson.id" class="lesson-row"><span class="lesson-order">{{String(sections.slice(0,
                    index).reduce((sum, item) => sum +
                      item.lessons.length, 0) + lessonIndex + 1).padStart(2, '0') }}</span>
                  <button type="button" class="lesson-open-target" @click.stop="viewLesson(lesson.id)"
                    :aria-label="`Mở bài học ${lesson.title}`">
                    <span class="lesson-icon">
                      <component :is="lessonIcon(lesson.type)" :size="16" />
                    </span>
                    <span class="lesson-name"><strong>{{ lesson.title }}</strong><span>{{ lesson.type }}<template
                          v-if="lesson.duration"> · {{ lesson.duration }}</template></span>
                    </span>
                  </button>

                  <div class="lesson-actions-menu" @click.stop>
                    <button type="button" class="icon-button" aria-label="Tùy chọn bài học"
                      :aria-expanded="openLessonMenuId === lesson.id" @click="toggleLessonMenu(lesson.id)">
                      <MoreHorizontal :size="17" />
                    </button>

                    <div v-if="openLessonMenuId === lesson.id" class="lesson-menu">
                      <button type="button" @click="viewLesson(lesson.id)">
                        Xem bài học
                      </button>
                      <button type="button" class="delete-action" @click="deleteLesson(lesson.id)">
                        Xóa bài học
                      </button>
                    </div>
                  </div>
                </div>
              </div>
            </details>
          </div>
        </section>

        <section v-else class="learners-panel tab-panel">
          <div class="panel-toolbar">
            <div><span class="section-kicker">Danh sách học viên</span>
              <h2>Học viên đã đăng ký</h2>
              <p>Theo dõi tiến độ học tập của {{ course.students.toLocaleString('vi-VN') }} học viên.</p>
            </div><label class="learner-search">
              <Search :size="16" /><input v-model="studentQuery" placeholder="Tìm theo tên hoặc email"
                aria-label="Tìm học viên" />
            </label>
          </div>
          <div v-if="visibleStudents.length" class="learner-table-wrap">
            <table class="learner-table">
              <thead>
                <tr>
                  <th>Học viên</th>
                  <th>Ngày đăng ký</th>
                  <th>Tiến độ</th>
                  <th>Trạng thái truy cập</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="student in visibleStudents" :key="student.id">
                  <td>
                    <div class="learner-cell">
                      <div class="learner-avatar">{{student.name.split(' ').map(part => part[0]).slice(-2).join('')}}
                      </div>
                      <div><strong>{{ student.name }}</strong><span>{{ student.email }}</span></div>
                    </div>
                  </td>
                  <td>{{ formatDate(student.enrolledAt) }}</td>
                  <td>
                    <div class="progress-cell">
                      <div class="progress">
                        <div class="progress-bar" :style="{ width: `${student.progress}%` }" />
                      </div><span>{{ student.progress }}%</span>
                    </div>
                  </td>
                  <td><span class="access-badge" :class="{ complete: student.access === 'Hoàn thành' }"><i />{{
                    student.access
                      === 'Hoàn thành' ? 'Đã hoàn thành' : student.access === 'Đang học' ? 'Đang hoạt động' : 'Chưa bắt đầu'
                      }}</span></td>
                </tr>
              </tbody>
            </table>
          </div>
          <div v-else class="empty-learners">
            <Users :size="25" />
            <h3>Không tìm thấy học viên</h3>
            <p>Thử tìm theo tên hoặc email khác.</p>
          </div>
          <CoursePagination v-if="filteredStudents.length" :page="studentPage" :page-size="pageSize"
            :total="filteredStudents.length" :total-pages="totalStudentPages" item-label="học viên"
            @update:page="studentPage = $event" @update:page-size="updatePageSize" />
        </section>
      </div>

      <div v-else class="detail-wrap">
        <div class="detail-not-found">
          <h1>Không tìm thấy khóa học</h1>
          <p>Khóa học này không nằm trong dữ liệu demo hiện tại.</p>
          <RouterLink :to="{ name: 'teacher-courses-preview' }" class="btn btn-brand">Quay lại danh sách</RouterLink>
        </div>
      </div>
    </main>

    <div v-if="dialog" class="dialog-backdrop" role="presentation" @mousedown.self="dialog = null">
      <div class="dialog-card" role="dialog" aria-modal="true" aria-labelledby="detail-dialog-title">
        <div class="dialog-icon">
          <component :is="dialog === 'review' ? Plus : BookOpen" :size="20" />
        </div>
        <h2 id="detail-dialog-title">{{ dialog === 'review' ? 'Gửi khóa học để kiểm duyệt?' : 'Chỉnh sửa khóa học' }}
        </h2>
        <p>{{ dialog === 'review' ? 'Admin sẽ xem xét nội dung trước khi khóa học được công khai.' : 'Biểu mẫu chỉnh sửa sẽ được bổ sung.Bạn có thể xem cấu trúc và thông tin khóa học trong bản preview này.' }}</p>
        <div class="dialog-actions"><button class="btn btn-outline-brand" @click="dialog = null">{{ dialog === 'review'
          ?
          'Hủy' : 'Đóng' }}</button><button v-if="dialog === 'review'" class="btn btn-brand"
            @click="submitForReview">Gửi
            duyệt</button></div>
      </div>
    </div>
  </div>
</template>

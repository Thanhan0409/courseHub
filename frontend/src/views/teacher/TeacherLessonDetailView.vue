<script setup lang="ts">
import { computed, ref } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import {
  BookOpen, Check, ChevronDown, ChevronLeft, CircleHelp, Clock3, Download,
  FileText, Menu, MessageCircle, Pause, Pencil, Play, Plus, Send, Trash2, Video, X,
} from 'lucide-vue-next'
import TeacherSidebar from '../../components/teacher/TeacherSidebar.vue'
import '../../styles/teacher-courses.css'

type LessonType = 'Video' | 'Tài liệu' | 'Quiz'
type OutlineItem = { id: number; title: string; type: LessonType; duration?: string; current?: boolean }
type CommentReply = { name: string; initials: string; time: string; text: string }
type LessonComment = { id: number; name: string; initials: string; time: string; text: string; reply?: CommentReply }
type QuizQuestion = { prompt: string; options: string[]; answer: number }

const route = useRoute()
const sidebarOpen = ref(false)
const playing = ref(false)
const dialog = ref<'edit' | 'quiz' | null>(null)
const replyTarget = ref<number | null>(null)
const replyDraft = ref('')
const quizCreated = ref(false)
const quizTitle = ref('Kiểm tra quy trình thiết kế')
const quizDuration = ref(10)
const quizQuestions = ref<QuizQuestion[]>([
  { prompt: 'Bước đầu tiên trong quy trình thiết kế sản phẩm là gì?', options: ['Nghiên cứu người dùng', 'Bàn giao thiết kế', 'Viết nội dung quảng cáo', 'Đo lường doanh thu'], answer: 0 },
])

const course = { id: Number(route.params.courseId) || 1, title: 'Thiết kế sản phẩm số từ A đến Z' }
const lesson = ref({
  id: Number(route.params.lessonId) || 2,
  title: 'Quy trình thiết kế sản phẩm số',
  description: 'Khám phá quy trình 5 bước để biến một ý tưởng thành sản phẩm số hữu ích, dễ dùng và có tác động.',
  objectives: [
    'Hiểu được các giai đoạn chính trong quy trình thiết kế sản phẩm số.',
    'Biết cách phối hợp giữa nghiên cứu, chiến lược và thiết kế.',
    'Áp dụng framework vào một bài toán sản phẩm thực tế.',
  ],
  duration: '18:20',
})
const editForm = ref({ title: lesson.value.title, description: lesson.value.description, objectives: lesson.value.objectives.join('\n') })

const sections = ref<Array<{ id: number; title: string; open: boolean; items: OutlineItem[] }>>([
  { id: 1, title: 'Nền tảng tư duy thiết kế', open: true, items: [
    { id: 1, title: 'Tư duy sản phẩm là gì?', type: 'Video' as LessonType, duration: '12:45' },
    { id: lesson.value.id, title: lesson.value.title, type: 'Video' as LessonType, duration: lesson.value.duration, current: true },
  ] },
  { id: 2, title: 'Nghiên cứu người dùng', open: false, items: [
    { id: 3, title: 'Xác định người dùng mục tiêu', type: 'Video' as LessonType, duration: '21:10' },
    { id: 4, title: 'Mẫu phỏng vấn người dùng', type: 'Video' as LessonType, duration: '15:40' },
  ] },
  { id: 3, title: 'Định hình giải pháp', open: false, items: [
    { id: 5, title: 'Từ insight đến ý tưởng', type: 'Video' as LessonType, duration: '16:05' },
    { id: 6, title: 'Xây dựng user flow', type: 'Video' as LessonType, duration: '19:30' },
  ] },
])
const comments = ref<LessonComment[]>([
  { id: 1, name: 'Nguyễn Minh Anh', initials: 'MA', time: '2 giờ trước', text: 'Phần phân biệt giữa insight và nhu cầu được giải thích rất dễ hiểu. Thầy có thể chia sẻ thêm ví dụ về một sản phẩm thực tế không ạ?', reply: { name: 'Alex Morgan', initials: 'AM', time: '1 giờ trước', text: 'Câu hỏi rất hay. Thầy sẽ bổ sung thêm ví dụ trong tài liệu bài học nhé.' } },
  { id: 2, name: 'Trần Hoàng Nam', initials: 'HN', time: 'Hôm qua', text: 'Em đã áp dụng framework 5 bước cho ý tưởng app quản lý chi tiêu của mình và thấy rõ hướng đi hơn rất nhiều.' },
  { id: 3, name: 'Lê Phương Thảo', initials: 'PT', time: '3 ngày trước', text: 'Video có tốc độ vừa phải, phần recap cuối bài rất hữu ích để em ghi chú lại.' },
])

const totalOutlineItems = computed(() => sections.value.reduce((total, section) => total + section.items.length, 0))
const lessonNumber = computed(() => String(lesson.value.id).padStart(2, '0'))

function openEditDialog() {
  editForm.value = { title: lesson.value.title, description: lesson.value.description, objectives: lesson.value.objectives.join('\n') }
  dialog.value = 'edit'
}

function saveLesson() {
  lesson.value.title = editForm.value.title.trim() || lesson.value.title
  lesson.value.description = editForm.value.description.trim()
  lesson.value.objectives = editForm.value.objectives.split('\n').map(item => item.trim()).filter(Boolean)
  sections.value = sections.value.map(section => ({
    ...section,
    items: section.items.map(item => item.current ? { ...item, title: lesson.value.title } : item),
  }))
  dialog.value = null
}

function startReply(commentId: number) {
  replyTarget.value = commentId
  replyDraft.value = ''
}

function submitReply(comment: LessonComment) {
  const text = replyDraft.value.trim()
  if (!text) return
  comment.reply = { name: 'Alex Morgan', initials: 'AM', time: 'Vừa xong', text }
  replyTarget.value = null
  replyDraft.value = ''
}

function addQuestion() {
  quizQuestions.value.push({ prompt: '', options: ['', '', '', ''], answer: 0 })
}

function addOption(question: QuizQuestion) {
  question.options.push('')
}

function removeQuestion(index: number) {
  quizQuestions.value.splice(index, 1)
}

function createQuiz() {
  const title = quizTitle.value.trim()
  if (!title || quizQuestions.value.length === 0 || quizQuestions.value.some(question => !question.prompt.trim() || question.options.filter(option => option.trim()).length < 2)) return
  const targetSection = sections.value.find(section => section.items.some(item => item.current))
  if (!targetSection) return
  const currentIndex = targetSection.items.findIndex(item => item.current)
  if (!quizCreated.value) {
    targetSection.items.splice(currentIndex + 1, 0, { id: Date.now(), title, type: 'Quiz' })
    quizCreated.value = true
  } else {
    const existingQuiz = targetSection.items.find(item => item.type === 'Quiz' && item.id > 1000)
    if (existingQuiz) existingQuiz.title = title
  }
  dialog.value = null
}

function lessonIcon(type: LessonType) {
  return type === 'Video' ? Video : type === 'Quiz' ? CircleHelp : FileText
}
</script>

<template>
  <div class="teacher-shell lesson-page">
    <TeacherSidebar :open="sidebarOpen" @close="sidebarOpen = false" />
    <main class="teacher-main">
      <div class="lesson-wrap">
        <div class="lesson-breadcrumb">
          <button class="lesson-mobile-menu d-lg-none" aria-label="Mở menu" @click="sidebarOpen = true"><Menu :size="19" /></button>
          <RouterLink :to="{ name: 'teacher-course-detail-preview', params: { courseId: course.id } }"><ChevronLeft :size="15" /> Quay lại khóa học</RouterLink>
          <span>/</span><span>{{ course.title }}</span><span>/</span><strong>Bài {{ lessonNumber }}</strong>
        </div>

        <header class="lesson-heading">
          <div>
            <span class="eyebrow">BÀI HỌC {{ lessonNumber }}</span>
            <h1>{{ lesson.title }}</h1>
            <p>{{ course.title }} <span>·</span> Cập nhật lần cuối 12 tháng 6, 2026</p>
          </div>
          <button class="lesson-button outline-button" @click="openEditDialog"><Pencil :size="16" /> Chỉnh sửa bài học</button>
        </header>

        <div class="lesson-layout">
          <div class="lesson-main-column">
            <section class="video-card" aria-label="Video bài giảng">
              <div class="video-stage">
                <div class="video-art"><BookOpen :size="42" /><strong>PRODUCT<br />DESIGN</strong><small>COURSEHUB LESSON</small></div>
                <button class="play-button" :aria-label="playing ? 'Tạm dừng video' : 'Phát video'" @click="playing = !playing"><Pause v-if="playing" :size="25" fill="currentColor" /><Play v-else :size="25" fill="currentColor" /></button>
                <span class="video-duration">{{ lesson.duration }}</span>
                <div class="video-controls"><span>{{ playing ? 'Đang phát bản xem trước' : 'Xem trước bài giảng' }}</span><div class="video-track"><i :class="{ playing }" /></div><span>HD</span></div>
              </div>
            </section>

            <section class="content-card lesson-info">
              <div class="section-head"><div><span class="section-kicker">CHI TIẾT BÀI HỌC</span><h2>{{ lesson.title }}</h2></div><span class="lesson-pill"><Clock3 :size="14" /> {{ lesson.duration }}</span></div>
              <p>{{ lesson.description }}</p>
              <h3>Mục tiêu học tập</h3>
              <ul class="objective-list"><li v-for="objective in lesson.objectives" :key="objective"><span class="check-icon"><Check :size="14" /></span><span>{{ objective }}</span></li></ul>
            </section>

            <section class="content-card">
              <div class="section-head"><div><span class="section-kicker">TÀI NGUYÊN</span><h2>Tài liệu bài học</h2></div><FileText class="heading-icon" :size="20" /></div>
              <div class="resource-list">
                <div class="resource-row"><div class="resource-icon"><FileText :size="18" /></div><div class="resource-copy"><strong>Worksheet - Quy trình thiết kế sản phẩm số</strong><span>PDF · 2.4 MB</span></div><a class="icon-button" href="data:text/plain;charset=utf-8,CourseHub%20mock%20worksheet" download="worksheet-quy-trinh-thiet-ke.txt" aria-label="Tải worksheet"><Download :size="17" /></a></div>
                <div class="resource-row"><div class="resource-icon"><BookOpen :size="18" /></div><div class="resource-copy"><strong>Figma Template - Product Discovery</strong><span>FIG · 8.7 MB</span></div><a class="icon-button" href="data:text/plain;charset=utf-8,CourseHub%20mock%20figma%20template" download="figma-product-discovery.txt" aria-label="Tải template"><Download :size="17" /></a></div>
              </div>
            </section>

            <section class="content-card comments-card">
              <div class="section-head"><div><span class="section-kicker">THẢO LUẬN</span><h2>Bình luận của học viên</h2></div><span class="comment-count"><MessageCircle :size="15" /> {{ comments.length }}</span></div>
              <div class="comment-list">
                <article v-for="comment in comments" :key="comment.id" class="comment-item">
                  <div class="comment-avatar">{{ comment.initials }}</div>
                  <div class="comment-content">
                    <div class="comment-meta"><strong>{{ comment.name }}</strong><span>{{ comment.time }}</span></div>
                    <p>{{ comment.text }}</p>
                    <button class="reply-trigger" @click="startReply(comment.id)"><MessageCircle :size="13" /> Trả lời</button>
                    <div v-if="comment.reply" class="teacher-reply"><div class="comment-avatar small">{{ comment.reply.initials }}</div><div><div class="comment-meta"><strong>{{ comment.reply.name }}</strong><em>Giáo viên</em><span>{{ comment.reply.time }}</span></div><p>{{ comment.reply.text }}</p></div></div>
                    <form v-if="replyTarget === comment.id" class="reply-form" @submit.prevent="submitReply(comment)"><input v-model="replyDraft" aria-label="Nội dung trả lời" placeholder="Viết câu trả lời..." autofocus /><button class="lesson-button primary-button" type="submit" :disabled="!replyDraft.trim()"><Send :size="14" /> Gửi</button><button class="icon-button" type="button" aria-label="Hủy trả lời" @click="replyTarget = null"><X :size="16" /></button></form>
                  </div>
                </article>
              </div>
            </section>
          </div>

          <aside class="lesson-side-column">
            <section class="outline-card">
              <div class="outline-head"><div><span class="section-kicker">NỘI DUNG KHÓA HỌC</span><h2>Đề cương khóa học</h2></div><span class="outline-count">{{ totalOutlineItems }} mục</span></div>
              <p class="outline-note">Tiến độ học viên bao gồm cả bài học và quiz.</p>
              <div class="outline-sections">
                <section v-for="(section, index) in sections" :key="section.id" class="outline-section">
                  <button class="outline-section-head" :aria-expanded="section.open" @click="section.open = !section.open"><span><b>{{ String(index + 1).padStart(2, '0') }}</b>{{ section.title }}</span><ChevronDown :size="16" :class="{ rotated: section.open }" /></button>
                  <div v-if="section.open" class="outline-items">
                    <RouterLink v-for="item in section.items" :key="item.id" :to="item.current ? '#' : { name: 'teacher-lesson-detail-preview', params: { courseId: course.id, lessonId: item.id } }" class="outline-item" :class="{ current: item.current, quiz: item.type === 'Quiz' }" :aria-current="item.current ? 'page' : undefined">
                      <component :is="lessonIcon(item.type)" :size="15" /><span>{{ item.title }}</span><small v-if="item.duration">{{ item.duration }}</small><span v-else-if="item.type === 'Quiz'" class="quiz-tag">Quiz</span>
                    </RouterLink>
                  </div>
                </section>
              </div>
              <button class="lesson-button quiz-button" @click="dialog = 'quiz'"><Plus :size="16" /> {{ quizCreated ? 'Chỉnh sửa Quiz' : 'Tạo Quiz cho bài học' }}</button>
            </section>
            <div class="quiz-helper"><Check :size="15" /><span>Quiz được thêm ngay sau bài học này và được tính vào tổng số mục trong tiến độ của học viên.</span></div>
          </aside>
        </div>
      </div>
    </main>

    <div v-if="dialog" class="dialog-backdrop" @mousedown.self="dialog = null">
      <section class="dialog-card" role="dialog" aria-modal="true" :aria-labelledby="dialog === 'edit' ? 'edit-title' : 'quiz-title-heading'">
        <header class="dialog-top"><div><span class="section-kicker">{{ dialog === 'edit' ? 'THÔNG TIN BÀI HỌC' : 'ĐÁNH GIÁ HỌC VIÊN' }}</span><h2 :id="dialog === 'edit' ? 'edit-title' : 'quiz-title-heading'">{{ dialog === 'edit' ? 'Chỉnh sửa bài học' : 'Tạo Quiz cho bài học' }}</h2></div><button class="icon-button" aria-label="Đóng" @click="dialog = null"><X :size="18" /></button></header>
        <form v-if="dialog === 'edit'" @submit.prevent="saveLesson">
          <label class="form-field">Tên bài học<input v-model="editForm.title" required /></label>
          <label class="form-field">Mô tả bài học<textarea v-model="editForm.description" rows="3" /></label>
          <label class="form-field">Mục tiêu học tập <span class="field-hint">Mỗi mục tiêu nằm trên một dòng</span><textarea v-model="editForm.objectives" rows="4" /></label>
          <footer class="dialog-actions"><button class="lesson-button outline-button" type="button" @click="dialog = null">Hủy</button><button class="lesson-button primary-button" type="submit"><Check :size="15" /> Lưu thay đổi</button></footer>
        </form>
        <form v-else @submit.prevent="createQuiz">
          <div class="quiz-form-grid"><label class="form-field full-field">Tên Quiz<input v-model="quizTitle" required placeholder="Ví dụ: Kiểm tra quy trình thiết kế" /></label><label class="form-field">Thời gian làm bài (phút)<input v-model.number="quizDuration" type="number" min="1" max="180" /></label><label class="form-field">Điểm đạt (%)<input type="number" min="1" max="100" value="70" /></label></div>
          <div class="question-builder"><div class="builder-head"><h3>Câu hỏi ({{ quizQuestions.length }})</h3><button class="text-button" type="button" @click="addQuestion"><Plus :size="14" /> Thêm câu hỏi</button></div>
            <article v-for="(question, questionIndex) in quizQuestions" :key="questionIndex" class="question-box"><div class="question-box-head"><strong>Câu {{ questionIndex + 1 }}</strong><button v-if="quizQuestions.length > 1" class="icon-button danger-icon" type="button" aria-label="Xóa câu hỏi" @click="removeQuestion(questionIndex)"><Trash2 :size="15" /></button></div><label class="form-field">Nội dung câu hỏi<input v-model="question.prompt" required placeholder="Nhập câu hỏi" /></label><div class="options-heading">Đáp án <span>Chọn đáp án đúng</span></div><div class="option-grid"><label v-for="(_, optionIndex) in question.options" :key="optionIndex" class="option-field"><input v-model="question.answer" type="radio" :name="`answer-${questionIndex}`" :value="optionIndex" /><input v-model="question.options[optionIndex]" required :aria-label="`Đáp án ${optionIndex + 1}`" :placeholder="`Đáp án ${optionIndex + 1}`" /></label></div><button v-if="question.options.length < 6" class="text-button add-option" type="button" @click="addOption(question)"><Plus :size="13" /> Thêm đáp án</button></article>
          </div>
          <footer class="dialog-actions"><button class="lesson-button outline-button" type="button" @click="dialog = null">Hủy</button><button class="lesson-button primary-button" type="submit"><Check :size="15" /> {{ quizCreated ? 'Lưu Quiz' : 'Tạo Quiz' }}</button></footer>
        </form>
      </section>
    </div>
  </div>
</template>

<style scoped>
.lesson-page { --lesson-brand:#6548f3; --lesson-ink:#17223a; --lesson-muted:#77859a; --lesson-line:#e3e8f0; }
.lesson-wrap { max-width:1440px; margin:0 auto; padding:27px 38px 56px; }
.lesson-breadcrumb { display:flex; align-items:center; gap:9px; color:#8b97a9; font-size:12px; margin-bottom:20px; }
.lesson-breadcrumb a { display:flex; align-items:center; gap:4px; color:#566479; text-decoration:none; font-weight:700; }
.lesson-breadcrumb strong { color:#596780; }
.lesson-mobile-menu { display:none; border:0; background:none; color:#68768c; }
.lesson-heading { display:flex; justify-content:space-between; align-items:flex-end; gap:24px; margin-bottom:24px; }
.lesson-heading .eyebrow,.section-kicker { color:#6f4ff6; font-size:10px; font-weight:800; letter-spacing:.14em; }
.lesson-heading h1 { color:#17213f; margin:7px 0 8px; font-size:29px; font-weight:750; letter-spacing:-.035em; }
.lesson-heading p { color:var(--lesson-muted); margin:0; font-size:13px; }
.lesson-heading p span { margin:0 6px; }
.lesson-button { display:inline-flex; align-items:center; justify-content:center; gap:7px; border-radius:8px; padding:10px 14px; font-size:12px; font-weight:750; cursor:pointer; transition:background .15s,border-color .15s; }
.outline-button { background:#fff; color:#5142cf; border:1px solid #d5d0fa; }
.outline-button:hover { background:#f6f4ff; }
.primary-button { color:#fff; background:#4b43d8; border:1px solid #4b43d8; }
.primary-button:hover { background:#3d36c8; }
.primary-button:disabled { opacity:.5; cursor:not-allowed; }
.lesson-layout { display:grid; grid-template-columns:minmax(0,1fr) 330px; gap:22px; align-items:start; }
.lesson-main-column { display:grid; gap:18px; min-width:0; }
.video-card,.content-card,.outline-card { background:#fff; border:1px solid var(--lesson-line); border-radius:14px; box-shadow:0 5px 18px #1e315409; }
.video-card { padding:13px; }
.video-stage { position:relative; overflow:hidden; border-radius:10px; aspect-ratio:16/7; min-height:245px; background:radial-gradient(circle at 60% 35%,#5147aa,#252d69 39%,#131b3e 80%); display:grid; place-items:center; color:#fff; }
.video-stage::before,.video-stage::after { content:""; position:absolute; width:350px; height:350px; border:1px solid #ffffff24; border-radius:50%; }
.video-stage::after { width:520px; height:520px; }
.video-art { z-index:1; display:flex; flex-direction:column; align-items:center; gap:8px; text-align:center; letter-spacing:.12em; font-size:19px; line-height:1.15; }
.video-art svg { color:#c6beff; }
.video-art strong { color:#fff; }
.video-art small { color:#bbc6ef; font-size:8px; letter-spacing:.27em; margin-top:3px; }
.play-button { position:absolute; z-index:2; top:50%; left:50%; transform:translate(-50%,-50%); display:grid; place-items:center; width:58px; height:58px; border:0; border-radius:50%; background:#6548f3; color:#fff; box-shadow:0 7px 22px #0005; }
.video-duration { position:absolute; top:13px; right:14px; z-index:3; color:#fff; background:#0a112acc; border-radius:5px; padding:5px 8px; font-size:11px; }
.video-controls { position:absolute; z-index:2; bottom:0; left:0; right:0; display:flex; align-items:center; gap:13px; padding:24px 17px 12px; background:linear-gradient(transparent,#080d22d9); font-size:10px; }
.video-track { height:3px; flex:1; background:#ffffff55; border-radius:8px; }
.video-track i { display:block; width:22%; height:100%; background:#9c88ff; border-radius:8px; transition:width .4s; }
.video-track i.playing { width:48%; }
.content-card { padding:22px 24px; }
.section-head,.outline-head { display:flex; justify-content:space-between; align-items:flex-start; gap:14px; }
.section-head h2,.outline-head h2 { color:#1d2941; margin:6px 0 0; font-size:18px; font-weight:700; letter-spacing:-.02em; }
.heading-icon { color:#8390ab; }
.lesson-pill,.comment-count { display:inline-flex; align-items:center; gap:5px; border-radius:20px; background:#f1efff; color:#6548ee; font-size:11px; font-weight:800; padding:7px 10px; white-space:nowrap; }
.lesson-info>p { color:#68778e; font-size:13px; line-height:1.8; margin:18px 0; }
.lesson-info h3 { color:#283550; font-size:13px; margin:0 0 12px; }
.objective-list { display:grid; gap:10px; list-style:none; padding:0; margin:0; }
.objective-list li { display:flex; align-items:flex-start; gap:9px; color:#55657e; font-size:13px; line-height:1.55; }
.check-icon { flex:0 0 18px; display:grid; place-items:center; width:18px; height:18px; margin-top:1px; color:#6049e8; background:#eeeaff; border-radius:50%; }
.resource-list { display:grid; gap:9px; margin-top:18px; }
.resource-row { display:flex; align-items:center; gap:11px; min-width:0; border:1px solid #e7ebf2; border-radius:10px; padding:11px; }
.resource-icon { flex:0 0 36px; display:grid; place-items:center; width:36px; height:36px; border-radius:8px; color:#6d50f6; background:#f0edff; }
.resource-copy { display:grid; gap:4px; flex:1; min-width:0; }
.resource-copy strong { overflow:hidden; color:#2b3851; font-size:12px; text-overflow:ellipsis; white-space:nowrap; }
.resource-copy span { color:#8d99aa; font-size:10px; }
.icon-button { display:inline-grid; flex:0 0 auto; place-items:center; width:32px; height:32px; border:1px solid transparent; border-radius:7px; background:transparent; color:#718096; text-decoration:none; cursor:pointer; }
.icon-button:hover { border-color:#e5e8f0; background:#f8f9fc; }
.comments-card { padding-bottom:20px; }
.comment-list { margin-top:5px; }
.comment-item { display:flex; gap:11px; padding:17px 0; border-bottom:1px solid #edf0f5; }
.comment-item:last-child { padding-bottom:0; border-bottom:0; }
.comment-avatar { flex:0 0 34px; display:grid; place-items:center; width:34px; height:34px; border-radius:50%; background:#e9e4ff; color:#6748ec; font-size:10px; font-weight:800; }
.comment-avatar.small { flex-basis:28px; width:28px; height:28px; font-size:9px; }
.comment-content { flex:1; min-width:0; }
.comment-meta { display:flex; align-items:center; flex-wrap:wrap; gap:8px; }
.comment-meta strong { color:#2b3851; font-size:12px; }
.comment-meta span { color:#9aa4b2; font-size:10px; }
.comment-meta em { padding:3px 5px; border-radius:4px; background:#f0edff; color:#7054ed; font-size:9px; font-style:normal; }
.comment-content>p,.teacher-reply p { color:#66758d; font-size:12px; line-height:1.65; margin:7px 0 8px; }
.reply-trigger,.text-button { display:inline-flex; align-items:center; gap:5px; padding:0; border:0; background:transparent; color:#6a4bf0; font-size:11px; font-weight:800; cursor:pointer; }
.teacher-reply { display:flex; gap:9px; margin-top:12px; padding:11px 12px; border-left:3px solid #775af6; border-radius:0 8px 8px 0; background:#f8f7ff; }
.teacher-reply p { margin-bottom:0; }
.reply-form { display:flex; align-items:center; gap:7px; margin-top:11px; }
.reply-form input,.form-field input,.form-field textarea { width:100%; min-width:0; border:1px solid #dfe5ef; border-radius:8px; padding:10px 11px; color:#2a3852; background:#fff; font:inherit; font-size:12px; outline:0; }
.reply-form input:focus,.form-field input:focus,.form-field textarea:focus { border-color:#9181fa; box-shadow:0 0 0 3px #6548f318; }
.outline-card { padding:20px 17px; }
.outline-count { flex:0 0 auto; padding:6px 8px; border-radius:20px; background:#f0edff; color:#6e51ef; font-size:10px; font-weight:800; white-space:nowrap; }
.outline-note { color:#919cad; font-size:10px; line-height:1.5; margin:11px 0 14px; }
.outline-section { border-top:1px solid #eef1f5; }
.outline-section-head { display:flex; align-items:center; justify-content:space-between; width:100%; gap:8px; padding:12px 1px; border:0; background:#fff; color:#32405a; text-align:left; font-size:11px; font-weight:700; cursor:pointer; }
.outline-section-head>span { display:flex; align-items:flex-start; gap:7px; }
.outline-section-head b { flex:0 0 auto; color:#929eb2; font-size:10px; }
.outline-section-head svg { flex:0 0 auto; color:#8c98ad; transition:transform .18s; }
.outline-section-head svg.rotated { transform:rotate(180deg); }
.outline-items { display:grid; gap:3px; padding:0 0 10px; }
.outline-item { display:grid; grid-template-columns:17px minmax(0,1fr) auto; align-items:center; gap:7px; padding:8px 6px; border-radius:7px; color:#758399; font-size:10px; line-height:1.4; text-decoration:none; }
.outline-item>svg { color:#8793a8; }
.outline-item span { min-width:0; }
.outline-item.current { background:#f0edff; color:#4d3ec0; font-weight:800; }
.outline-item.current>svg,.outline-item.quiz>svg { color:#6548f3; }
.outline-item small { color:#a2adbc; font-size:9px; white-space:nowrap; }
.quiz-tag { color:#6b4cf1; font-size:9px; font-weight:800; }
.quiz-button { width:100%; margin-top:14px; border:1px solid #dcd5ff; background:#f1efff; color:#6548ee; }
.quiz-button:hover { background:#e9e5ff; }
.quiz-helper { display:flex; align-items:flex-start; gap:8px; padding:13px 5px; color:#7d8a9c; font-size:10px; line-height:1.55; }
.quiz-helper svg { flex:0 0 auto; color:#5c51de; }
.dialog-backdrop { position:fixed; z-index:70; inset:0; display:grid; place-items:center; overflow:auto; padding:20px; background:#0e162f80; }
.dialog-card { width:min(650px,100%); max-height:90vh; overflow:auto; padding:23px; border-radius:14px; background:#fff; box-shadow:0 20px 60px #0f193533; }
.dialog-top { display:flex; align-items:flex-start; justify-content:space-between; gap:12px; margin-bottom:18px; }
.dialog-top h2 { margin:6px 0 0; color:#1d2941; font-size:19px; }
.form-field { display:grid; gap:7px; margin-bottom:14px; color:#44536c; font-size:11px; font-weight:800; }
.form-field textarea { resize:vertical; }
.field-hint { display:inline; color:#919cad; font-size:10px; font-weight:400; }
.quiz-form-grid { display:grid; grid-template-columns:1fr 1fr; gap:0 12px; }
.full-field { grid-column:1/-1; }
.question-builder { margin-top:5px; padding-top:14px; border-top:1px solid #edf0f4; }
.builder-head,.question-box-head { display:flex; align-items:center; justify-content:space-between; gap:10px; }
.builder-head h3 { margin:0; color:#2d3a54; font-size:13px; }
.question-box { margin-top:11px; padding:12px; border:1px solid #e7ebf2; border-radius:10px; background:#f8f9fc; }
.question-box-head { margin-bottom:10px; color:#34415a; font-size:11px; }
.danger-icon { color:#cf5964; }
.options-heading { display:flex; align-items:center; gap:8px; margin:0 0 8px; color:#44536c; font-size:11px; font-weight:800; }
.options-heading span { color:#919cad; font-size:10px; font-weight:400; }
.option-grid { display:grid; grid-template-columns:1fr 1fr; gap:8px; }
.option-field { display:grid; grid-template-columns:15px minmax(0,1fr); align-items:center; gap:7px; margin:0; }
.option-field input[type=radio] { accent-color:#6548f3; }
.option-field input:not([type=radio]) { width:100%; min-width:0; border:1px solid #dfe5ef; border-radius:7px; padding:8px; color:#2a3852; font:inherit; font-size:11px; }
.add-option { margin-top:9px; font-size:10px; }
.dialog-actions { display:flex; justify-content:flex-end; gap:8px; margin-top:20px; padding-top:14px; border-top:1px solid #edf0f4; }
@media(max-width:1100px) { .lesson-layout { grid-template-columns:1fr; } .lesson-side-column { display:grid; grid-template-columns:minmax(0,1fr) 210px; gap:10px; align-items:start; } .outline-card { grid-column:1; } .quiz-helper { grid-column:2; } .lesson-wrap { padding-left:26px; padding-right:26px; } }
@media(max-width:700px) { .lesson-wrap { padding:18px 15px 38px; } .lesson-mobile-menu { display:inline-flex; align-items:center; } .lesson-heading { align-items:stretch; flex-direction:column; gap:14px; margin-bottom:18px; } .lesson-heading h1 { font-size:23px; } .lesson-heading .lesson-button { width:100%; } .lesson-layout { display:block; } .lesson-side-column { display:block; margin-top:18px; } .quiz-helper { padding:12px 3px; } .video-stage { aspect-ratio:16/10; min-height:210px; } .content-card { padding:18px 16px; } .resource-copy strong { white-space:normal; } .lesson-breadcrumb { gap:6px; font-size:10px; } .lesson-breadcrumb span:nth-last-of-type(-n+2),.lesson-breadcrumb strong { display:none; } .quiz-form-grid,.option-grid { grid-template-columns:1fr; } .full-field { grid-column:auto; } .dialog-card { padding:18px; } }
</style>

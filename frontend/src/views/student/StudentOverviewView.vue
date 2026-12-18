<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowRight, BookOpen, GraduationCap, LogOut, Sparkles } from 'lucide-vue-next'
import BecomeTeacherDialog from '../../components/student/BecomeTeacherDialog.vue'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const teacherDialogOpen = ref(false)
const teacherRequiredNotice = computed(() => route.query.teacherRequired === '1' && !auth.isTeacher)

async function signOut() {
  auth.logout()
  await router.replace('/auth')
}

async function openTeacherStudio() {
  await router.push({ name: 'teacher-courses' })
}
</script>

<template>
  <main class="overview-page">
    <header class="topbar">
      <RouterLink class="brand" to="/"><span class="brand-mark"><GraduationCap :size="19" /></span>CourseHub</RouterLink>
      <button class="logout-button" type="button" @click="signOut"><LogOut :size="16" /> Đăng xuất</button>
    </header>

    <div v-if="teacherRequiredNotice" class="role-notice" role="status">
      <span>Bạn cần nâng cấp tài khoản lên <strong>Giảng viên</strong> (hiện miễn phí 0 ₫) để truy cập Teacher Studio.</span>
      <button type="button" @click="teacherDialogOpen = true">Đăng ký ngay</button>
    </div>

    <section class="welcome-card">
      <div class="welcome-copy">
        <p class="eyebrow"><Sparkles :size="14" /> KHÔNG NGỪNG TIẾN BỘ</p>
        <h1>Chào mừng, {{ auth.account?.firstName || 'bạn' }}!</h1>
        <p>Tài khoản CourseHub của bạn đã sẵn sàng. Hãy bắt đầu khám phá hành trình học tập của mình.</p>
        <div class="welcome-actions">
          <button v-if="auth.isTeacher" class="primary-button" type="button" @click="openTeacherStudio">
            Vào Teacher Studio <ArrowRight :size="16" />
          </button>
          <button :class="auth.isTeacher ? 'secondary-button' : 'primary-button'" type="button" @click="router.push('/quiz')">
            Khám phá &amp; Chơi Quiz <ArrowRight :size="16" />
          </button>
          <button class="secondary-button" type="button" @click="router.push('/')">Về trang chủ CourseHub</button>
        </div>
      </div>
      <div class="welcome-art" aria-hidden="true"><BookOpen :size="82" /><span class="art-spark"><Sparkles :size="24" /></span></div>
    </section>

    <section v-if="auth.isTeacher" class="teacher-card">
      <div class="teacher-icon"><GraduationCap :size="23" /></div>
      <div class="teacher-copy">
        <p class="eyebrow">TEACHER STUDIO</p>
        <h2>Tài khoản giảng viên đã sẵn sàng</h2>
        <p>Tạo khóa học mới, chỉnh sửa nội dung, gửi duyệt và quản lý toàn bộ khóa học của bạn.</p>
      </div>
      <button class="secondary-button" type="button" @click="openTeacherStudio">Quản lý khóa học <ArrowRight :size="15" /></button>
    </section>

    <section v-else class="teacher-card">
      <div class="teacher-icon"><GraduationCap :size="23" /></div>
      <div class="teacher-copy">
        <p class="eyebrow">CHIA SẺ KIẾN THỨC</p>
        <h2>Bạn muốn trở thành giảng viên?</h2>
        <p>Giới thiệu lĩnh vực chuyên môn của bạn để kích hoạt Teacher Studio (hiện đang miễn phí 0 ₫).</p>
      </div>
      <button class="secondary-button" type="button" @click="teacherDialogOpen = true">Đăng ký trở thành giảng viên <ArrowRight :size="15" /></button>
    </section>

    <BecomeTeacherDialog :open="teacherDialogOpen" @close="teacherDialogOpen = false" />
  </main>
</template>

<style scoped>
.overview-page{min-height:100vh;padding:0 24px 48px;background:#f8fafc;color:#0f172a}.topbar{width:min(100%,1080px);height:76px;display:flex;align-items:center;justify-content:space-between;margin:0 auto}.brand{display:flex;align-items:center;gap:10px;color:#0f172a;text-decoration:none;font-size:18px;font-weight:750}.brand-mark{width:36px;height:36px;display:grid;place-items:center;border-radius:11px;background:#eef2ff;color:#4f46e5}.logout-button{display:flex;align-items:center;gap:8px;padding:9px 12px;border:1px solid #e2e8f0;border-radius:9px;background:#fff;color:#475569;font-size:12px;font-weight:600;cursor:pointer}.role-notice{width:min(100%,1080px);margin:8px auto 0;padding:12px 16px;display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;border:1px solid #fde68a;border-radius:12px;background:#fffbeb;color:#92400e;font-size:13px}.role-notice button{padding:7px 12px;border:0;border-radius:8px;background:#d97706;color:#fff;font-size:12px;font-weight:700;cursor:pointer}.welcome-card,.teacher-card{width:min(100%,1080px);margin:32px auto 0;border:1px solid #e2e8f0;border-radius:22px;background:#fff;box-shadow:0 18px 55px -38px #0f172a55}.welcome-card{position:relative;min-height:320px;display:flex;align-items:center;overflow:hidden;padding:44px clamp(28px,6vw,72px);background:linear-gradient(120deg,#fff 48%,#eef2ff 100%)}.welcome-copy{position:relative;z-index:1;max-width:590px}.welcome-actions{display:flex;flex-wrap:wrap;gap:10px;margin-top:23px}.eyebrow{display:flex;align-items:center;gap:7px;margin:0;color:#4f46e5;font-size:10px;font-weight:800;letter-spacing:.14em}.welcome-copy h1{margin:15px 0 10px;font-size:clamp(30px,4vw,42px);letter-spacing:-.04em}.welcome-copy>p:not(.eyebrow){max-width:560px;margin:0;color:#64748b;font-size:14px;line-height:1.7}.primary-button,.secondary-button{display:flex;align-items:center;justify-content:center;gap:9px;min-height:42px;padding:0 16px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font-size:12px;font-weight:700;cursor:pointer}.welcome-art{position:absolute;right:10%;display:grid;place-items:center;width:190px;height:190px;border:1px solid #c7d2fe;border-radius:48px;background:linear-gradient(140deg,#e0e7ff,#dbeafe);color:#4f46e5;transform:rotate(-8deg)}.art-spark{position:absolute;top:20px;right:18px;color:#7c3aed}.teacher-card{display:flex;align-items:center;gap:20px;padding:26px 30px}.teacher-icon{flex:0 0 48px;width:48px;height:48px;display:grid;place-items:center;border-radius:15px;background:#ecfdf5;color:#059669}.teacher-copy{flex:1}.teacher-copy h2{margin:7px 0;color:#0f172a;font-size:18px;letter-spacing:-.02em}.teacher-copy>p:last-child{margin:0;color:#64748b;font-size:12px;line-height:1.6}.secondary-button{flex:0 0 auto;background:#fff;border:1px solid #c7d2fe;color:#4338ca}.secondary-button:hover{background:#eef2ff}
@media(max-width:760px){.overview-page{padding:0 16px 36px}.welcome-card{min-height:0;padding:30px}.welcome-art{right:-62px;opacity:.18}.teacher-card{align-items:flex-start;flex-wrap:wrap;padding:22px}.teacher-copy{min-width:calc(100% - 70px)}.teacher-card .secondary-button{width:100%;margin-left:68px}}
</style>

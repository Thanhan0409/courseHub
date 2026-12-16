<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, BookOpen, GraduationCap, LogOut, Sparkles } from 'lucide-vue-next'
import BecomeTeacherDialog from '../../components/student/BecomeTeacherDialog.vue'
import { useAuthStore } from '../../stores/auth'

const auth = useAuthStore()
const router = useRouter()
const teacherDialogOpen = ref(false)

async function signOut() {
  auth.logout()
  await router.replace('/auth')
}
</script>

<template>
  <main class="overview-page">
    <header class="topbar">
      <RouterLink class="brand" to="/"><span class="brand-mark"><GraduationCap :size="19" /></span>CourseHub</RouterLink>
      <button class="logout-button" type="button" @click="signOut"><LogOut :size="16" /> Đăng xuất</button>
    </header>

    <section class="welcome-card">
      <div class="welcome-copy">
        <p class="eyebrow"><Sparkles :size="14" /> KHÔNG NGỪNG TIẾN BỘ</p>
        <h1>Chào mừng, {{ auth.account?.firstName || 'bạn' }}!</h1>
        <p>Tài khoản CourseHub của bạn đã sẵn sàng. Hãy bắt đầu khám phá hành trình học tập của mình.</p>
        <div style="display:flex;flex-wrap:wrap;gap:10px">
          <button class="primary-button" type="button" @click="router.push('/quiz')">Khám phá &amp; Chơi Quiz <ArrowRight :size="16" /></button>
          <button class="secondary-button" style="margin-top:23px" type="button" @click="router.push('/')">Về trang chủ CourseHub</button>
        </div>
      </div>
      <div class="welcome-art" aria-hidden="true"><BookOpen :size="82" /><span class="art-spark"><Sparkles :size="24" /></span></div>
    </section>

    <section class="teacher-card">
      <div class="teacher-icon"><GraduationCap :size="23" /></div>
      <div class="teacher-copy">
        <p class="eyebrow">CHIA SẺ KIẾN THỨC</p>
        <h2>Bạn muốn trở thành giảng viên?</h2>
        <p>Giới thiệu lĩnh vực chuyên môn của bạn và giúp cộng đồng học thêm kỹ năng mới.</p>
      </div>
      <button class="secondary-button" type="button" @click="teacherDialogOpen = true">Đăng ký trở thành giảng viên <ArrowRight :size="15" /></button>
    </section>

    <p class="future-note">Đăng ký giảng viên hiện là bản xem trước giao diện; backend chưa lưu hồ sơ hoặc thay đổi vai trò.</p>

    <BecomeTeacherDialog :open="teacherDialogOpen" @close="teacherDialogOpen = false" />
  </main>
</template>

<style scoped>
.overview-page{min-height:100vh;padding:0 24px 48px;background:#f8fafc;color:#0f172a}.topbar{width:min(100%,1080px);height:76px;display:flex;align-items:center;justify-content:space-between;margin:0 auto}.brand{display:flex;align-items:center;gap:10px;color:#0f172a;text-decoration:none;font-size:18px;font-weight:750}.brand-mark{width:36px;height:36px;display:grid;place-items:center;border-radius:11px;background:#eef2ff;color:#4f46e5}.logout-button{display:flex;align-items:center;gap:8px;padding:9px 12px;border:1px solid #e2e8f0;border-radius:9px;background:#fff;color:#475569;font-size:12px;font-weight:600;cursor:pointer}.welcome-card,.teacher-card{width:min(100%,1080px);margin:32px auto 0;border:1px solid #e2e8f0;border-radius:22px;background:#fff;box-shadow:0 18px 55px -38px #0f172a55}.welcome-card{position:relative;min-height:320px;display:flex;align-items:center;overflow:hidden;padding:44px clamp(28px,6vw,72px);background:linear-gradient(120deg,#fff 48%,#eef2ff 100%)}.welcome-copy{position:relative;z-index:1;max-width:590px}.eyebrow{display:flex;align-items:center;gap:7px;margin:0;color:#4f46e5;font-size:10px;font-weight:800;letter-spacing:.14em}.welcome-copy h1{margin:15px 0 10px;font-size:clamp(30px,4vw,42px);letter-spacing:-.04em}.welcome-copy>p:not(.eyebrow){max-width:560px;margin:0;color:#64748b;font-size:14px;line-height:1.7}.primary-button,.secondary-button{display:flex;align-items:center;justify-content:center;gap:9px;min-height:42px;margin-top:23px;padding:0 16px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font-size:12px;font-weight:700;cursor:pointer}.welcome-art{position:absolute;right:10%;display:grid;place-items:center;width:190px;height:190px;border:1px solid #c7d2fe;border-radius:48px;background:linear-gradient(140deg,#e0e7ff,#dbeafe);color:#4f46e5;transform:rotate(-8deg)}.art-spark{position:absolute;top:20px;right:18px;color:#7c3aed}.teacher-card{display:flex;align-items:center;gap:20px;padding:26px 30px}.teacher-icon{flex:0 0 48px;width:48px;height:48px;display:grid;place-items:center;border-radius:15px;background:#ecfdf5;color:#059669}.teacher-copy{flex:1}.teacher-copy h2{margin:7px 0;color:#0f172a;font-size:18px;letter-spacing:-.02em}.teacher-copy>p:last-child{margin:0;color:#64748b;font-size:12px;line-height:1.6}.secondary-button{flex:0 0 auto;margin:0;background:#fff;border:1px solid #c7d2fe;color:#4338ca}.secondary-button:hover{background:#eef2ff}.future-note{width:min(100%,1080px);margin:14px auto 0;color:#94a3b8;font-size:11px;text-align:right}
@media(max-width:760px){.overview-page{padding:0 16px 36px}.welcome-card{min-height:0;padding:30px}.welcome-art{right:-62px;opacity:.18}.teacher-card{align-items:flex-start;flex-wrap:wrap;padding:22px}.teacher-copy{min-width:calc(100% - 70px)}.secondary-button{width:100%;margin-left:68px}.future-note{text-align:left}}
</style>

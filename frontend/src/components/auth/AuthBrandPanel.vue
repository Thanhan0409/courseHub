<script setup lang="ts">
import { BookOpen, Check, GraduationCap, Sparkles } from 'lucide-vue-next'

const benefits = [
  'Học cùng chuyên gia trong ngành',
  'Theo dõi tiến độ theo cách của bạn',
  'Kết nối với cộng đồng ham học hỏi',
]
</script>

<template>
  <section class="brand-panel" aria-label="Giới thiệu CourseHub">
    <div class="brand-orb brand-orb-top" />
    <div class="brand-orb brand-orb-bottom" />

    <RouterLink class="brand-logo" to="/" aria-label="CourseHub, về trang chủ">
      <span class="brand-logo-mark"><GraduationCap :size="21" /></span>
      <span>CourseHub</span>
    </RouterLink>

    <div class="brand-content">
      <div class="learning-art" aria-hidden="true">
        <div class="art-sun" />
        <div class="art-book art-book-back"><BookOpen :size="52" /></div>
        <div class="art-book art-book-front"><BookOpen :size="66" /></div>
        <span class="art-spark art-spark-one"><Sparkles :size="20" /></span>
        <span class="art-spark art-spark-two"><Sparkles :size="14" /></span>
        <span class="art-caption">A little progress every day</span>
      </div>

      <p class="brand-eyebrow"><Sparkles :size="14" /> HỌC KHÔNG GIỚI HẠN</p>
      <h1>Master New Skills Online</h1>
      <p class="brand-copy">
        Xây dựng tương lai bạn tự hào với những khóa học thực tiễn, giảng viên giàu kinh nghiệm
        và cộng đồng luôn đồng hành cùng bạn.
      </p>
      <ul class="brand-benefits">
        <li v-for="benefit in benefits" :key="benefit">
          <span class="benefit-check"><Check :size="13" /></span>{{ benefit }}
        </li>
      </ul>
    </div>

    <p class="brand-copyright">© 2026 CourseHub. Cùng nhau học thêm điều mới mỗi ngày.</p>
  </section>
</template>

<style scoped>
.brand-panel{position:relative;overflow:hidden;min-height:100vh;padding:38px clamp(36px,5vw,72px);display:flex;flex-direction:column;background:#111a3a;color:#fff}.brand-orb{position:absolute;border-radius:50%;filter:blur(52px);pointer-events:none}.brand-orb-top{width:440px;height:440px;right:-180px;top:-170px;background:#6366f133}.brand-orb-bottom{width:360px;height:360px;left:-140px;bottom:-140px;background:#38bdf81a}.brand-logo{position:relative;display:flex;align-items:center;gap:12px;color:#fff;text-decoration:none;font-size:20px;font-weight:700;letter-spacing:-.02em}.brand-logo-mark{width:40px;height:40px;display:grid;place-items:center;border:1px solid #ffffff1a;border-radius:12px;background:#818cf333;color:#c7d2fe}.brand-content{position:relative;width:min(100%,500px);margin:auto 0;padding:48px 0}.learning-art{position:relative;height:190px;margin-bottom:28px;overflow:hidden;border:1px solid #ffffff1a;border-radius:20px;background:linear-gradient(135deg,#312e8170,#0f766e40 60%,#ffffff0b);box-shadow:0 24px 50px #0206174d}.art-sun{position:absolute;width:170px;height:170px;top:-72px;right:75px;border-radius:50%;background:#a5b4fc24}.art-book{position:absolute;display:grid;place-items:center;border:1px solid #ffffff30;border-radius:16px;box-shadow:0 18px 32px #02061750}.art-book-back{width:105px;height:85px;left:calc(50% - 29px);top:47px;transform:rotate(12deg);background:#0f766e;color:#a7f3d0}.art-book-front{width:120px;height:96px;left:calc(50% - 92px);top:69px;transform:rotate(-8deg);background:#4f46e5;color:#e0e7ff}.art-spark{position:absolute;color:#c4b5fd}.art-spark-one{left:20%;top:34px}.art-spark-two{right:19%;top:57px}.art-caption{position:absolute;right:16px;bottom:13px;color:#cbd5e1;font-size:11px;letter-spacing:.04em}.brand-eyebrow{display:flex;align-items:center;gap:8px;margin:0;color:#a5b4fc;font-size:11px;font-weight:700;letter-spacing:.16em}.brand-content h1{max-width:480px;margin:14px 0 0;font-size:clamp(36px,4vw,56px);line-height:1.06;letter-spacing:-.045em}.brand-copy{max-width:460px;margin:20px 0 0;color:#cbd5e1;font-size:14px;line-height:1.8}.brand-benefits{display:flex;flex-direction:column;gap:13px;margin:25px 0 0;padding:0;list-style:none;color:#e2e8f0;font-size:13px}.brand-benefits li{display:flex;align-items:center;gap:11px}.benefit-check{width:20px;height:20px;display:grid;place-items:center;border-radius:50%;background:#818cf333;color:#c7d2fe}.brand-copyright{position:relative;margin:0;color:#94a3b8;font-size:11px}
@media(max-width:900px){.brand-panel{display:none}}
</style>

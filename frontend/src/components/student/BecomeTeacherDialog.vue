<script setup lang="ts">
import { ref, watch } from 'vue'
import { GraduationCap, X } from 'lucide-vue-next'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: [] }>()
const expertise = ref('')
const motivation = ref('')
const notice = ref('')

watch(() => props.open, (open) => {
  if (open) {
    expertise.value = ''
    motivation.value = ''
    notice.value = ''
  }
})

function submit() {
  notice.value = 'Đăng ký giảng viên sẽ sớm khả dụng. Thông tin hiện chưa được gửi hoặc lưu.'
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="dialog-backdrop" @click.self="emit('close')" @keydown.esc="emit('close')">
      <section class="teacher-dialog" role="dialog" aria-modal="true" aria-labelledby="teacher-title">
        <button class="close-button" type="button" aria-label="Đóng" @click="emit('close')"><X :size="18" /></button>
        <span class="dialog-icon"><GraduationCap :size="22" /></span>
        <p class="eyebrow">CHIA SẺ ĐIỀU BẠN BIẾT</p>
        <h2 id="teacher-title">Trở thành giảng viên</h2>
        <p class="intro">Giúp cộng đồng CourseHub học thêm kỹ năng mới từ kinh nghiệm của bạn.</p>
        <form class="teacher-form" @submit.prevent="submit">
          <label>Lĩnh vực bạn muốn giảng dạy
            <input v-model="expertise" placeholder="Ví dụ: Thiết kế sản phẩm" required />
          </label>
          <label>Giới thiệu ngắn
            <textarea v-model="motivation" rows="3" placeholder="Chia sẻ kinh nghiệm của bạn..." required />
          </label>
          <button class="submit-button" type="submit">Gửi đăng ký</button>
          <p v-if="notice" class="notice" role="status">{{ notice }}</p>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.dialog-backdrop{position:fixed;z-index:50;inset:0;display:grid;place-items:center;padding:20px;background:#0f172a99;backdrop-filter:blur(4px)}.teacher-dialog{position:relative;width:min(100%,480px);padding:32px;border:1px solid #e2e8f0;border-radius:20px;background:#fff;box-shadow:0 30px 80px #02061740}.close-button{position:absolute;top:18px;right:18px;display:grid;place-items:center;padding:6px;border:0;background:transparent;color:#64748b;cursor:pointer}.dialog-icon{width:46px;height:46px;display:grid;place-items:center;border-radius:14px;background:#eef2ff;color:#4f46e5}.eyebrow{margin:18px 0 7px;color:#6366f1;font-size:10px;font-weight:800;letter-spacing:.14em}.teacher-dialog h2{margin:0;color:#0f172a;font-size:25px;letter-spacing:-.03em}.intro{margin:10px 0 0;color:#64748b;font-size:13px;line-height:1.6}.teacher-form{display:flex;flex-direction:column;gap:15px;margin-top:23px}.teacher-form label{display:flex;flex-direction:column;gap:8px;color:#334155;font-size:12px;font-weight:600}.teacher-form input,.teacher-form textarea{width:100%;padding:12px;border:1px solid #e2e8f0;border-radius:9px;outline:none;color:#0f172a;background:#fff;font:inherit;font-size:13px;resize:vertical}.teacher-form input{height:44px}.teacher-form input:focus,.teacher-form textarea:focus{border-color:#6366f1;box-shadow:0 0 0 4px #6366f11a}.submit-button{height:44px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font-weight:700;cursor:pointer}.notice{margin:0;padding:11px 12px;border-radius:9px;background:#eef2ff;color:#3730a3;font-size:12px;line-height:1.5}
</style>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, CheckCircle2, GraduationCap, X } from 'lucide-vue-next'
import { useTeacherRegistrationStore } from '../../stores/teacherRegistration'

const props = defineProps<{ open: boolean }>()
const emit = defineEmits<{ close: []; registered: [] }>()
const router = useRouter()
const store = useTeacherRegistrationStore()

const expertise = ref('')
const motivation = ref('')
const completed = ref(false)

const feeLabel = computed(() => {
  if (!store.config) return 'Đang kiểm tra mức phí...'
  if (store.config.feeAmount === 0) return 'Miễn phí (0 ₫)'
  return `${store.config.feeAmount.toLocaleString('vi-VN')} ${store.config.currency}`
})

watch(() => props.open, (open) => {
  if (open) {
    expertise.value = ''
    motivation.value = ''
    completed.value = false
    store.clearError()
    void store.loadConfig()
  }
})

async function submit() {
  if (store.pending) return
  const result = await store.register({
    expertise: expertise.value,
    motivation: motivation.value,
  })
  if (result) {
    completed.value = true
    emit('registered')
  }
}

async function openTeacherStudio() {
  emit('close')
  await router.push({ name: 'teacher-courses' })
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

        <template v-if="completed">
          <div class="success-box" role="status">
            <CheckCircle2 :size="20" />
            <div>
              <strong>Đăng ký thành công!</strong>
              <p>Tài khoản của bạn đã được nâng cấp lên vai trò Giảng viên. Bạn có thể bắt đầu tạo và quản lý khóa học ngay bây giờ.</p>
            </div>
          </div>
          <div class="dialog-footer">
            <button class="secondary-action" type="button" @click="emit('close')">Để sau</button>
            <button class="submit-button" type="button" @click="openTeacherStudio">
              Vào Teacher Studio <ArrowRight :size="16" />
            </button>
          </div>
        </template>

        <template v-else-if="store.config && !store.config.eligible">
          <p class="intro">Tài khoản của bạn hiện đã có quyền giảng viên ({{ store.config.currentRole }}).</p>
          <div class="dialog-footer">
            <button class="secondary-action" type="button" @click="emit('close')">Đóng</button>
            <button class="submit-button" type="button" @click="openTeacherStudio">
              Vào Teacher Studio <ArrowRight :size="16" />
            </button>
          </div>
        </template>

        <template v-else>
          <p class="intro">Giúp cộng đồng CourseHub học thêm kỹ năng mới từ kinh nghiệm của bạn.</p>
          <div class="fee-banner">
            <span>Phí đăng ký hiện tại</span>
            <strong>{{ feeLabel }}</strong>
          </div>
          <form class="teacher-form" @submit.prevent="submit">
            <label>Lĩnh vực bạn muốn giảng dạy
              <input
                v-model="expertise"
                maxlength="200"
                placeholder="Ví dụ: Thiết kế sản phẩm, Lập trình Web, Tiếng Anh IELTS"
                :disabled="store.pending || store.loadingConfig"
                required
              />
              <small v-if="store.fieldErrors.expertise" class="field-error">{{ store.fieldErrors.expertise }}</small>
            </label>
            <label>Giới thiệu ngắn
              <textarea
                v-model="motivation"
                rows="3"
                maxlength="1000"
                placeholder="Chia sẻ kinh nghiệm và định hướng giảng dạy của bạn..."
                :disabled="store.pending || store.loadingConfig"
                required
              />
              <small v-if="store.fieldErrors.motivation" class="field-error">{{ store.fieldErrors.motivation }}</small>
            </label>
            <p v-if="store.error" class="error-notice" role="alert">{{ store.error }}</p>
            <button class="submit-button" type="submit" :disabled="store.pending || store.loadingConfig">
              {{ store.pending ? 'Đang gửi đăng ký...' : 'Xác nhận đăng ký giảng viên' }}
            </button>
          </form>
        </template>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.dialog-backdrop{position:fixed;z-index:50;inset:0;display:grid;place-items:center;padding:20px;background:#0f172a99;backdrop-filter:blur(4px)}.teacher-dialog{position:relative;width:min(100%,480px);padding:32px;border:1px solid #e2e8f0;border-radius:20px;background:#fff;box-shadow:0 30px 80px #02061740}.close-button{position:absolute;top:18px;right:18px;display:grid;place-items:center;padding:6px;border:0;background:transparent;color:#64748b;cursor:pointer}.dialog-icon{width:46px;height:46px;display:grid;place-items:center;border-radius:14px;background:#eef2ff;color:#4f46e5}.eyebrow{margin:18px 0 7px;color:#6366f1;font-size:10px;font-weight:800;letter-spacing:.14em}.teacher-dialog h2{margin:0;color:#0f172a;font-size:25px;letter-spacing:-.03em}.intro{margin:10px 0 0;color:#64748b;font-size:13px;line-height:1.6}.fee-banner{display:flex;align-items:center;justify-content:space-between;margin-top:16px;padding:11px 14px;border:1px solid #c7d2fe;border-radius:11px;background:#eef2ff;font-size:13px;color:#334155}.fee-banner strong{color:#4338ca}.teacher-form{display:flex;flex-direction:column;gap:15px;margin-top:18px}.teacher-form label{display:flex;flex-direction:column;gap:7px;color:#334155;font-size:12px;font-weight:600}.teacher-form input,.teacher-form textarea{width:100%;padding:12px;border:1px solid #e2e8f0;border-radius:9px;outline:none;color:#0f172a;background:#fff;font:inherit;font-size:13px;resize:vertical}.teacher-form input{height:44px}.teacher-form input:focus,.teacher-form textarea:focus{border-color:#6366f1;box-shadow:0 0 0 4px #6366f11a}.field-error{color:#dc2626;font-size:11px;font-weight:500}.submit-button{display:inline-flex;align-items:center;justify-content:center;gap:8px;height:44px;padding:0 18px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font-size:13px;font-weight:700;cursor:pointer}.submit-button:disabled{opacity:.65;cursor:not-allowed}.secondary-action{height:44px;padding:0 16px;border:1px solid #e2e8f0;border-radius:9px;background:#fff;color:#475569;font-size:13px;font-weight:600;cursor:pointer}.error-notice{margin:0;padding:11px 12px;border:1px solid #fecaca;border-radius:9px;background:#fef2f2;color:#b91c1c;font-size:12px;line-height:1.5}.success-box{display:flex;align-items:flex-start;gap:12px;margin-top:18px;padding:14px;border:1px solid #bbf7d0;border-radius:12px;background:#f0fdf4;color:#15803d}.success-box strong{display:block;font-size:14px}.success-box p{margin:4px 0 0;color:#166534;font-size:12px;line-height:1.6}.dialog-footer{display:flex;justify-content:flex-end;gap:10px;margin-top:22px}
</style>

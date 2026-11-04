<script setup lang="ts">
import { ref, watch } from 'vue'
import { ArrowLeft, LockKeyhole, Mail, X } from 'lucide-vue-next'

const props = defineProps<{ open: boolean; initialEmail: string }>()
const emit = defineEmits<{ close: [] }>()
const mode = ref<'request' | 'reset'>('request')
const email = ref(props.initialEmail)
const resetCode = ref('')
const password = ref('')
const confirmPassword = ref('')
const notice = ref('')

watch(() => props.open, (open) => {
  if (open) {
    mode.value = 'request'
    email.value = props.initialEmail
    resetCode.value = ''
    password.value = ''
    confirmPassword.value = ''
    notice.value = ''
  }
})

function submit() {
  notice.value = 'Luồng đặt lại mật khẩu sẽ khả dụng khi Auth service hỗ trợ API này.'
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="dialog-backdrop" @click.self="emit('close')" @keydown.esc="emit('close')">
      <section class="reset-dialog" role="dialog" aria-modal="true" aria-labelledby="reset-title">
        <button class="close-button" type="button" aria-label="Đóng" @click="emit('close')"><X :size="18" /></button>
        <button v-if="mode === 'reset'" class="back-button" type="button" @click="mode = 'request'; notice = ''"><ArrowLeft :size="15" /> Quay lại</button>
        <span class="dialog-icon"><LockKeyhole :size="21" /></span>
        <h2 id="reset-title">{{ mode === 'request' ? 'Quên mật khẩu?' : 'Đặt lại mật khẩu' }}</h2>
        <p v-if="mode === 'request'">Nhập email tài khoản. Bạn có thể hoàn tất bước này khi tính năng được kết nối.</p>
        <p v-else>Nhập mã đặt lại và mật khẩu mới của bạn.</p>

        <form class="reset-form" @submit.prevent="submit">
          <label v-if="mode === 'request'">Email
            <span class="field-wrap"><Mail :size="16" /><input v-model="email" type="email" autocomplete="email" placeholder="ban@email.com" required /></span>
          </label>
          <template v-else>
            <label>Mã đặt lại<input v-model="resetCode" class="plain-input" placeholder="Nhập mã trong email" required /></label>
            <label>Mật khẩu mới<input v-model="password" class="plain-input" type="password" autocomplete="new-password" required /></label>
            <label>Xác nhận mật khẩu<input v-model="confirmPassword" class="plain-input" type="password" autocomplete="new-password" required /></label>
          </template>
          <button class="submit-button" type="submit">{{ mode === 'request' ? 'Gửi liên kết đặt lại' : 'Cập nhật mật khẩu' }}</button>
          <button v-if="mode === 'request'" class="mode-link" type="button" @click="mode = 'reset'; notice = ''">Tôi đã có mã đặt lại</button>
          <p v-if="notice" class="notice" role="status">{{ notice }}</p>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.dialog-backdrop{position:fixed;z-index:50;inset:0;display:grid;place-items:center;padding:20px;background:#0f172a99;backdrop-filter:blur(4px)}.reset-dialog{position:relative;width:min(100%,440px);padding:32px;border:1px solid #e2e8f0;border-radius:20px;background:#fff;box-shadow:0 30px 80px #02061740}.close-button,.back-button{display:flex;align-items:center;gap:6px;border:0;background:transparent;color:#64748b;cursor:pointer}.close-button{position:absolute;top:18px;right:18px;padding:6px}.back-button{margin:-4px 0 18px;padding:0;font-size:12px}.dialog-icon{width:44px;height:44px;display:grid;place-items:center;border-radius:13px;background:#eef2ff;color:#4f46e5}.reset-dialog h2{margin:18px 0 8px;color:#0f172a;font-size:24px;letter-spacing:-.03em}.reset-dialog>p{margin:0;color:#64748b;font-size:13px;line-height:1.6}.reset-form{display:flex;flex-direction:column;gap:15px;margin-top:23px}.reset-form label{display:flex;flex-direction:column;gap:8px;color:#334155;font-size:12px;font-weight:600}.field-wrap{position:relative}.field-wrap svg{position:absolute;left:13px;top:14px;color:#94a3b8}.field-wrap input,.plain-input{width:100%;height:44px;padding:0 13px;border:1px solid #e2e8f0;border-radius:9px;outline:none;color:#0f172a;background:#fff;font:inherit}.field-wrap input{padding-left:40px}.field-wrap input:focus,.plain-input:focus{border-color:#6366f1;box-shadow:0 0 0 4px #6366f11a}.submit-button{height:44px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font-weight:700;cursor:pointer}.mode-link{border:0;background:transparent;color:#4f46e5;font-weight:600;cursor:pointer}.notice{margin:0;padding:11px 12px;border-radius:9px;background:#eef2ff;color:#3730a3;font-size:12px;line-height:1.5}
</style>

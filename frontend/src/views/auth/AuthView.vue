<script setup lang="ts">
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowLeft, ArrowRight, BookOpen, Eye, EyeOff, LockKeyhole, Mail } from 'lucide-vue-next'
import AuthBrandPanel from '../../components/auth/AuthBrandPanel.vue'
import ForgotPasswordDialog from '../../components/auth/ForgotPasswordDialog.vue'
import { useAuthStore } from '../../stores/auth'

type FormStep = 'email' | 'login' | 'register'

const router = useRouter()
const auth = useAuthStore()
const step = ref<FormStep>('email')
const email = ref('')
const firstName = ref('')
const lastName = ref('')
const password = ref('')
const confirmPassword = ref('')
const showPassword = ref(false)
const showConfirmPassword = ref(false)
const forgotOpen = ref(false)
const socialNotice = ref('')
const localError = ref('')

const heading = computed(() => {
  if (step.value === 'email') return 'Bắt đầu hành trình học tập'
  return step.value === 'login' ? 'Chào mừng bạn trở lại' : 'Tạo tài khoản CourseHub'
})
const description = computed(() => {
  if (step.value === 'email') return 'Nhập email để tiếp tục hoặc tạo tài khoản mới.'
  return step.value === 'login'
    ? 'Đăng nhập để tiếp tục học hỏi và phát triển.'
    : 'Tạo tài khoản để bắt đầu hành trình học tập của bạn.'
})
const passwordType = computed(() => showPassword.value ? 'text' : 'password')
const confirmPasswordType = computed(() => showConfirmPassword.value ? 'text' : 'password')

function resetFeedback() {
  localError.value = ''
  socialNotice.value = ''
  auth.clearError()
}

async function continueWithEmail() {
  resetFeedback()
  const result = await auth.checkEmail(email.value.trim())
  if (!result) return
  email.value = result.email
  step.value = result.nextStep === 'LOGIN' ? 'login' : 'register'
}

function changeEmail() {
  step.value = 'email'
  password.value = ''
  confirmPassword.value = ''
  resetFeedback()
}

async function submitLogin() {
  resetFeedback()
  if (await auth.signIn(email.value, password.value)) {
    await router.replace('/student/overview')
  }
}

async function submitRegistration() {
  resetFeedback()
  if (password.value !== confirmPassword.value) {
    localError.value = 'Mật khẩu xác nhận chưa khớp.'
    return
  }
  if (password.value.length < 8 || new TextEncoder().encode(password.value).length > 72) {
    localError.value = 'Mật khẩu cần có từ 8 đến 72 byte UTF-8.'
    return
  }
  if (!/\p{Lu}/u.test(password.value) || !/[\p{P}\p{S}]/u.test(password.value)) {
    localError.value = 'Mật khẩu cần có ít nhất một chữ hoa và một ký tự đặc biệt.'
    return
  }

  const success = await auth.signUp({
    email: email.value,
    firstName: firstName.value.trim(),
    lastName: lastName.value.trim(),
    password: password.value,
  })

  if (success) {
    await router.replace('/student/overview')
  } else if (auth.errorCode === 'EMAIL_ALREADY_EXISTS') {
    step.value = 'login'
  }
}

function showGoogleNotice() {
  resetFeedback()
  socialNotice.value = 'Đăng nhập bằng Google sẽ sớm khả dụng. Khi được kết nối, bạn có thể dùng Google mà không cần tạo mật khẩu CourseHub.'
}
</script>

<template>
  <main class="auth-shell">
    <AuthBrandPanel />

    <section class="form-panel">
      <RouterLink class="mobile-logo" to="/" aria-label="CourseHub, về trang chủ">
        <span class="mobile-logo-mark"><BookOpen :size="20" /></span><span>CourseHub</span>
      </RouterLink>

      <div class="auth-wrap">
        <header class="welcome">
          <p class="welcome-label"><BookOpen :size="16" /> COURSEHUB</p>
          <h1>{{ heading }}</h1>
          <p>{{ description }}</p>
        </header>

        <section class="auth-card" aria-live="polite">
          <button v-if="step !== 'email'" class="back-link" type="button" @click="changeEmail">
            <ArrowLeft :size="15" /> Đổi email
          </button>

          <form v-if="step === 'email'" class="form-stack" @submit.prevent="continueWithEmail">
            <label for="email">Địa chỉ email</label>
            <span class="input-wrap"><Mail :size="16" /><input id="email" v-model="email" type="email" autocomplete="email" maxlength="254" placeholder="ban@email.com" required /></span>
            <p v-if="auth.fieldErrors.email" class="field-error">{{ auth.fieldErrors.email }}</p>
            <p v-if="auth.error" class="error-message" role="alert">{{ auth.error }}</p>
            <button class="primary-btn" type="submit" :disabled="auth.pending">
              <span>{{ auth.pending ? 'Đang kiểm tra…' : 'Tiếp tục' }}</span><ArrowRight v-if="!auth.pending" :size="16" />
            </button>
            <div class="divider"><span>hoặc</span></div>
            <button class="social-btn" type="button" @click="showGoogleNotice"><b class="google-mark">G</b> Tiếp tục với Google</button>
            <p v-if="socialNotice" class="notice-message" role="status">{{ socialNotice }}</p>
          </form>

          <form v-else-if="step === 'login'" class="form-stack" @submit.prevent="submitLogin">
            <label for="login-email">Địa chỉ email</label>
            <span class="input-wrap"><Mail :size="16" /><input id="login-email" v-model="email" type="email" autocomplete="email" maxlength="254" required /></span>

            <label for="login-password">Mật khẩu</label>
            <span class="input-wrap"><LockKeyhole :size="16" /><input id="login-password" v-model="password" :type="passwordType" autocomplete="current-password" placeholder="Nhập mật khẩu" required /><button class="icon-btn" type="button" :aria-label="showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'" @click="showPassword = !showPassword"><EyeOff v-if="showPassword" :size="16" /><Eye v-else :size="16" /></button></span>
            <p v-if="auth.fieldErrors.password" class="field-error">{{ auth.fieldErrors.password }}</p>

            <div class="form-row"><span /> <button class="link-btn" type="button" @click="forgotOpen = true">Quên mật khẩu?</button></div>
            <p v-if="auth.error" class="error-message" role="alert">{{ auth.error }}</p>
            <button class="primary-btn" type="submit" :disabled="auth.pending"><span>{{ auth.pending ? 'Đang đăng nhập…' : 'Đăng nhập' }}</span><ArrowRight v-if="!auth.pending" :size="16" /></button>

          </form>

          <form v-else class="form-stack signup-form" @submit.prevent="submitRegistration">
            <div class="two-col">
              <div><label for="first-name">Tên</label><input id="first-name" v-model="firstName" class="plain-input" autocomplete="given-name" maxlength="100" placeholder="An" required /><p v-if="auth.fieldErrors.firstName" class="field-error">{{ auth.fieldErrors.firstName }}</p></div>
              <div><label for="last-name">Họ</label><input id="last-name" v-model="lastName" class="plain-input" autocomplete="family-name" maxlength="100" placeholder="Nguyễn" required /><p v-if="auth.fieldErrors.lastName" class="field-error">{{ auth.fieldErrors.lastName }}</p></div>
            </div>
            <label for="register-email">Địa chỉ email</label>
            <span class="input-wrap"><Mail :size="16" /><input id="register-email" v-model="email" type="email" autocomplete="email" maxlength="254" required /></span>

            <label for="register-password">Mật khẩu</label>
            <span class="input-wrap"><LockKeyhole :size="16" /><input id="register-password" v-model="password" :type="passwordType" autocomplete="new-password" placeholder="Ít nhất 8 ký tự" required /><button class="icon-btn" type="button" :aria-label="showPassword ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'" @click="showPassword = !showPassword"><EyeOff v-if="showPassword" :size="16" /><Eye v-else :size="16" /></button></span>
            <p class="helper-text">Tối thiểu 8 ký tự, gồm chữ hoa và ký tự đặc biệt.</p>
            <p v-if="auth.fieldErrors.password" class="field-error">{{ auth.fieldErrors.password }}</p>

            <label for="confirm-password">Xác nhận mật khẩu</label>
            <span class="input-wrap"><LockKeyhole :size="16" /><input id="confirm-password" v-model="confirmPassword" :type="confirmPasswordType" autocomplete="new-password" placeholder="Nhập lại mật khẩu" required /><button class="icon-btn" type="button" :aria-label="showConfirmPassword ? 'Ẩn xác nhận mật khẩu' : 'Hiện xác nhận mật khẩu'" @click="showConfirmPassword = !showConfirmPassword"><EyeOff v-if="showConfirmPassword" :size="16" /><Eye v-else :size="16" /></button></span>

            <p v-if="localError" class="error-message" role="alert">{{ localError }}</p>
            <p v-if="auth.error" class="error-message" role="alert">{{ auth.error }}</p>
            <button class="primary-btn" type="submit" :disabled="auth.pending"><span>{{ auth.pending ? 'Đang tạo tài khoản…' : 'Tạo tài khoản' }}</span><ArrowRight v-if="!auth.pending" :size="16" /></button>
            <p class="terms-note">Bằng việc tiếp tục, bạn đồng ý với Điều khoản dịch vụ và Chính sách quyền riêng tư của CourseHub.</p>
          </form>
        </section>

        <p v-if="step !== 'email'" class="switch-copy">
          {{ step === 'register' ? 'Email chưa đúng?' : 'Muốn dùng email khác?' }}
          <button type="button" @click="changeEmail">Đổi email</button>
        </p>
        <p class="legal-copy">Học thêm điều mới, từng bước một.</p>
      </div>
    </section>

    <ForgotPasswordDialog :open="forgotOpen" :initial-email="email" @close="forgotOpen = false" />
  </main>
</template>

<style scoped>
.auth-shell{min-height:100vh;display:grid;grid-template-columns:minmax(420px,.92fr) 1.08fr;background:#f8fafc}.form-panel{position:relative;display:flex;min-height:100vh;align-items:center;justify-content:center;padding:48px 24px}.auth-wrap{width:min(100%,440px)}.mobile-logo{display:none}.welcome{margin-bottom:25px}.welcome-label{display:flex;align-items:center;gap:8px;margin:0 0 17px;color:#4f46e5;font-size:11px;font-weight:800;letter-spacing:.14em}.welcome h1{margin:0;color:#0f172a;font-size:clamp(27px,3vw,34px);line-height:1.12;letter-spacing:-.04em}.welcome>p:last-child{margin:10px 0 0;color:#64748b;font-size:14px;line-height:1.6}.auth-card{padding:30px;border:1px solid #e2e8f0;border-radius:18px;background:#fff;box-shadow:0 20px 50px -30px #0f172a59}.back-link{display:flex;align-items:center;gap:7px;margin:0 0 18px;padding:0;border:0;background:transparent;color:#64748b;font-size:12px;font-weight:600;cursor:pointer}.form-stack{display:flex;flex-direction:column;gap:11px}.form-stack>label,.two-col label{color:#334155;font-size:12px;font-weight:700}.input-wrap{position:relative;display:flex;align-items:center}.input-wrap>svg{position:absolute;left:13px;color:#94a3b8;pointer-events:none}.input-wrap input,.plain-input{width:100%;height:44px;padding:0 42px;border:1px solid #e2e8f0;border-radius:9px;outline:none;color:#0f172a;background:#fff;font:inherit;font-size:13px;transition:border-color .2s,box-shadow .2s}.plain-input{padding:0 13px;margin-top:8px}.input-wrap input:focus,.plain-input:focus{border-color:#6366f1;box-shadow:0 0 0 4px #6366f11a}.input-wrap input::placeholder,.plain-input::placeholder{color:#94a3b8}.icon-btn{position:absolute;right:10px;display:grid;place-items:center;padding:5px;border:0;background:transparent;color:#94a3b8;cursor:pointer}.form-row{display:flex;justify-content:space-between;margin-top:-1px}.link-btn,.switch-copy button{padding:0;border:0;background:transparent;color:#4f46e5;font:inherit;font-size:12px;font-weight:600;cursor:pointer}.primary-btn{display:flex;align-items:center;justify-content:center;gap:9px;min-height:44px;margin-top:5px;border:0;border-radius:9px;background:#4f46e5;color:#fff;font:inherit;font-size:13px;font-weight:700;cursor:pointer;box-shadow:0 8px 18px #4f46e533;transition:background .2s,transform .2s}.primary-btn:hover:not(:disabled){background:#4338ca;transform:translateY(-1px)}.primary-btn:disabled{opacity:.65;cursor:wait}.divider{position:relative;margin:8px 0 2px;text-align:center;color:#94a3b8;font-size:11px}.divider:before{position:absolute;inset:50% 0 auto;border-top:1px solid #e2e8f0;content:''}.divider span{position:relative;padding:0 12px;background:#fff}.social-row{display:grid;grid-template-columns:1fr 1fr;gap:10px}.social-btn{display:flex;align-items:center;justify-content:center;gap:8px;height:40px;border:1px solid #e2e8f0;border-radius:8px;background:#fff;color:#334155;font:inherit;font-size:12px;font-weight:600;cursor:pointer}.social-btn:hover{background:#f8fafc}.google-mark{color:#4285f4;font-size:17px}.two-col{display:grid;grid-template-columns:1fr 1fr;gap:12px}.two-col>div{min-width:0}.signup-form{gap:10px}.helper-text,.terms-note{margin:-5px 0 0;color:#64748b;font-size:10px;line-height:1.5}.terms-note{margin:0;text-align:center}.field-error{margin:-6px 0 0;color:#b91c1c;font-size:11px;line-height:1.4}.error-message,.notice-message{margin:0;padding:10px 12px;border-radius:8px;font-size:12px;line-height:1.5}.error-message{background:#fef2f2;color:#b91c1c}.notice-message{background:#eef2ff;color:#3730a3}.switch-copy{margin:20px 0 0;text-align:center;color:#64748b;font-size:12px}.switch-copy button{margin-left:4px}.legal-copy{margin:16px 0 0;text-align:center;color:#94a3b8;font-size:11px}
@media(max-width:900px){.auth-shell{display:block}.form-panel{min-height:100vh;padding:32px 20px}.mobile-logo{display:flex;align-items:center;gap:10px;margin:0 auto 32px;color:#0f172a;text-decoration:none;font-size:19px;font-weight:700}.mobile-logo-mark{width:38px;height:38px;display:grid;place-items:center;border-radius:11px;background:#eef2ff;color:#4f46e5}.auth-wrap{max-width:440px}}
@media(max-width:520px){.auth-card{padding:24px 20px}.form-panel{align-items:flex-start;padding-top:32px}.two-col{gap:9px}.welcome h1{font-size:28px}}
</style>

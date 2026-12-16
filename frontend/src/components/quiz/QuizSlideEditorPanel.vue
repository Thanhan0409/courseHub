<script setup lang="ts">
import { computed, ref } from 'vue'
import {
  Check,
  Copy,
  ImagePlus,
  MapPin,
  Plus,
  Trash2,
  X,
  Zap,
} from 'lucide-vue-next'
import {
  PRESET_LOCATIONS,
  PRESET_MEDIA_GALLERY,
  SLIDE_TYPE_META,
  TIME_LIMIT_OPTIONS,
  VOICE_OPTIONS,
} from '../../data/mock-quizzes'
import type { QuizSlide, QuizSlideType } from '../../models/quiz'

const props = defineProps<{
  slide: QuizSlide
  slideNumber: number
}>()

const emit = defineEmits<{
  update: [slide: QuizSlide]
  duplicate: []
  delete: []
}>()

const mediaPickerOpen = ref(false)
const showUnitInput = ref(Boolean(props.slide.rangeUnit))
const showFunFactMedia = ref(Boolean(props.slide.funFactMediaUrl))
const fileInputRef = ref<HTMLInputElement | null>(null)
const aiToast = ref('')

const slideTypeEntries = Object.entries(SLIDE_TYPE_META) as Array<
  [QuizSlideType, { title: string; subtitle: string }]
>

const rangeTickBars = computed(() => {
  const count = 40
  const min = props.slide.rangeMin
  const max = props.slide.rangeMax > min ? props.slide.rangeMax : min + 10
  const target = props.slide.rangeCorrectValue ?? min + (max - min) * 0.25
  const ratio = Math.max(0, Math.min(1, (target - min) / (max - min)))
  const activeIndex = Math.round(ratio * (count - 1))
  return Array.from({ length: count }, (_, idx) => ({
    idx,
    tall: idx === 0 || idx === count - 1 || idx === Math.floor(count / 2),
    active: idx <= activeIndex,
  }))
})

function patchSlide(patch: Partial<QuizSlide>) {
  emit('update', { ...props.slide, ...patch })
}

function showAiFeedback(message: string) {
  aiToast.value = message
  window.setTimeout(() => {
    if (aiToast.value === message) aiToast.value = ''
  }, 2200)
}

function updateFalseAnswer(index: number, value: string) {
  const next = [...props.slide.falseAnswers]
  next[index] = value
  patchSlide({ falseAnswers: next })
}

function toggleCheckboxCorrect(optionId: string) {
  const next = props.slide.checkboxOptions.map((opt) =>
    opt.id === optionId ? { ...opt, isCorrect: !opt.isCorrect } : opt,
  )
  patchSlide({ checkboxOptions: next })
}

function updateCheckboxText(optionId: string, text: string) {
  const next = props.slide.checkboxOptions.map((opt) =>
    opt.id === optionId ? { ...opt, text } : opt,
  )
  patchSlide({ checkboxOptions: next })
}

function updateReorderItem(index: number, text: string) {
  const next = [...props.slide.reorderItems]
  next[index] = text
  patchSlide({ reorderItems: next })
}

function updateAcceptedAnswer(index: number, text: string) {
  const next = [...props.slide.acceptedAnswers]
  next[index] = text
  patchSlide({ acceptedAnswers: next })
}

function addAcceptedAnswer() {
  patchSlide({ acceptedAnswers: [...props.slide.acceptedAnswers, ''] })
}

function removeAcceptedAnswer(index: number) {
  if (props.slide.acceptedAnswers.length <= 1) return
  patchSlide({
    acceptedAnswers: props.slide.acceptedAnswers.filter((_, idx) => idx !== index),
  })
}

function handleRangeNumber(field: 'rangeCorrectValue' | 'rangeMin' | 'rangeMax', raw: string) {
  if (field === 'rangeCorrectValue') {
    const parsed = raw.trim() === '' ? null : Number(raw)
    patchSlide({ rangeCorrectValue: Number.isNaN(parsed) ? null : parsed })
    return
  }
  const parsed = Number(raw)
  if (!Number.isNaN(parsed)) {
    patchSlide({ [field]: parsed })
  }
}

function handleFileUpload(event: Event) {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  const reader = new FileReader()
  reader.onload = () => {
    if (typeof reader.result === 'string') {
      patchSlide({ mediaUrl: reader.result, mediaAlt: file.name })
      mediaPickerOpen.value = false
    }
  }
  reader.readAsDataURL(file)
  input.value = ''
}

function selectPresetMedia(url: string, label: string) {
  patchSlide({ mediaUrl: url, mediaAlt: label })
  mediaPickerOpen.value = false
}

function handlePinpointClick(event: MouseEvent) {
  if (props.slide.type !== 'pinpoint' || !props.slide.mediaUrl) return
  const target = event.currentTarget as HTMLElement
  const rect = target.getBoundingClientRect()
  const x = Math.round(((event.clientX - rect.left) / rect.width) * 100)
  const y = Math.round(((event.clientY - rect.top) / rect.height) * 100)
  patchSlide({
    pinpointTarget: {
      x: Math.max(4, Math.min(96, x)),
      y: Math.max(4, Math.min(96, y)),
    },
  })
}

function handleMapClick(event: MouseEvent) {
  if (props.slide.type !== 'location') return
  const target = event.currentTarget as HTMLElement
  const rect = target.getBoundingClientRect()
  const x = Math.round(((event.clientX - rect.left) / rect.width) * 100)
  const y = Math.round(((event.clientY - rect.top) / rect.height) * 100)
  patchSlide({
    locationTarget: {
      label: props.slide.locationTarget?.label || `Tọa độ (${x}%, ${y}%)`,
      x: Math.max(4, Math.min(96, x)),
      y: Math.max(4, Math.min(96, y)),
    },
  })
}

function generateAiForField(field: 'media' | 'question' | 'answer' | 'funFact' | 'all') {
  const sampleMedia = PRESET_MEDIA_GALLERY[(props.slideNumber - 1) % PRESET_MEDIA_GALLERY.length]

  if (field === 'media') {
    patchSlide({
      mediaUrl: sampleMedia?.url ?? null,
      mediaAlt: sampleMedia?.label ?? 'Ảnh minh họa AI',
    })
    showAiFeedback('AI đã chọn ảnh minh họa phù hợp!')
    return
  }

  if (field === 'funFact') {
    patchSlide({
      funFact: 'Sự thật thú vị: Việc kết hợp hình ảnh minh họa và câu hỏi tương tác giúp tăng 40% tốc độ ghi nhớ kiến thức.',
    })
    showAiFeedback('AI đã tạo nội dung Sự thật thú vị!')
    return
  }

  if (field === 'question') {
    const sampleByType: Record<QuizSlideType, string> = {
      buttons: 'Trong phát triển web hiện đại, giao thức nào giúp bảo mật dữ liệu truyền tải giữa trình duyệt và máy chủ?',
      checkboxes: 'Chọn những đặc điểm nổi bật của Vue 3 Composition API:',
      reorder: 'Sắp xếp các bước chuẩn trong quy trình xây dựng một tính năng mới trên CourseHub:',
      range: 'Một năm nhuận có tổng cộng bao nhiêu ngày? (Thang 350 – 380)',
      location: 'Hãy ghim vị trí Thủ đô Hà Nội trên bản đồ!',
      pinpoint: 'Hãy chấm điểm chính xác vào vị trí trọng tâm trên hình ảnh minh họa!',
      'type-answer': 'Viết tắt của Cascading Style Sheets là gì?',
      info: 'Kiến thức nhanh: Chia nhỏ bài học thành các slide câu hỏi ngắn giúp học viên duy trì sự tập trung cao hơn.',
    }
    patchSlide({ question: sampleByType[props.slide.type] })
    showAiFeedback('AI đã gợi ý câu hỏi mẫu!')
    return
  }

  if (field === 'answer' || field === 'all') {
    const basePatch: Partial<QuizSlide> =
      field === 'all'
        ? {
            mediaUrl: props.slide.mediaUrl ?? sampleMedia?.url ?? null,
            mediaAlt: props.slide.mediaAlt || (sampleMedia?.label ?? 'Ảnh minh họa AI'),
            funFact:
              props.slide.funFact ||
              'Gợi ý AI: Bạn có thể bấm nút Xem trước ở thanh trên cùng để thử trải nghiệm ngay góc nhìn học viên!',
          }
        : {}

    switch (props.slide.type) {
      case 'buttons':
        patchSlide({
          ...basePatch,
          question:
            props.slide.question ||
            'Giao thức nào giúp mã hóa và bảo mật dữ liệu truyền tải trên Web?',
          correctAnswer: 'HTTPS',
          falseAnswers: ['FTP', 'SMTP', 'Telnet'],
        })
        break
      case 'checkboxes':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Chọn các lợi ích chính của TypeScript trong dự án Vue 3:',
          checkboxOptions: [
            { id: `${props.slide.id}-ai1`, text: 'Phát hiện lỗi kiểu dữ liệu ngay lúc viết code', isCorrect: true },
            { id: `${props.slide.id}-ai2`, text: 'Gợi ý mã nguồn (IntelliSense) thông minh hơn', isCorrect: true },
            { id: `${props.slide.id}-ai3`, text: 'Thay thế hoàn toàn HTML và CSS', isCorrect: false },
            { id: `${props.slide.id}-ai4`, text: 'Dễ dàng tái cấu trúc mã nguồn lớn', isCorrect: true },
          ],
        })
        break
      case 'reorder':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Sắp xếp quy trình làm việc Git chuẩn theo đúng thứ tự:',
          reorderItems: ['Tạo nhánh tính năng mới', 'Viết code & kiểm thử', 'Commit & Push lên remote', 'Mở Pull Request để review'],
        })
        break
      case 'range':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Nước tinh khiết sôi ở bao nhiêu độ C ở áp suất chuẩn?',
          rangeMin: 0,
          rangeMax: 150,
          rangeCorrectValue: 100,
          rangeUnit: '°C',
        })
        showUnitInput.value = true
        break
      case 'pinpoint':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Chấm điểm vào vị trí trung tâm của biểu tượng minh họa!',
          mediaUrl: props.slide.mediaUrl ?? sampleMedia?.url ?? null,
          pinpointTarget: { x: 50, y: 54 },
        })
        break
      case 'location':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Ghim vị trí Thủ đô Hà Nội trên bản đồ thế giới!',
          locationTarget: { label: 'Hà Nội, Việt Nam', x: 75, y: 44 },
        })
        break
      case 'type-answer':
        patchSlide({
          ...basePatch,
          question: props.slide.question || 'Công cụ build frontend siêu nhanh đang dùng trong dự án CourseHub tên là gì?',
          acceptedAnswers: ['Vite', 'vite'],
        })
        break
      case 'info':
        patchSlide({
          ...basePatch,
          question:
            props.slide.question ||
            'Ghi nhớ: Slide thông tin không tính điểm nhưng rất hiệu quả để giới thiệu chủ đề mới hoặc giải thích kiến thức nền.',
        })
        break
    }
    showAiFeedback(
      field === 'all' ? 'AI đã tự động hoàn thành toàn bộ slide!' : 'AI đã gợi ý bộ đáp án mẫu!',
    )
  }
}
</script>

<template>
  <div class="editor-split">
    <!-- Left Media Column matching Figma image 3-9, 11 -->
    <div class="editor-media-col">
      <input
        ref="fileInputRef"
        type="file"
        accept="image/*"
        class="d-none"
        @change="handleFileUpload"
      />

      <!-- Interactive Map Canvas for Location slide -->
      <div
        v-if="slide.type === 'location'"
        class="media-box map-canvas"
        @click="handleMapClick"
      >
        <svg viewBox="0 0 800 460" class="stylized-map" aria-label="Bản đồ thế giới tương tác">
          <rect width="800" height="460" fill="#174a5b" />
          <!-- Stylized continents -->
          <path d="M60 110 L210 90 L255 155 L215 215 L155 210 L110 175 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          <path d="M210 235 L285 250 L295 360 L240 420 L210 340 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          <path d="M355 95 L465 90 L480 165 L390 170 L350 140 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          <path d="M375 180 L485 185 L505 320 L440 375 L390 300 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          <path d="M475 95 L695 100 L725 225 L625 265 L545 235 L495 170 Z" fill="#4aa48f" stroke="#0d2f3a" stroke-width="3" />
          <path d="M640 300 L745 310 L735 390 L655 380 Z" fill="#3a8b87" stroke="#0d2f3a" stroke-width="3" />
          <!-- Grid lines -->
          <line x1="0" y1="230" x2="800" y2="230" stroke="rgba(255,255,255,0.12)" stroke-dasharray="6 6" />
          <line x1="400" y1="0" x2="400" y2="460" stroke="rgba(255,255,255,0.12)" stroke-dasharray="6 6" />
        </svg>

        <div
          v-if="slide.locationTarget"
          class="pin-marker"
          :style="{ left: `${slide.locationTarget.x}%`, top: `${slide.locationTarget.y}%` }"
        >
          <MapPin :size="28" fill="#FF6790" color="#0B1618" />
          <span class="pin-tag">{{ slide.locationTarget.label }}</span>
        </div>

        <div class="map-hint">Nhấn vào bất kỳ vị trí nào trên bản đồ để ghim đáp án đúng</div>
      </div>

      <!-- Standard / Pinpoint Media Box -->
      <div
        v-else
        class="media-box"
        :class="{ 'has-media': Boolean(slide.mediaUrl), 'pinpoint-mode': slide.type === 'pinpoint' && Boolean(slide.mediaUrl) }"
        @click="handlePinpointClick"
      >
        <template v-if="slide.mediaUrl">
          <img :src="slide.mediaUrl" :alt="slide.mediaAlt || 'Ảnh minh họa câu hỏi'" class="media-preview-img" />

          <div
            v-if="slide.type === 'pinpoint' && slide.pinpointTarget"
            class="pin-marker"
            :style="{ left: `${slide.pinpointTarget.x}%`, top: `${slide.pinpointTarget.y}%` }"
          >
            <MapPin :size="28" fill="#00A76D" color="#0B1618" />
            <span class="pin-tag">Điểm đúng ({{ slide.pinpointTarget.x }}%, {{ slide.pinpointTarget.y }}%)</span>
          </div>

          <div v-if="slide.type === 'pinpoint'" class="map-hint">
            Nhấn trực tiếp lên ảnh để đặt điểm đáp án đúng
          </div>

          <div class="media-overlay-actions" @click.stop>
            <button type="button" class="media-small-btn" @click="mediaPickerOpen = !mediaPickerOpen">
              <ImagePlus :size="14" /> Đổi ảnh
            </button>
            <button
              type="button"
              class="media-small-btn danger"
              @click="patchSlide({ mediaUrl: null, mediaAlt: '', pinpointTarget: null })"
            >
              <X :size="14" /> Gỡ ảnh
            </button>
          </div>
        </template>

        <div v-else class="media-empty-state">
          <button
            type="button"
            class="add-media-btn"
            @click="mediaPickerOpen = !mediaPickerOpen"
          >
            Thêm phương tiện
          </button>
          <button
            type="button"
            class="media-ai-link"
            @click="generateAiForField('media')"
          >
            <Zap :size="14" fill="currentColor" />
            <span>Tạo bằng AI</span>
          </button>
        </div>

        <!-- Media Picker Drawer -->
        <div v-if="mediaPickerOpen" class="media-picker-popover" @click.stop>
          <div class="media-picker-head">
            <strong>Chọn hình ảnh minh họa</strong>
            <button type="button" class="picker-close-x" @click="mediaPickerOpen = false">
              <X :size="15" />
            </button>
          </div>

          <button type="button" class="upload-local-btn" @click="fileInputRef?.click()">
            <ImagePlus :size="16" />
            <span>Tải ảnh từ máy tính</span>
          </button>

          <p class="gallery-caption">Hoặc chọn nhanh từ thư viện mẫu:</p>
          <div class="preset-gallery">
            <button
              v-for="item in PRESET_MEDIA_GALLERY"
              :key="item.id"
              type="button"
              class="preset-thumb"
              @click="selectPresetMedia(item.url, item.label)"
            >
              <img :src="item.url" :alt="item.label" />
              <span>{{ item.label }}</span>
            </button>
          </div>
        </div>
      </div>
    </div>

    <!-- Right Form Column matching Figma image 3-9, 11 -->
    <div class="editor-form-col">
      <div v-if="aiToast" class="ai-toast">
        <Zap :size="14" fill="currentColor" />
        <span>{{ aiToast }}</span>
      </div>

      <div class="form-card-shell">
        <!-- Question / Text Block -->
        <div class="tabbed-section">
          <div class="tab-bar">
            <span class="tab-pill cyan">{{ slide.type === 'info' ? 'Nội dung' : 'Câu hỏi' }}</span>
            <button
              v-if="slide.type !== 'info'"
              type="button"
              class="inline-ai-btn"
              @click="generateAiForField('question')"
            >
              <Zap :size="12" fill="currentColor" /> Tạo bằng AI
            </button>
          </div>
          <div class="tab-box cyan-border">
            <textarea
              :value="slide.question"
              rows="3"
              placeholder="Bắt buộc"
              class="cream-textarea"
              @input="patchSlide({ question: ($event.target as HTMLTextAreaElement).value })"
            />
          </div>
        </div>

        <!-- TYPE 1: BUTTONS (Figma image 3) -->
        <template v-if="slide.type === 'buttons'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Đáp án đúng</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box green-bg">
              <input
                :value="slide.correctAnswer"
                type="text"
                placeholder="Bắt buộc"
                class="cream-input"
                @input="patchSlide({ correctAnswer: ($event.target as HTMLInputElement).value })"
              />
            </div>
          </div>

          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill pink">Đáp án sai</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box pink-bg stacked-inputs">
              <input
                v-for="(ans, idx) in slide.falseAnswers"
                :key="idx"
                :value="ans"
                type="text"
                :placeholder="idx === 0 ? 'Bắt buộc' : 'Tùy chọn'"
                class="cream-input"
                @input="updateFalseAnswer(idx, ($event.target as HTMLInputElement).value)"
              />
            </div>
          </div>
        </template>

        <!-- TYPE 2: CHECKBOXES (Figma image 5) -->
        <template v-else-if="slide.type === 'checkboxes'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill dark">Chọn (các) đáp án đúng</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box dark-bg stacked-inputs">
              <div
                v-for="(opt, idx) in slide.checkboxOptions"
                :key="opt.id"
                class="checkbox-row"
              >
                <button
                  type="button"
                  class="cb-status-btn"
                  :class="opt.isCorrect ? 'is-true' : 'is-false'"
                  :aria-label="opt.isCorrect ? 'Đang là đáp án đúng' : 'Đang là đáp án sai'"
                  @click="toggleCheckboxCorrect(opt.id)"
                >
                  <Check v-if="opt.isCorrect" :size="20" :stroke-width="3" />
                  <X v-else :size="20" :stroke-width="3" />
                </button>
                <input
                  :value="opt.text"
                  type="text"
                  :placeholder="idx < 2 ? 'Bắt buộc' : 'Tùy chọn'"
                  class="cream-input"
                  @input="updateCheckboxText(opt.id, ($event.target as HTMLInputElement).value)"
                />
              </div>
            </div>
          </div>
        </template>

        <!-- TYPE 3: REORDER (Figma image 6) -->
        <template v-else-if="slide.type === 'reorder'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Các mục theo đúng thứ tự</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box green-bg stacked-inputs">
              <div
                v-for="(item, idx) in slide.reorderItems"
                :key="idx"
                class="reorder-row"
              >
                <span class="reorder-num">{{ idx + 1 }}.</span>
                <input
                  :value="item"
                  type="text"
                  :placeholder="idx < 2 ? 'Bắt buộc' : 'Tùy chọn'"
                  class="cream-input"
                  @input="updateReorderItem(idx, ($event.target as HTMLInputElement).value)"
                />
              </div>
            </div>
          </div>
        </template>

        <!-- TYPE 4: RANGE (Figma image 7) -->
        <template v-else-if="slide.type === 'range'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Giá trị đúng</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box green-bg range-correct-row">
              <input
                :value="slide.rangeCorrectValue ?? ''"
                type="number"
                placeholder="Bắt buộc"
                class="cream-input range-val-input"
                @input="handleRangeNumber('rangeCorrectValue', ($event.target as HTMLInputElement).value)"
              />
              <input
                v-if="showUnitInput"
                :value="slide.rangeUnit"
                type="text"
                placeholder="Đơn vị (km, °C...)"
                class="cream-input range-unit-input"
                @input="patchSlide({ rangeUnit: ($event.target as HTMLInputElement).value })"
              />
              <button
                type="button"
                class="text-link-light"
                @click="showUnitInput = !showUnitInput"
              >
                {{ showUnitInput ? 'Ẩn đơn vị' : 'Thêm đơn vị' }}
              </button>
            </div>
          </div>

          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill dark">Khoảng giá trị</span>
            </div>
            <div class="tab-box dark-bg range-scale-box">
              <div class="range-minmax">
                <label class="minmax-field">
                  <span>Giá trị nhỏ nhất:</span>
                  <input
                    :value="slide.rangeMin"
                    type="number"
                    class="cream-input"
                    @input="handleRangeNumber('rangeMin', ($event.target as HTMLInputElement).value)"
                  />
                </label>
                <label class="minmax-field right">
                  <span>Giá trị lớn nhất:</span>
                  <input
                    :value="slide.rangeMax"
                    type="number"
                    class="cream-input"
                    @input="handleRangeNumber('rangeMax', ($event.target as HTMLInputElement).value)"
                  />
                </label>
              </div>

              <div class="range-ticks" aria-hidden="true">
                <span
                  v-for="bar in rangeTickBars"
                  :key="bar.idx"
                  class="tick-bar"
                  :class="{ tall: bar.tall, active: bar.active }"
                />
              </div>

              <label class="exact-checkbox">
                <input
                  :checked="slide.rangeRequireExact"
                  type="checkbox"
                  @change="patchSlide({ rangeRequireExact: ($event.target as HTMLInputElement).checked })"
                />
                <span>Yêu cầu đúng chính xác để tính điểm</span>
              </label>
            </div>
          </div>
        </template>

        <!-- TYPE 5: PINPOINT (Figma image 8) -->
        <template v-else-if="slide.type === 'pinpoint'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Đáp án đúng</span>
            </div>
            <div class="tab-box green-bg pinpoint-status-box">
              <p v-if="!slide.mediaUrl" class="pinpoint-italic">
                Thêm phương tiện trước khi bạn có thể chọn vị trí đáp án đúng.
              </p>
              <div v-else-if="slide.pinpointTarget" class="pinpoint-ready">
                <span>
                  Đã ghim điểm đúng tại tọa độ
                  <strong>X: {{ slide.pinpointTarget.x }}% · Y: {{ slide.pinpointTarget.y }}%</strong>
                </span>
                <button
                  type="button"
                  class="text-link-light"
                  @click="patchSlide({ pinpointTarget: null })"
                >
                  Đặt lại
                </button>
              </div>
              <p v-else class="pinpoint-italic">
                Hãy nhấn vào hình ảnh bên trái để ghim vị trí đáp án đúng.
              </p>
            </div>
          </div>
        </template>

        <!-- TYPE 6: LOCATION -->
        <template v-else-if="slide.type === 'location'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Địa điểm đúng trên bản đồ</span>
            </div>
            <div class="tab-box green-bg stacked-inputs">
              <input
                :value="slide.locationTarget?.label ?? ''"
                type="text"
                placeholder="Tên địa điểm (ví dụ: Hà Nội, Việt Nam)"
                class="cream-input"
                @input="
                  patchSlide({
                    locationTarget: {
                      label: ($event.target as HTMLInputElement).value,
                      x: slide.locationTarget?.x ?? 75,
                      y: slide.locationTarget?.y ?? 44,
                    },
                  })
                "
              />
              <div class="preset-city-row">
                <button
                  v-for="loc in PRESET_LOCATIONS"
                  :key="loc.label"
                  type="button"
                  class="city-chip"
                  @click="patchSlide({ locationTarget: { ...loc } })"
                >
                  {{ loc.label }}
                </button>
              </div>
            </div>
          </div>
        </template>

        <!-- TYPE 7: TYPE ANSWER (Figma image 9) -->
        <template v-else-if="slide.type === 'type-answer'">
          <div class="tabbed-section">
            <div class="tab-bar">
              <span class="tab-pill green">Đáp án</span>
              <button type="button" class="inline-ai-btn" @click="generateAiForField('answer')">
                <Zap :size="12" fill="currentColor" /> Tạo bằng AI
              </button>
            </div>
            <div class="tab-box green-bg stacked-inputs">
              <div
                v-for="(ans, idx) in slide.acceptedAnswers"
                :key="idx"
                class="accepted-row"
              >
                <input
                  :value="ans"
                  type="text"
                  :placeholder="idx === 0 ? 'Bắt buộc' : 'Đáp án chấp nhận khác'"
                  class="cream-input"
                  @input="updateAcceptedAnswer(idx, ($event.target as HTMLInputElement).value)"
                />
                <button
                  v-if="slide.acceptedAnswers.length > 1"
                  type="button"
                  class="remove-accepted-btn"
                  aria-label="Xóa đáp án phụ"
                  @click="removeAcceptedAnswer(idx)"
                >
                  <X :size="15" />
                </button>
              </div>
              <button type="button" class="add-accepted-link" @click="addAcceptedAnswer">
                <Plus :size="14" />
                <span>Thêm đáp án khác được chấp nhận</span>
              </button>
            </div>
          </div>
        </template>

        <!-- Fun Fact Block (Hidden for Info Slide, matches Figma image 3, 4, 11) -->
        <div v-if="slide.type !== 'info'" class="tabbed-section">
          <div class="tab-bar">
            <span class="tab-pill dark">Sự thật thú vị (Fun fact)</span>
            <button type="button" class="inline-ai-btn" @click="generateAiForField('funFact')">
              <Zap :size="12" fill="currentColor" /> Tạo bằng AI
            </button>
          </div>
          <div class="tab-box dark-bg">
            <textarea
              :value="slide.funFact"
              rows="2"
              placeholder="Tùy chọn — Hiển thị sau khi học viên trả lời"
              class="cream-textarea"
              @input="patchSlide({ funFact: ($event.target as HTMLTextAreaElement).value })"
            />
            <div class="funfact-media-row">
              <button
                type="button"
                class="funfact-media-link"
                @click="showFunFactMedia = !showFunFactMedia"
              >
                {{ showFunFactMedia ? 'Ẩn ảnh sự thật thú vị' : 'Thêm phương tiện cho sự thật thú vị' }}
              </button>
              <input
                v-if="showFunFactMedia"
                :value="slide.funFactMediaUrl ?? ''"
                type="url"
                placeholder="Dán URL hình ảnh minh họa..."
                class="cream-input mt-2"
                @input="patchSlide({ funFactMediaUrl: ($event.target as HTMLInputElement).value || null })"
              />
            </div>
          </div>
        </div>

        <!-- Yellow Autocomplete with AI CTA (Figma image 4 & 9) -->
        <button
          v-if="slide.type !== 'info'"
          type="button"
          class="autocomplete-ai-btn"
          @click="generateAiForField('all')"
        >
          <Zap :size="16" fill="currentColor" />
          <span>Tự động hoàn thành bằng AI</span>
        </button>
      </div>

      <!-- Bottom Dropdowns & Slide Actions matching Figma image 4 & 11 -->
      <div class="slide-meta-controls">
        <label class="meta-select-row">
          <span class="meta-select-prefix">Giọng đọc câu hỏi:</span>
          <select
            :value="slide.questionVoice"
            class="meta-select"
            @change="patchSlide({ questionVoice: ($event.target as HTMLSelectElement).value as QuizSlide['questionVoice'] })"
          >
            <option v-for="v in VOICE_OPTIONS" :key="v.value" :value="v.value">
              {{ v.label }}
            </option>
          </select>
        </label>

        <label v-if="slide.type !== 'info'" class="meta-select-row">
          <span class="meta-select-prefix">Giọng đọc đáp án:</span>
          <select
            :value="slide.answerVoice"
            class="meta-select"
            @change="patchSlide({ answerVoice: ($event.target as HTMLSelectElement).value as QuizSlide['answerVoice'] })"
          >
            <option v-for="v in VOICE_OPTIONS" :key="v.value" :value="v.value">
              {{ v.label }}
            </option>
          </select>
        </label>

        <label class="meta-select-row">
          <span class="meta-select-prefix">Loại câu hỏi:</span>
          <select
            :value="slide.type"
            class="meta-select"
            @change="patchSlide({ type: ($event.target as HTMLSelectElement).value as QuizSlideType })"
          >
            <option v-for="[typeKey, meta] in slideTypeEntries" :key="typeKey" :value="typeKey">
              {{ meta.title }}
            </option>
          </select>
        </label>

        <label class="meta-select-row">
          <span class="meta-select-prefix">Thời gian:</span>
          <select
            :value="slide.timeLimitSeconds"
            class="meta-select"
            @change="patchSlide({ timeLimitSeconds: Number(($event.target as HTMLSelectElement).value) })"
          >
            <option v-for="opt in TIME_LIMIT_OPTIONS" :key="opt.value" :value="opt.value">
              {{ opt.label }}
            </option>
          </select>
        </label>

        <button type="button" class="slide-action-row" @click="emit('duplicate')">
          <Copy :size="15" />
          <span>Nhân bản slide</span>
        </button>

        <button type="button" class="slide-action-row delete" @click="emit('delete')">
          <Trash2 :size="15" />
          <span>Xóa slide</span>
        </button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.editor-split {
  width: min(100%, 1160px);
  margin: 0 auto;
  padding: 24px 20px 44px;
  display: grid;
  grid-template-columns: minmax(300px, 1fr) minmax(360px, 500px);
  gap: 24px;
  align-items: start;
}

.editor-media-col {
  position: sticky;
  top: 76px;
}

.media-box {
  position: relative;
  min-height: 460px;
  border-radius: 14px;
  background: #584c68;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  border: 2px solid rgba(255, 255, 255, 0.08);
}

.media-box.pinpoint-mode,
.media-box.map-canvas {
  cursor: crosshair;
}

.media-preview-img,
.stylized-map {
  width: 100%;
  height: 100%;
  min-height: 460px;
  object-fit: cover;
  display: block;
}

.media-empty-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14px;
}

.add-media-btn {
  padding: 13px 38px;
  border: 0;
  border-radius: 9px;
  background: #88618a;
  color: #ffffff;
  font-size: 16px;
  font-weight: 800;
  box-shadow: 0 3px 0 rgba(0, 0, 0, 0.25);
  cursor: pointer;
}

.add-media-btn:hover {
  background: #986d9a;
}

.media-ai-link {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  border: 0;
  background: transparent;
  color: #d6cddf;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}

.media-ai-link:hover {
  color: #ffc679;
}

.media-overlay-actions {
  position: absolute;
  top: 12px;
  right: 12px;
  display: flex;
  gap: 8px;
}

.media-small-btn {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 12px;
  border: 0;
  border-radius: 8px;
  background: rgba(11, 22, 24, 0.8);
  color: #fffae6;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.media-small-btn.danger:hover {
  background: #d5456c;
}

.pin-marker {
  position: absolute;
  transform: translate(-50%, -85%);
  display: flex;
  flex-direction: column;
  align-items: center;
  pointer-events: none;
  filter: drop-shadow(0 3px 4px rgba(0, 0, 0, 0.45));
}

.pin-tag {
  margin-top: 2px;
  padding: 2px 8px;
  border-radius: 999px;
  background: rgba(11, 22, 24, 0.88);
  color: #fffae6;
  font-size: 11px;
  font-weight: 800;
  white-space: nowrap;
}

.map-hint {
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 12px;
  padding: 8px 12px;
  border-radius: 8px;
  background: rgba(3, 29, 33, 0.82);
  color: #d8f1f5;
  font-size: 12px;
  font-weight: 800;
  text-align: center;
}

.media-picker-popover {
  position: absolute;
  inset: 14px;
  z-index: 15;
  border-radius: 12px;
  background: #133338;
  border: 1.5px solid rgba(111, 238, 255, 0.35);
  padding: 16px;
  display: flex;
  flex-direction: column;
  gap: 12px;
  overflow-y: auto;
}

.media-picker-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  color: #ffffff;
}

.picker-close-x {
  width: 28px;
  height: 28px;
  border: 0;
  border-radius: 7px;
  background: rgba(255, 255, 255, 0.1);
  color: #ffffff;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.upload-local-btn {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 9px;
  border: 1.5px dashed #6feeff;
  background: rgba(111, 238, 255, 0.1);
  color: #b7f6ff;
  font-size: 13px;
  font-weight: 800;
  cursor: pointer;
}

.gallery-caption {
  margin: 0;
  font-size: 12px;
  font-weight: 700;
  color: #93bbc2;
}

.preset-gallery {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.preset-thumb {
  padding: 0;
  border-radius: 10px;
  overflow: hidden;
  border: 2px solid transparent;
  background: #0d262a;
  color: #e4f3f5;
  text-align: left;
  cursor: pointer;
}

.preset-thumb:hover {
  border-color: #6feeff;
}

.preset-thumb img {
  width: 100%;
  aspect-ratio: 16 / 9;
  object-fit: cover;
  display: block;
}

.preset-thumb span {
  display: block;
  padding: 6px 8px;
  font-size: 12px;
  font-weight: 800;
}

/* Right Column */
.editor-form-col {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.ai-toast {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 14px;
  border-radius: 10px;
  background: rgba(255, 198, 121, 0.2);
  border: 1px solid #ffc679;
  color: #ffe3b8;
  font-size: 13px;
  font-weight: 800;
}

.form-card-shell {
  padding: 16px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.06);
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.tabbed-section {
  display: flex;
  flex-direction: column;
}

.tab-bar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.tab-pill {
  padding: 5px 12px;
  border-radius: 8px 8px 0 0;
  font-size: 12px;
  font-weight: 900;
  color: #ffffff;
}

.tab-pill.cyan { background: #00b8d4; }
.tab-pill.green { background: #00a76d; }
.tab-pill.pink { background: #df436b; }
.tab-pill.dark { background: #14373d; }

.inline-ai-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  border: 0;
  background: transparent;
  color: #ffe2a8;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.inline-ai-btn:hover {
  color: #ffc679;
}

.tab-box {
  padding: 8px;
  border-radius: 0 10px 10px 10px;
}

.tab-box.cyan-border {
  background: #00b8d4;
  padding: 3px;
}

.tab-box.green-bg { background: #00a76d; }
.tab-box.pink-bg { background: #df436b; }
.tab-box.dark-bg { background: #14373d; }

.stacked-inputs {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.cream-input,
.cream-textarea {
  width: 100%;
  border: 0;
  border-radius: 8px;
  background: #fffbe8;
  color: #102a2e;
  padding: 10px 12px;
  font-size: 14px;
  font-weight: 700;
}

.cream-textarea {
  resize: vertical;
  min-height: 76px;
}

.cream-input:focus,
.cream-textarea:focus {
  outline: 2px solid #0b1618;
}

/* Checkboxes editor */
.checkbox-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.cb-status-btn {
  width: 42px;
  height: 42px;
  border: 0;
  border-radius: 9px;
  color: #ffffff;
  display: grid;
  place-items: center;
  flex-shrink: 0;
  cursor: pointer;
  box-shadow: 0 2px 0 rgba(0, 0, 0, 0.25);
}

.cb-status-btn.is-true { background: #00a76d; }
.cb-status-btn.is-false { background: #df436b; }

/* Reorder editor */
.reorder-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.reorder-num {
  width: 20px;
  font-weight: 900;
  font-size: 14px;
  color: #ffffff;
  text-align: center;
}

/* Range editor */
.range-correct-row {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.range-val-input {
  width: 150px;
}

.range-unit-input {
  width: 120px;
}

.text-link-light {
  border: 0;
  background: transparent;
  color: #ffffff;
  font-size: 13px;
  font-weight: 800;
  text-decoration: underline;
  cursor: pointer;
}

.range-scale-box {
  padding: 12px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.range-minmax {
  display: flex;
  justify-content: space-between;
  gap: 14px;
}

.minmax-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
  width: 126px;
  font-size: 12px;
  font-weight: 800;
  color: #dbecef;
}

.minmax-field.right {
  text-align: right;
}

.range-ticks {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  height: 48px;
  gap: 3px;
}

.tick-bar {
  flex: 1;
  height: 28px;
  border-radius: 3px;
  background: rgba(255, 255, 255, 0.28);
}

.tick-bar.tall {
  height: 44px;
}

.tick-bar.active {
  background: #c6ea84;
}

.exact-checkbox {
  display: flex;
  align-items: center;
  gap: 9px;
  font-size: 13px;
  font-weight: 800;
  color: #e4f3f5;
  cursor: pointer;
}

/* Pinpoint & Location */
.pinpoint-status-box {
  padding: 14px 12px;
}

.pinpoint-italic {
  margin: 0;
  font-size: 13px;
  font-style: italic;
  font-weight: 700;
  color: #e9fff5;
}

.pinpoint-ready {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  font-size: 13px;
  color: #ffffff;
}

.preset-city-row {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.city-chip {
  padding: 4px 10px;
  border: 0;
  border-radius: 999px;
  background: rgba(3, 29, 33, 0.35);
  color: #ffffff;
  font-size: 12px;
  font-weight: 800;
  cursor: pointer;
}

.city-chip:hover {
  background: rgba(3, 29, 33, 0.6);
}

/* Type answer */
.accepted-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.remove-accepted-btn {
  width: 34px;
  height: 34px;
  border: 0;
  border-radius: 8px;
  background: rgba(0, 0, 0, 0.25);
  color: #ffffff;
  display: grid;
  place-items: center;
  cursor: pointer;
  flex-shrink: 0;
}

.add-accepted-link {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 5px;
  padding: 4px 0 2px;
  border: 0;
  background: transparent;
  color: #ffffff;
  font-size: 13px;
  font-weight: 800;
  text-decoration: underline;
  cursor: pointer;
}

/* Fun fact media */
.funfact-media-row {
  margin-top: 8px;
  text-align: center;
}

.funfact-media-link {
  border: 0;
  background: transparent;
  color: #dbecef;
  font-size: 13px;
  font-weight: 800;
  text-decoration: underline;
  cursor: pointer;
}

/* Autocomplete AI button matching Figma image 4 & 9 */
.autocomplete-ai-btn {
  width: 100%;
  padding: 13px 16px;
  border: 0;
  border-radius: 9px;
  background: #ffc679;
  color: #0b1618;
  font-size: 15px;
  font-weight: 900;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  box-shadow: 0 3px 0 #c58f45;
  cursor: pointer;
}

.autocomplete-ai-btn:hover {
  filter: brightness(1.04);
}

/* Bottom Meta Controls matching Figma image 4 & 11 */
.slide-meta-controls {
  display: flex;
  flex-direction: column;
  gap: 9px;
}

.meta-select-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  padding: 11px 14px;
  border-radius: 9px;
  background: #103237;
  color: #eef8fa;
  font-size: 14px;
  font-weight: 800;
}

.meta-select-prefix {
  white-space: nowrap;
  color: #a9ccd1;
}

.meta-select {
  flex: 1;
  border: 0;
  background: transparent;
  color: #ffffff;
  font-size: 14px;
  font-weight: 800;
  text-align: right;
  cursor: pointer;
}

.meta-select option {
  background: #103237;
  color: #ffffff;
}

.slide-action-row {
  width: 100%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 11px 14px;
  border: 0;
  border-radius: 9px;
  background: #103237;
  color: #ffffff;
  font-size: 14px;
  font-weight: 800;
  cursor: pointer;
}

.slide-action-row:hover {
  background: #17454c;
}

.slide-action-row.delete {
  color: #ff6790;
}

.slide-action-row.delete:hover {
  background: rgba(213, 69, 108, 0.2);
}

@media (max-width: 960px) {
  .editor-split {
    grid-template-columns: 1fr;
  }

  .editor-media-col {
    position: static;
  }

  .media-box,
  .media-preview-img,
  .stylized-map {
    min-height: 280px;
  }
}
</style>

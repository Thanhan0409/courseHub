<script setup lang="ts">
import {
  CheckSquare,
  Crosshair,
  FileText,
  Image as ImageIcon,
  ListOrdered,
  MapPin,
  SlidersHorizontal,
  Square,
  Type,
  Zap,
} from 'lucide-vue-next'
import type { QuizSlideType } from '../../models/quiz'

const emit = defineEmits<{
  selectType: [type: QuizSlideType]
  openPdfModal: []
}>()

interface PickerCard {
  id: QuizSlideType | 'ai-pdf'
  title: string
  subtitle: string
  badgeBg: string
  badgeColor: string
  icon: unknown
  hasLightning?: boolean
}

const cards: PickerCard[] = [
  {
    id: 'buttons',
    title: 'Trắc nghiệm (Buttons)',
    subtitle: 'Một đáp án đúng',
    badgeBg: '#C6EA84',
    badgeColor: '#0B1618',
    icon: Square,
  },
  {
    id: 'checkboxes',
    title: 'Nhiều lựa chọn (Checkboxes)',
    subtitle: 'Nhiều đáp án đúng',
    badgeBg: '#FFFAE6',
    badgeColor: '#0B1618',
    icon: CheckSquare,
  },
  {
    id: 'reorder',
    title: 'Sắp xếp thứ tự (Reorder)',
    subtitle: 'Đặt các đáp án theo đúng thứ tự',
    badgeBg: '#ABFDD7',
    badgeColor: '#0B1618',
    icon: ListOrdered,
  },
  {
    id: 'range',
    title: 'Thang đo (Range)',
    subtitle: 'Đoán đáp án trên thang số',
    badgeBg: '#FFC679',
    badgeColor: '#0B1618',
    icon: SlidersHorizontal,
  },
  {
    id: 'location',
    title: 'Bản đồ (Location)',
    subtitle: 'Ghim đáp án trên bản đồ',
    badgeBg: '#FF6790',
    badgeColor: '#0B1618',
    icon: MapPin,
    hasLightning: true,
  },
  {
    id: 'pinpoint',
    title: 'Chấm điểm ảnh (Pinpoint)',
    subtitle: 'Ghim đáp án lên một hình ảnh',
    badgeBg: '#86CDE2',
    badgeColor: '#0B1618',
    icon: Crosshair,
  },
  {
    id: 'type-answer',
    title: 'Nhập đáp án (Type answer)',
    subtitle: 'Gõ câu trả lời đúng',
    badgeBg: '#FFFAE6',
    badgeColor: '#0B1618',
    icon: Type,
  },
  {
    id: 'ai-pdf',
    title: 'Hỗ trợ AI (Từ tệp PDF)',
    subtitle: 'Tạo câu hỏi tự động từ tệp PDF',
    badgeBg: '#FF94AB',
    badgeColor: '#0B1618',
    icon: FileText,
  },
  {
    id: 'info',
    title: 'Slide thông tin (Info slide)',
    subtitle: 'Cung cấp thêm ngữ cảnh',
    badgeBg: '#ABFDD7',
    badgeColor: '#0B1618',
    icon: ImageIcon,
  },
]

function handlePick(card: PickerCard) {
  if (card.id === 'ai-pdf') {
    emit('openPdfModal')
    return
  }
  emit('selectType', card.id)
}
</script>

<template>
  <section class="slide-picker" aria-label="Chọn loại slide để thêm">
    <h2 class="picker-heading">Thêm Slide</h2>

    <div class="picker-grid">
      <button
        v-for="card in cards"
        :key="card.id"
        type="button"
        class="picker-card"
        @click="handlePick(card)"
      >
        <span class="picker-icon-ring">
          <span
            class="picker-icon-badge"
            :style="{ backgroundColor: card.badgeBg, color: card.badgeColor }"
          >
            <component :is="card.icon" :size="20" :stroke-width="2.6" />
          </span>
        </span>
        <span class="picker-copy">
          <span class="picker-title">
            {{ card.title }}
            <Zap v-if="card.hasLightning" :size="15" class="lightning-icon" fill="currentColor" />
          </span>
          <span class="picker-subtitle">{{ card.subtitle }}</span>
        </span>
      </button>
    </div>
  </section>
</template>

<style scoped>
.slide-picker {
  width: min(100%, 760px);
  margin: 0 auto;
  padding: 28px 20px 36px;
}

.picker-heading {
  margin: 0 0 28px;
  text-align: center;
  font-size: 26px;
  font-weight: 900;
  color: #ffffff;
}

.picker-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.picker-card {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 18px 20px;
  border-radius: 12px;
  border: 2px solid transparent;
  background: rgba(255, 255, 255, 0.08);
  color: #ffffff;
  text-align: left;
  cursor: pointer;
  transition: background-color 0.14s ease, border-color 0.14s ease, transform 0.12s ease;
}

.picker-card:hover {
  background: rgba(255, 255, 255, 0.14);
  border-color: rgba(111, 238, 255, 0.45);
  transform: translateY(-2px);
}

.picker-icon-ring {
  width: 58px;
  height: 58px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.08);
  display: grid;
  place-items: center;
  flex-shrink: 0;
}

.picker-icon-badge {
  width: 38px;
  height: 38px;
  border-radius: 10px;
  border: 2.5px solid #0b1618;
  display: grid;
  place-items: center;
  box-shadow: 0 2px 0 #0b1618;
}

.picker-copy {
  display: flex;
  flex-direction: column;
  gap: 3px;
  min-width: 0;
}

.picker-title {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  font-size: 16px;
  font-weight: 900;
  color: #ffffff;
}

.lightning-icon {
  color: #ffc679;
}

.picker-subtitle {
  font-size: 13px;
  font-weight: 700;
  color: #a6c7cc;
}

@media (max-width: 680px) {
  .picker-grid {
    grid-template-columns: 1fr;
  }
}
</style>

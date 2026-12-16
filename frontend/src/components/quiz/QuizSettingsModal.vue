<script setup lang="ts">
import { reactive, watch } from 'vue'
import { Check, Settings, X } from 'lucide-vue-next'
import { PRESET_MEDIA_GALLERY, QUIZ_CATEGORIES } from '../../data/mock-quizzes'
import type { QuizSettings } from '../../models/quiz'

const props = defineProps<{
  open: boolean
  settings: QuizSettings
}>()

const emit = defineEmits<{
  close: []
  save: [updated: QuizSettings]
}>()

const form = reactive<QuizSettings>({ ...props.settings })

watch(
  () => props.open,
  (isOpen) => {
    if (isOpen) {
      Object.assign(form, props.settings)
    }
  },
)

const selectableCategories = QUIZ_CATEGORIES.filter((c) => c.id !== 'all')

function handleSave() {
  emit('save', { ...form })
  emit('close')
}
</script>

<template>
  <Teleport to="body">
    <div v-if="open" class="q-modal-backdrop" @click.self="emit('close')">
      <div class="q-modal-card settings-modal" role="dialog" aria-modal="true" aria-label="Cài đặt bài Quiz">
        <header class="settings-head">
          <div class="settings-head-title">
            <Settings :size="19" />
            <h3>Cài đặt bài Quiz</h3>
          </div>
          <button type="button" class="settings-close" aria-label="Đóng" @click="emit('close')">
            <X :size="19" />
          </button>
        </header>

        <form class="settings-body" @submit.prevent="handleSave">
          <div class="field-group">
            <label for="quiz-title-field">Tên bài Quiz</label>
            <input
              id="quiz-title-field"
              v-model="form.title"
              type="text"
              required
              placeholder="Nhập tiêu đề bài quiz..."
            />
          </div>

          <div class="field-group">
            <label for="quiz-desc-field">Mô tả ngắn</label>
            <textarea
              id="quiz-desc-field"
              v-model="form.description"
              rows="3"
              placeholder="Mô tả nội dung, đối tượng học viên..."
            />
          </div>

          <div class="field-row">
            <div class="field-group">
              <label for="quiz-cat-field">Danh mục</label>
              <select id="quiz-cat-field" v-model="form.category">
                <option v-for="cat in selectableCategories" :key="cat.id" :value="cat.id">
                  {{ cat.label }}
                </option>
              </select>
            </div>

            <div class="field-group">
              <label for="quiz-lang-field">Ngôn ngữ</label>
              <select id="quiz-lang-field" v-model="form.language">
                <option value="vi">Tiếng Việt</option>
                <option value="en">Tiếng Anh</option>
                <option value="auto">Tự động</option>
              </select>
            </div>
          </div>

          <div class="field-group">
            <label for="quiz-vis-field">Chế độ hiển thị</label>
            <select id="quiz-vis-field" v-model="form.visibility">
              <option value="public">Công khai (Hiển thị trên Quiz Hub)</option>
              <option value="unlisted">Chỉ người có liên kết / mã PIN</option>
              <option value="private">Riêng tư (Chỉ mình tôi)</option>
            </select>
          </div>

          <div class="field-group">
            <label>Ảnh bìa bài Quiz</label>
            <div class="cover-grid">
              <button
                v-for="item in PRESET_MEDIA_GALLERY"
                :key="item.id"
                type="button"
                class="cover-option"
                :class="{ selected: form.coverImage === item.url }"
                @click="form.coverImage = item.url"
              >
                <img :src="item.url" :alt="item.label" />
                <span v-if="form.coverImage === item.url" class="cover-check">
                  <Check :size="14" />
                </span>
              </button>
            </div>
          </div>

          <div class="toggle-list">
            <label class="toggle-item">
              <input v-model="form.shuffleAnswers" type="checkbox" />
              <span>Xáo trộn thứ tự đáp án khi học viên làm bài</span>
            </label>
            <label class="toggle-item">
              <input v-model="form.showLeaderboard" type="checkbox" />
              <span>Hiển thị bảng xếp hạng sau mỗi câu hỏi</span>
            </label>
            <label class="toggle-item">
              <input v-model="form.backgroundMusic" type="checkbox" />
              <span>Bật nhạc nền mô phỏng trong phòng chờ</span>
            </label>
          </div>

          <footer class="settings-footer">
            <button type="button" class="q-editor-btn q-editor-btn-preview" @click="emit('close')">
              Hủy
            </button>
            <button type="submit" class="q-editor-btn q-editor-btn-done">
              Lưu cài đặt
            </button>
          </footer>
        </form>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.settings-modal {
  padding: 0;
}

.settings-head {
  padding: 18px 22px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.1);
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.settings-head-title {
  display: flex;
  align-items: center;
  gap: 9px;
}

.settings-head-title h3 {
  margin: 0;
  font-size: 18px;
  font-weight: 900;
}

.settings-close {
  width: 34px;
  height: 34px;
  border: 0;
  border-radius: 8px;
  background: rgba(255, 255, 255, 0.08);
  color: #d7ecee;
  display: grid;
  place-items: center;
  cursor: pointer;
}

.settings-body {
  padding: 20px 22px 22px;
  display: flex;
  flex-direction: column;
  gap: 15px;
}

.field-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}

.field-group {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.field-group label {
  font-size: 13px;
  font-weight: 800;
  color: #a8cfd4;
}

.field-group input,
.field-group textarea,
.field-group select {
  padding: 10px 12px;
  border-radius: 10px;
  border: 1.5px solid rgba(255, 255, 255, 0.16);
  background: #103238;
  color: #fffae6;
  font-size: 14px;
  font-weight: 700;
}

.cover-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 8px;
}

.cover-option {
  position: relative;
  padding: 0;
  border-radius: 10px;
  overflow: hidden;
  border: 2.5px solid transparent;
  background: #0d2b30;
  aspect-ratio: 16 / 9;
  cursor: pointer;
}

.cover-option.selected {
  border-color: #6feeff;
}

.cover-option img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.cover-check {
  position: absolute;
  top: 6px;
  right: 6px;
  width: 22px;
  height: 22px;
  border-radius: 999px;
  background: #00a76d;
  color: #ffffff;
  display: grid;
  place-items: center;
}

.toggle-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding: 12px 14px;
  border-radius: 12px;
  background: rgba(0, 0, 0, 0.18);
}

.toggle-item {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 13px;
  font-weight: 700;
  color: #e4f3f5;
  cursor: pointer;
}

.settings-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 6px;
}

@media (max-width: 540px) {
  .field-row {
    grid-template-columns: 1fr;
  }
}
</style>

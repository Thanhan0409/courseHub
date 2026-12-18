<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { BookOpen, Check, Image, Plus, X } from 'lucide-vue-next'
import type { Course, CourseCategory, CourseFormInput } from '../../../models/course'

const props = withDefaults(
  defineProps<{
    open: boolean
    course?: Course | null
    categories: CourseCategory[]
    loadingCategories?: boolean
    submitting?: boolean
    error?: string
    fieldErrors?: Record<string, string>
  }>(),
  {
    course: null,
    loadingCategories: false,
    submitting: false,
    error: '',
    fieldErrors: () => ({}),
  },
)

const emit = defineEmits<{
  close: []
  submit: [input: CourseFormInput]
}>()

const title = ref('')
const description = ref('')
const price = ref<number>(0)
const selectedCategoryIds = ref<number[]>([])
const thumbnailUrl = ref('')
const categorySearch = ref('')
const localValidationError = ref('')

const isEditMode = computed(() => Boolean(props.course))

const filteredCategories = computed(() => {
  const keyword = categorySearch.value.trim().toLocaleLowerCase('vi')
  if (!keyword) return props.categories
  return props.categories.filter(cat =>
    `${cat.name} ${cat.description ?? ''}`.toLocaleLowerCase('vi').includes(keyword),
  )
})

const mergedFieldErrors = computed(() => props.fieldErrors ?? {})

function syncFromProps() {
  localValidationError.value = ''
  categorySearch.value = ''
  if (props.course) {
    title.value = props.course.title
    description.value = props.course.description
    price.value = props.course.price
    selectedCategoryIds.value = [...props.course.categoryIds]
    thumbnailUrl.value = props.course.thumbnail?.sourceUrl ?? ''
    return
  }

  title.value = ''
  description.value = ''
  price.value = 0
  selectedCategoryIds.value = []
  thumbnailUrl.value = ''
}

watch(
  () => [props.open, props.course?.id] as const,
  ([open]) => {
    if (open) syncFromProps()
  },
  { immediate: true },
)

function toggleCategory(categoryId: number) {
  localValidationError.value = ''
  if (selectedCategoryIds.value.includes(categoryId)) {
    selectedCategoryIds.value = selectedCategoryIds.value.filter(id => id !== categoryId)
  } else {
    selectedCategoryIds.value = [...selectedCategoryIds.value, categoryId]
  }
}

function handleSubmit() {
  localValidationError.value = ''
  if (!title.value.trim()) {
    localValidationError.value = 'Vui lòng nhập tên khóa học.'
    return
  }
  if (price.value < 0 || Number.isNaN(Number(price.value))) {
    localValidationError.value = 'Giá khóa học phải lớn hơn hoặc bằng 0.'
    return
  }
  if (selectedCategoryIds.value.length === 0) {
    localValidationError.value = 'Vui lòng chọn ít nhất 1 danh mục cho khóa học.'
    return
  }

  emit('submit', {
    title: title.value.trim(),
    description: description.value.trim(),
    price: Math.max(0, Math.round(Number(price.value) || 0)),
    categoryIds: selectedCategoryIds.value,
    thumbnailUrl: thumbnailUrl.value.trim(),
  })
}
</script>

<template>
  <Teleport to="body">
    <div
      v-if="open"
      class="course-dialog-backdrop"
      role="presentation"
      @mousedown.self="emit('close')"
      @keydown.esc="emit('close')"
    >
      <section
        class="course-dialog-panel"
        role="dialog"
        aria-modal="true"
        aria-labelledby="course-form-title"
      >
        <header class="course-dialog-header">
          <div class="course-dialog-title">
            <span class="course-dialog-icon">
              <component :is="isEditMode ? BookOpen : Plus" :size="19" />
            </span>
            <div>
              <h2 id="course-form-title">
                {{ isEditMode ? 'Chỉnh sửa khóa học' : 'Tạo khóa học mới' }}
              </h2>
              <p>
                {{
                  isEditMode
                    ? 'Cập nhật thông tin khóa học và đồng bộ ngay với hệ thống.'
                    : 'Khóa học mới sẽ được lưu ở trạng thái Bản nháp trước khi bạn gửi duyệt.'
                }}
              </p>
            </div>
          </div>
          <button class="course-dialog-close" type="button" aria-label="Đóng" @click="emit('close')">
            <X :size="18" />
          </button>
        </header>

        <form class="course-form-body" @submit.prevent="handleSubmit">
          <div class="form-field">
            <label for="course-name-input">Tên khóa học <span class="req">*</span></label>
            <input
              id="course-name-input"
              v-model="title"
              type="text"
              maxlength="200"
              placeholder="Ví dụ: Spring Boot 4 & Microservices thực chiến"
              :disabled="submitting"
              required
            />
            <small v-if="mergedFieldErrors.courseName" class="field-err">
              {{ mergedFieldErrors.courseName }}
            </small>
          </div>

          <div class="form-row-two">
            <div class="form-field">
              <label for="course-price-input">Học phí (VND) <span class="req">*</span></label>
              <input
                id="course-price-input"
                v-model.number="price"
                type="number"
                min="0"
                step="1000"
                :disabled="submitting"
                required
              />
              <small class="field-hint">Nhập 0 nếu khóa học miễn phí.</small>
              <small v-if="mergedFieldErrors.price" class="field-err">
                {{ mergedFieldErrors.price }}
              </small>
            </div>

            <div class="form-field">
              <label for="course-thumb-input">Ảnh bìa (URL tùy chọn)</label>
              <div class="input-with-icon">
                <Image :size="15" />
                <input
                  id="course-thumb-input"
                  v-model="thumbnailUrl"
                  type="url"
                  maxlength="2000"
                  placeholder="https://example.com/thumbnail.jpg"
                  :disabled="submitting"
                />
              </div>
              <small v-if="mergedFieldErrors['thumbnail.sourceUrl']" class="field-err">
                {{ mergedFieldErrors['thumbnail.sourceUrl'] }}
              </small>
            </div>
          </div>

          <div class="form-field">
            <div class="field-label-row">
              <label for="category-search-input">Danh mục <span class="req">*</span></label>
              <span class="selected-count">Đã chọn {{ selectedCategoryIds.length }}</span>
            </div>
            <input
              id="category-search-input"
              v-model="categorySearch"
              type="text"
              class="category-filter-input"
              placeholder="Tìm nhanh danh mục (ví dụ: Toán, Lập trình, Tiếng Anh...)"
              :disabled="submitting || loadingCategories"
            />
            <div v-if="loadingCategories" class="category-loading">Đang tải danh sách danh mục...</div>
            <div v-else class="category-chip-grid" role="group" aria-label="Chọn danh mục khóa học">
              <button
                v-for="cat in filteredCategories"
                :key="cat.id"
                type="button"
                class="category-chip"
                :class="{ selected: selectedCategoryIds.includes(cat.id) }"
                :disabled="submitting"
                @click="toggleCategory(cat.id)"
              >
                <Check v-if="selectedCategoryIds.includes(cat.id)" :size="13" />
                <span>{{ cat.name }}</span>
              </button>
              <p v-if="!filteredCategories.length" class="category-empty">
                Không tìm thấy danh mục phù hợp.
              </p>
            </div>
            <small v-if="mergedFieldErrors.categoryIds" class="field-err">
              {{ mergedFieldErrors.categoryIds }}
            </small>
          </div>

          <div class="form-field">
            <label for="course-description-input">Mô tả khóa học</label>
            <textarea
              id="course-description-input"
              v-model="description"
              rows="4"
              maxlength="20000"
              placeholder="Giới thiệu nội dung chính, đối tượng phù hợp và kết quả đạt được..."
              :disabled="submitting"
            />
            <small class="field-hint">
              Cần có mô tả trước khi gửi khóa học đi kiểm duyệt.
            </small>
            <small v-if="mergedFieldErrors.description" class="field-err">
              {{ mergedFieldErrors.description }}
            </small>
          </div>

          <p v-if="localValidationError || error" class="form-error-banner" role="alert">
            {{ localValidationError || error }}
          </p>

          <footer class="course-dialog-footer">
            <button class="btn ghost-btn" type="button" :disabled="submitting" @click="emit('close')">
              Hủy
            </button>
            <button class="btn primary-btn" type="submit" :disabled="submitting">
              {{
                submitting
                  ? 'Đang lưu...'
                  : isEditMode
                    ? 'Lưu thay đổi'
                    : 'Tạo khóa học'
              }}
            </button>
          </footer>
        </form>
      </section>
    </div>
  </Teleport>
</template>

<style scoped>
.course-dialog-backdrop {
  position: fixed;
  inset: 0;
  z-index: 80;
  display: grid;
  place-items: center;
  padding: 20px;
  background: rgba(9, 14, 26, 0.62);
  backdrop-filter: blur(4px);
}

.course-dialog-panel {
  width: min(640px, 100%);
  max-height: calc(100vh - 40px);
  display: flex;
  flex-direction: column;
  background: var(--ts-surface, #ffffff);
  border: 1px solid var(--ts-border, #e2e8f0);
  border-radius: 16px;
  box-shadow: var(--ts-shadow-lg, 0 24px 60px rgba(15, 23, 42, 0.28));
  overflow: hidden;
}

.course-dialog-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 14px;
  padding: 22px 24px 16px;
  border-bottom: 1px solid var(--ts-border, #e2e8f0);
}

.course-dialog-title {
  display: flex;
  align-items: flex-start;
  gap: 13px;
}

.course-dialog-icon {
  flex: none;
  width: 42px;
  height: 42px;
  border-radius: 12px;
  background: var(--ts-brand-soft, #eef2ff);
  color: var(--ts-brand-text, #4338ca);
  display: grid;
  place-items: center;
}

.course-dialog-title h2 {
  margin: 0;
  font-size: 19px;
  font-weight: 800;
  color: var(--ts-ink, #0f172a);
  letter-spacing: -0.02em;
}

.course-dialog-title p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--ts-muted, #64748b);
}

.course-dialog-close {
  border: 0;
  background: transparent;
  color: var(--ts-muted, #64748b);
  padding: 6px;
  border-radius: 8px;
  cursor: pointer;
}

.course-dialog-close:hover {
  background: var(--ts-surface-hover, #f1f5f9);
  color: var(--ts-ink, #0f172a);
}

.course-form-body {
  padding: 20px 24px 24px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.form-row-two {
  display: grid;
  grid-template-columns: 1fr 1.4fr;
  gap: 14px;
}

.form-field {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.form-field label {
  font-size: 13px;
  font-weight: 700;
  color: var(--ts-ink-secondary, #334155);
}

.req {
  color: var(--ts-danger, #dc2626);
}

.field-label-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.selected-count {
  font-size: 12px;
  font-weight: 700;
  color: var(--ts-brand-text, #4338ca);
}

.form-field input,
.form-field textarea {
  width: 100%;
  padding: 10px 12px;
  border: 1px solid var(--ts-border-strong, #cbd5e1);
  border-radius: 10px;
  font: inherit;
  font-size: 13px;
  color: var(--ts-ink, #0f172a);
  background: var(--ts-surface, #ffffff);
  outline: none;
}

.form-field input:focus,
.form-field textarea:focus {
  border-color: var(--ts-brand, #4f46e5);
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.16);
}

.input-with-icon {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 0 11px;
  border: 1px solid var(--ts-border-strong, #cbd5e1);
  border-radius: 10px;
  color: var(--ts-muted, #64748b);
  background: var(--ts-surface, #ffffff);
}

.input-with-icon:focus-within {
  border-color: var(--ts-brand, #4f46e5);
  box-shadow: 0 0 0 3px rgba(79, 70, 229, 0.16);
}

.input-with-icon input {
  border: 0;
  padding: 10px 0;
  box-shadow: none !important;
  background: transparent;
}

.category-filter-input {
  height: 38px;
  font-size: 13px !important;
}

.category-chip-grid {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  max-height: 152px;
  overflow-y: auto;
  padding: 10px;
  border: 1px solid var(--ts-border, #e2e8f0);
  border-radius: 10px;
  background: var(--ts-surface-subtle, #f8fafc);
}

.category-chip {
  display: inline-flex;
  align-items: center;
  gap: 5px;
  padding: 6px 11px;
  border: 1px solid var(--ts-border-strong, #cbd5e1);
  border-radius: 999px;
  background: var(--ts-surface, #ffffff);
  color: var(--ts-ink-secondary, #334155);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  transition: all 0.15s ease;
}

.category-chip:hover {
  border-color: var(--ts-brand, #4f46e5);
  color: var(--ts-brand-text, #4338ca);
}

.category-chip.selected {
  border-color: var(--ts-brand, #4f46e5);
  background: var(--ts-brand-soft, #eef2ff);
  color: var(--ts-brand-text, #4338ca);
}

.category-loading,
.category-empty {
  margin: 0;
  font-size: 12px;
  color: var(--ts-muted, #64748b);
}

.field-hint {
  font-size: 12px;
  color: var(--ts-muted, #64748b);
}

.field-err {
  font-size: 12px;
  color: var(--ts-danger, #dc2626);
  font-weight: 600;
}

.form-error-banner {
  margin: 0;
  padding: 11px 13px;
  border: 1px solid var(--ts-danger-border, #fecaca);
  border-radius: 10px;
  background: var(--ts-danger-soft, #fef2f2);
  color: var(--ts-danger, #b91c1c);
  font-size: 13px;
  line-height: 1.5;
}

.course-dialog-footer {
  display: flex;
  justify-content: flex-end;
  gap: 10px;
  padding-top: 6px;
}

@media (max-width: 600px) {
  .form-row-two {
    grid-template-columns: 1fr;
  }
}
</style>

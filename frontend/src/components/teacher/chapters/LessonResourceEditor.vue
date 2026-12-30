<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import {
  CheckCircle2,
  ExternalLink,
  FileText,
  Film,
  Link2,
  Loader2,
  Plus,
  Trash2,
  UploadCloud,
  Youtube,
} from 'lucide-vue-next'
import type { LessonResourceInput, LessonResourceProvider } from '../../../models/chapter'
import { useTeacherChaptersStore } from '../../../stores/teacherChapters'
import {
  buildYouTubeEmbedUrl,
  extractFileExtension,
  formatFileSize,
  isValidHttpUrl,
  providerLabel,
} from '../../../utils/lessonMedia'
import LessonVideoPlayer from './LessonVideoPlayer.vue'

const MAX_VIDEO_SIZE_BYTES = 500 * 1024 * 1024
const MAX_DOCUMENT_SIZE_BYTES = 50 * 1024 * 1024

const props = withDefaults(
  defineProps<{
    courseId: number
    videoResource: LessonResourceInput | null
    documentResources: LessonResourceInput[]
    disabled?: boolean
  }>(),
  {
    disabled: false,
  },
)

const emit = defineEmits<{
  'update:videoResource': [value: LessonResourceInput | null]
  'update:documentResources': [value: LessonResourceInput[]]
  uploadingChange: [uploading: boolean]
}>()

const chaptersStore = useTeacherChaptersStore()

const activeVideoProvider = ref<LessonResourceProvider>(props.videoResource?.provider ?? 'YOUTUBE')
const videoUrlDraft = ref(
  props.videoResource && props.videoResource.provider !== 'CLOUDINARY'
    ? props.videoResource.sourceUrl
    : '',
)
const videoDragOver = ref(false)
const docDragOver = ref(false)
const mediaError = ref('')

const uploadingVideo = ref(false)
const videoUploadPercent = ref(0)
const uploadingVideoName = ref('')

const uploadingDocs = ref(false)
const docUploadPercent = ref(0)
const docUploadLabel = ref('')

const docLinkTitle = ref('')
const docLinkUrl = ref('')
const showDocLinkForm = ref(false)

const videoInputRef = ref<HTMLInputElement | null>(null)
const docInputRef = ref<HTMLInputElement | null>(null)

const isUploading = computed(() => uploadingVideo.value || uploadingDocs.value)
const controlsLocked = computed(() => props.disabled || isUploading.value)

watch(isUploading, (value) => {
  emit('uploadingChange', value)
})

watch(
  () => props.videoResource,
  (next) => {
    if (!next) {
      if (activeVideoProvider.value !== 'CLOUDINARY') {
        videoUrlDraft.value = ''
      }
      return
    }
    activeVideoProvider.value = next.provider
    videoUrlDraft.value = next.provider === 'CLOUDINARY' ? '' : next.sourceUrl
  },
)

const youtubeEmbedUrl = computed(() => {
  if (activeVideoProvider.value !== 'YOUTUBE') return null
  const candidate = videoUrlDraft.value.trim() || props.videoResource?.sourceUrl || ''
  return buildYouTubeEmbedUrl(candidate)
})

const hasVideoAttachment = computed(() => Boolean(props.videoResource))

function selectVideoProvider(provider: LessonResourceProvider) {
  if (controlsLocked.value) return
  mediaError.value = ''
  activeVideoProvider.value = provider

  if (provider === 'CLOUDINARY') {
    if (props.videoResource?.provider !== 'CLOUDINARY') {
      videoUrlDraft.value = ''
    }
    return
  }

  if (props.videoResource?.provider === provider) {
    videoUrlDraft.value = props.videoResource.sourceUrl
  } else {
    videoUrlDraft.value = ''
  }
}

function handleVideoUrlInput(rawValue: string) {
  mediaError.value = ''
  videoUrlDraft.value = rawValue
  const trimmed = rawValue.trim()

  if (!trimmed) {
    if (props.videoResource?.provider === activeVideoProvider.value) {
      emit('update:videoResource', null)
    }
    return
  }

  if (activeVideoProvider.value === 'YOUTUBE') {
    const embed = buildYouTubeEmbedUrl(trimmed)
    emit('update:videoResource', {
      id: props.videoResource?.id,
      mediaKind: 'VIDEO',
      provider: 'YOUTUBE',
      sourceUrl: trimmed,
      fileName: embed ? 'Video bài giảng YouTube' : 'Liên kết YouTube',
      fileFormat: 'YOUTUBE',
      fileSizeBytes: null,
    })
    return
  }

  if (activeVideoProvider.value === 'EXTERNAL') {
    const guessedFormat = extractFileExtension(trimmed) ?? 'URL'
    emit('update:videoResource', {
      id: props.videoResource?.id,
      mediaKind: 'VIDEO',
      provider: 'EXTERNAL',
      sourceUrl: trimmed,
      fileName: 'Video liên kết ngoài',
      fileFormat: guessedFormat,
      fileSizeBytes: null,
    })
  }
}

async function processVideoFile(file: File | undefined) {
  if (controlsLocked.value || !file) return
  mediaError.value = ''

  if (!file.type.startsWith('video/')) {
    mediaError.value = 'Vui lòng chọn tệp video hợp lệ (.mp4, .webm, .mov).'
    return
  }
  if (file.size > MAX_VIDEO_SIZE_BYTES) {
    mediaError.value = 'Dung lượng video tối đa 500 MB.'
    return
  }

  activeVideoProvider.value = 'CLOUDINARY'
  uploadingVideo.value = true
  videoUploadPercent.value = 0
  uploadingVideoName.value = file.name

  try {
    const uploaded = await chaptersStore.uploadMedia(
      props.courseId,
      file,
      'LESSON_VIDEO',
      (percent) => {
        videoUploadPercent.value = percent
      },
    )

    if (!uploaded) {
      mediaError.value =
        chaptersStore.error || 'Tải video lên Cloudinary thất bại. Vui lòng thử lại.'
      chaptersStore.clearError()
      return
    }

    emit('update:videoResource', {
      id: props.videoResource?.id,
      mediaKind: 'VIDEO',
      provider: 'CLOUDINARY',
      providerAssetId: uploaded.providerAssetId,
      providerPublicId: uploaded.providerPublicId,
      sourceUrl: uploaded.sourceUrl,
      fileName: uploaded.fileName,
      fileFormat: uploaded.fileFormat,
      fileSizeBytes: uploaded.fileSizeBytes,
    })
  } finally {
    uploadingVideo.value = false
    uploadingVideoName.value = ''
    videoUploadPercent.value = 0
  }
}

function onVideoFileChange(event: Event) {
  const target = event.target as HTMLInputElement
  void processVideoFile(target.files?.[0])
  target.value = ''
}

function onVideoDrop(event: DragEvent) {
  videoDragOver.value = false
  if (controlsLocked.value) return
  void processVideoFile(event.dataTransfer?.files?.[0])
}

function clearVideo() {
  if (controlsLocked.value) return
  mediaError.value = ''
  videoUrlDraft.value = ''
  emit('update:videoResource', null)
}

async function processDocumentFiles(fileList: FileList | null) {
  if (controlsLocked.value || !fileList || fileList.length === 0) return
  mediaError.value = ''

  const files = Array.from(fileList)
  const validFiles: File[] = []
  for (const file of files) {
    if (file.size > MAX_DOCUMENT_SIZE_BYTES) {
      mediaError.value = `Tệp "${file.name}" vượt quá giới hạn 50 MB.`
      continue
    }
    validFiles.push(file)
  }

  if (validFiles.length === 0) return

  uploadingDocs.value = true
  docUploadPercent.value = 0
  let currentDocs = [...props.documentResources]

  try {
    for (let index = 0; index < validFiles.length; index += 1) {
      const file = validFiles[index]
      if (!file) continue
      docUploadLabel.value =
        validFiles.length > 1
          ? `Đang tải lên (${index + 1}/${validFiles.length}): ${file.name}`
          : `Đang tải lên: ${file.name}`
      docUploadPercent.value = 0

      const uploaded = await chaptersStore.uploadMedia(
        props.courseId,
        file,
        'LESSON_DOCUMENT',
        (percent) => {
          docUploadPercent.value = percent
        },
      )

      if (!uploaded) {
        mediaError.value =
          chaptersStore.error || `Tải tài liệu "${file.name}" lên Cloudinary thất bại.`
        chaptersStore.clearError()
        break
      }

      currentDocs = [
        ...currentDocs,
        {
          mediaKind: 'DOCUMENT',
          provider: 'CLOUDINARY',
          providerAssetId: uploaded.providerAssetId,
          providerPublicId: uploaded.providerPublicId,
          sourceUrl: uploaded.sourceUrl,
          fileName: uploaded.fileName,
          fileFormat: uploaded.fileFormat,
          fileSizeBytes: uploaded.fileSizeBytes,
        },
      ]
      emit('update:documentResources', currentDocs)
    }
  } finally {
    uploadingDocs.value = false
    docUploadPercent.value = 0
    docUploadLabel.value = ''
  }
}

function onDocumentFileChange(event: Event) {
  const target = event.target as HTMLInputElement
  void processDocumentFiles(target.files)
  target.value = ''
}

function onDocumentDrop(event: DragEvent) {
  docDragOver.value = false
  if (controlsLocked.value) return
  void processDocumentFiles(event.dataTransfer?.files ?? null)
}

function addExternalDocumentLink() {
  if (controlsLocked.value) return
  mediaError.value = ''
  const title = docLinkTitle.value.trim()
  const url = docLinkUrl.value.trim()

  if (!title) {
    mediaError.value = 'Vui lòng nhập tên hiển thị cho tài liệu đính kèm.'
    return
  }
  if (!isValidHttpUrl(url)) {
    mediaError.value = 'Liên kết tài liệu phải bắt đầu bằng http:// hoặc https://.'
    return
  }

  const next: LessonResourceInput = {
    mediaKind: 'DOCUMENT',
    provider: 'EXTERNAL',
    sourceUrl: url,
    fileName: title,
    fileFormat: extractFileExtension(url) ?? 'LINK',
    fileSizeBytes: null,
  }
  emit('update:documentResources', [...props.documentResources, next])
  docLinkTitle.value = ''
  docLinkUrl.value = ''
  showDocLinkForm.value = false
}

function updateDocumentTitle(index: number, nextTitle: string) {
  const copy = props.documentResources.map((item, idx) =>
    idx === index ? { ...item, fileName: nextTitle } : item,
  )
  emit('update:documentResources', copy)
}

function removeDocument(index: number) {
  if (controlsLocked.value) return
  const copy = props.documentResources.filter((_, idx) => idx !== index)
  emit('update:documentResources', copy)
}
</script>

<template>
  <div class="res-editor">
    <!-- VIDEO SECTION -->
    <section class="res-section">
      <div class="res-section-head">
        <div>
          <span class="res-kicker">VIDEO BÀI GIẢNG</span>
          <h3>Nguồn phát video (tùy chọn)</h3>
        </div>
        <button
          v-if="hasVideoAttachment"
          type="button"
          class="res-clear-btn"
          :disabled="controlsLocked"
          @click="clearVideo"
        >
          <Trash2 :size="13" /> Gỡ video
        </button>
      </div>

      <div class="res-provider-tabs" role="tablist" aria-label="Chọn nguồn video">
        <button
          type="button"
          role="tab"
          class="res-provider-tab"
          :class="{ active: activeVideoProvider === 'YOUTUBE' }"
          :aria-selected="activeVideoProvider === 'YOUTUBE'"
          :disabled="controlsLocked"
          @click="selectVideoProvider('YOUTUBE')"
        >
          <Youtube :size="15" /> YouTube
        </button>
        <button
          type="button"
          role="tab"
          class="res-provider-tab"
          :class="{ active: activeVideoProvider === 'CLOUDINARY' }"
          :aria-selected="activeVideoProvider === 'CLOUDINARY'"
          :disabled="controlsLocked"
          @click="selectVideoProvider('CLOUDINARY')"
        >
          <UploadCloud :size="15" /> Tải lên Cloudinary
        </button>
        <button
          type="button"
          role="tab"
          class="res-provider-tab"
          :class="{ active: activeVideoProvider === 'EXTERNAL' }"
          :aria-selected="activeVideoProvider === 'EXTERNAL'"
          :disabled="controlsLocked"
          @click="selectVideoProvider('EXTERNAL')"
        >
          <Link2 :size="15" /> Liên kết ngoài
        </button>
      </div>

      <!-- YouTube -->
      <div v-if="activeVideoProvider === 'YOUTUBE'" class="res-panel">
        <div class="ch-field">
          <label for="lesson-youtube-url">Đường dẫn video YouTube</label>
          <input
            id="lesson-youtube-url"
            type="url"
            maxlength="2000"
            :value="videoUrlDraft"
            :disabled="controlsLocked"
            placeholder="https://www.youtube.com/watch?v=... hoặc https://youtu.be/..."
            @input="handleVideoUrlInput(($event.target as HTMLInputElement).value)"
          />
          <small class="ch-hint">
            Hỗ trợ liên kết YouTube chuẩn, youtu.be, Shorts hoặc nhúng (embed).
          </small>
        </div>

        <div v-if="youtubeEmbedUrl" class="res-video-preview">
          <iframe
            :src="youtubeEmbedUrl"
            title="Xem trước video YouTube"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowfullscreen
          />
        </div>
        <p
          v-else-if="videoUrlDraft.trim()"
          class="res-inline-warn"
        >
          Chưa nhận diện được mã video YouTube hợp lệ từ đường dẫn này.
        </p>
      </div>

      <!-- Upload video (Cloudinary Signed Direct Upload) -->
      <div v-else-if="activeVideoProvider === 'CLOUDINARY'" class="res-panel">
        <input
          ref="videoInputRef"
          type="file"
          accept="video/mp4,video/webm,video/quicktime,.mp4,.webm,.mov"
          class="res-hidden-input"
          :disabled="controlsLocked"
          @change="onVideoFileChange"
        />

        <div v-if="uploadingVideo" class="res-upload-progress" role="status">
          <div class="res-upload-progress-head">
            <span class="res-upload-progress-title">
              <Loader2 :size="15" class="spinning" />
              Đang tải video lên Cloudinary: {{ uploadingVideoName }}
            </span>
            <strong>{{ videoUploadPercent }}%</strong>
          </div>
          <div class="res-progress-track">
            <div class="res-progress-fill" :style="{ width: `${videoUploadPercent}%` }" />
          </div>
        </div>

        <div
          v-else
          class="res-dropzone"
          :class="{ dragging: videoDragOver, disabled: controlsLocked }"
          @dragover.prevent="videoDragOver = !controlsLocked"
          @dragleave.prevent="videoDragOver = false"
          @drop.prevent="onVideoDrop"
          @click="!controlsLocked && videoInputRef?.click()"
        >
          <div class="res-dropzone-icon">
            <UploadCloud :size="22" />
          </div>
          <strong>Kéo thả tệp video vào đây hoặc nhấn để chọn tệp</strong>
          <span>Hỗ trợ MP4, WebM, MOV · Tối đa 500 MB · Tải thẳng lên Cloudinary (hỗ trợ chỉnh chất lượng 360p–1080p)</span>
        </div>

        <div
          v-if="videoResource?.provider === 'CLOUDINARY'"
          class="res-uploaded-card"
        >
          <div class="res-uploaded-meta">
            <Film :size="17" />
            <div>
              <strong>{{ videoResource.fileName }}</strong>
              <span>
                {{ videoResource.fileFormat || 'VIDEO' }}
                <template v-if="videoResource.fileSizeBytes">
                  · {{ formatFileSize(videoResource.fileSizeBytes) }}
                </template>
                · {{ providerLabel(videoResource.provider) }}
              </span>
            </div>
            <CheckCircle2 :size="17" class="res-ok-icon" />
          </div>

          <div v-if="videoResource.sourceUrl" class="res-video-preview native">
            <LessonVideoPlayer
              :src="videoResource.sourceUrl"
              :title="videoResource.fileName"
              :provider="videoResource.provider"
            />
          </div>
        </div>
      </div>

      <!-- External URL -->
      <div v-else class="res-panel">
        <div class="ch-field">
          <label for="lesson-external-video-url">Liên kết tệp video trực tiếp</label>
          <input
            id="lesson-external-video-url"
            type="url"
            maxlength="2000"
            :value="videoUrlDraft"
            :disabled="controlsLocked"
            placeholder="https://cdn.example.com/lessons/bai-1.mp4"
            @input="handleVideoUrlInput(($event.target as HTMLInputElement).value)"
          />
          <small class="ch-hint">
            Nhập URL video công khai (MP4/WebM) bắt đầu bằng https://.
          </small>
        </div>

        <div
          v-if="videoResource?.provider === 'EXTERNAL' && isValidHttpUrl(videoResource.sourceUrl)"
          class="res-video-preview native"
        >
          <LessonVideoPlayer
            :src="videoResource.sourceUrl"
            :title="videoResource.fileName"
            :provider="videoResource.provider"
          />
        </div>
      </div>
    </section>

    <!-- DOCUMENTS SECTION -->
    <section class="res-section">
      <div class="res-section-head">
        <div>
          <span class="res-kicker">TÀI LIỆU ĐÍNH KÈM</span>
          <h3>Tài nguyên học tập ({{ documentResources.length }})</h3>
        </div>
        <div class="res-doc-actions">
          <button
            type="button"
            class="res-mini-btn"
            :disabled="controlsLocked"
            @click="docInputRef?.click()"
          >
            <UploadCloud :size="14" /> Tải tệp
          </button>
          <button
            type="button"
            class="res-mini-btn"
            :disabled="controlsLocked"
            @click="showDocLinkForm = !showDocLinkForm"
          >
            <Plus :size="14" /> Thêm liên kết
          </button>
        </div>
      </div>

      <input
        ref="docInputRef"
        type="file"
        multiple
        accept=".pdf,.doc,.docx,.ppt,.pptx,.xls,.xlsx,.zip,.txt,.md"
        class="res-hidden-input"
        :disabled="controlsLocked"
        @change="onDocumentFileChange"
      />

      <div v-if="uploadingDocs" class="res-upload-progress" role="status">
        <div class="res-upload-progress-head">
          <span class="res-upload-progress-title">
            <Loader2 :size="15" class="spinning" />
            {{ docUploadLabel }}
          </span>
          <strong>{{ docUploadPercent }}%</strong>
        </div>
        <div class="res-progress-track">
          <div class="res-progress-fill" :style="{ width: `${docUploadPercent}%` }" />
        </div>
      </div>

      <div
        v-else
        class="res-dropzone compact"
        :class="{ dragging: docDragOver, disabled: controlsLocked }"
        @dragover.prevent="docDragOver = !controlsLocked"
        @dragleave.prevent="docDragOver = false"
        @drop.prevent="onDocumentDrop"
        @click="!controlsLocked && docInputRef?.click()"
      >
        <FileText :size="18" />
        <span>Kéo thả tài liệu (PDF, Word, Slide, ZIP — tối đa 50 MB/tệp) để tải thẳng lên Cloudinary</span>
      </div>

      <div v-if="showDocLinkForm" class="res-link-form">
        <div class="res-link-grid">
          <input
            v-model="docLinkTitle"
            type="text"
            maxlength="255"
            :disabled="controlsLocked"
            placeholder="Tên tài liệu (VD: Slide bài giảng Chương 1)"
          />
          <input
            v-model="docLinkUrl"
            type="url"
            maxlength="2000"
            :disabled="controlsLocked"
            placeholder="https://drive.google.com/..."
          />
        </div>
        <div class="res-link-form-actions">
          <button
            type="button"
            class="btn ghost-btn res-btn-sm"
            :disabled="controlsLocked"
            @click="showDocLinkForm = false"
          >
            Đóng
          </button>
          <button
            type="button"
            class="btn primary-btn res-btn-sm"
            :disabled="controlsLocked"
            @click="addExternalDocumentLink"
          >
            Thêm tài liệu
          </button>
        </div>
      </div>

      <div v-if="documentResources.length" class="res-doc-list">
        <div
          v-for="(doc, index) in documentResources"
          :key="doc.id ?? `${doc.providerPublicId ?? doc.fileName}-${index}`"
          class="res-doc-row"
        >
          <div class="res-doc-icon">
            <component :is="doc.provider === 'EXTERNAL' ? ExternalLink : FileText" :size="16" />
          </div>
          <div class="res-doc-info">
            <input
              type="text"
              class="res-doc-title-input"
              :value="doc.fileName"
              maxlength="255"
              :disabled="controlsLocked"
              aria-label="Tên tài liệu"
              @input="updateDocumentTitle(index, ($event.target as HTMLInputElement).value)"
            />
            <span class="res-doc-meta">
              {{ doc.fileFormat || 'FILE' }}
              <template v-if="doc.fileSizeBytes">· {{ formatFileSize(doc.fileSizeBytes) }}</template>
              · {{ providerLabel(doc.provider) }}
            </span>
          </div>
          <button
            type="button"
            class="ch-icon-btn danger"
            aria-label="Xóa tài liệu"
            :disabled="controlsLocked"
            @click="removeDocument(index)"
          >
            <Trash2 :size="15" />
          </button>
        </div>
      </div>
    </section>

    <p v-if="mediaError" class="ch-error-banner" role="alert">
      {{ mediaError }}
    </p>
  </div>
</template>

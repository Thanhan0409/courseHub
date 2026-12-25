<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import {
  Check,
  ChevronLeft,
  ChevronRight,
  Gauge,
  Maximize,
  Minimize,
  Pause,
  PictureInPicture2,
  Play,
  RotateCcw,
  RotateCw,
  Settings,
  SlidersHorizontal,
  Volume2,
  VolumeX,
} from 'lucide-vue-next'
import type { LessonResourceProvider } from '../../../models/chapter'
import {
  buildCloudinaryQualityUrl,
  formatDurationSeconds,
  isCloudinaryVideoUrl,
  type VideoQualityKey,
} from '../../../utils/lessonMedia'

interface QualityOption {
  key: VideoQualityKey
  label: string
  badge?: string
}

const PLAYBACK_RATES = [0.5, 0.75, 1, 1.25, 1.5, 1.75, 2]

const props = withDefaults(
  defineProps<{
    src: string
    title?: string
    provider?: LessonResourceProvider
    qualitySources?: Partial<Record<VideoQualityKey, string>>
  }>(),
  {
    title: '',
    provider: 'EXTERNAL',
    qualitySources: () => ({}),
  },
)

const containerRef = ref<HTMLElement | null>(null)
const videoRef = ref<HTMLVideoElement | null>(null)
const settingsMenuRef = ref<HTMLElement | null>(null)

const isPlaying = ref(false)
const isBuffering = ref(false)
const currentTime = ref(0)
const duration = ref(0)
const bufferedPercent = ref(0)
const volume = ref(1)
const isMuted = ref(false)
const playbackRate = ref(1)
const isFullscreen = ref(false)
const controlsVisible = ref(true)
const hoverTime = ref<number | null>(null)
const hoverPercent = ref(0)

const nativeHeight = ref<number>(0)
const selectedQuality = ref<VideoQualityKey>('auto')
const settingsOpen = ref(false)
const settingsView = ref<'root' | 'quality' | 'speed'>('root')
const qualityToast = ref('')

let hideControlsTimer: ReturnType<typeof setTimeout> | null = null
let toastTimer: ReturnType<typeof setTimeout> | null = null

const supportsAdaptiveRenditions = computed(
  () =>
    Object.keys(props.qualitySources ?? {}).length > 0 || isCloudinaryVideoUrl(props.src),
)

const resolvedSrc = computed(() => {
  const custom = props.qualitySources?.[selectedQuality.value]
  if (custom) return custom
  if (isCloudinaryVideoUrl(props.src)) {
    return buildCloudinaryQualityUrl(props.src, selectedQuality.value)
  }
  return props.src
})

const effectiveAutoLabel = computed(() => {
  if (nativeHeight.value >= 1080) return '1080p'
  if (nativeHeight.value >= 720) return '720p'
  if (nativeHeight.value >= 480) return '480p'
  if (nativeHeight.value > 0) return `${nativeHeight.value}p`
  return 'HD'
})

const qualityOptions = computed<QualityOption[]>(() => {
  const maxHeight = nativeHeight.value || 1080
  const list: QualityOption[] = []

  if (maxHeight >= 1000) {
    list.push({ key: '1080p', label: '1080p', badge: 'HD' })
  }
  if (maxHeight >= 680) {
    list.push({ key: '720p', label: '720p', badge: 'HD' })
  }
  list.push({ key: '480p', label: '480p' })
  list.push({ key: '360p', label: '360p' })
  list.push({ key: 'auto', label: `Tự động (${effectiveAutoLabel.value})` })
  return list
})

const currentQualityLabel = computed(() => {
  if (selectedQuality.value === 'auto') {
    return `Tự động (${effectiveAutoLabel.value})`
  }
  return selectedQuality.value
})

const isHdActive = computed(() => {
  if (selectedQuality.value === '1080p' || selectedQuality.value === '720p') return true
  if (selectedQuality.value === 'auto') {
    return nativeHeight.value === 0 || nativeHeight.value >= 720
  }
  return false
})

const progressPercent = computed(() => {
  if (!duration.value || duration.value <= 0) return 0
  return Math.min(100, Math.max(0, (currentTime.value / duration.value) * 100))
})

const supportsPiP = computed(
  () => typeof document !== 'undefined' && Boolean(document.pictureInPictureEnabled),
)

watch(
  () => props.src,
  () => {
    isPlaying.value = false
    currentTime.value = 0
    duration.value = 0
    bufferedPercent.value = 0
    nativeHeight.value = 0
    selectedQuality.value = 'auto'
    settingsOpen.value = false
    settingsView.value = 'root'
  },
)

function showToast(message: string) {
  qualityToast.value = message
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    qualityToast.value = ''
  }, 2200)
}

function scheduleHideControls() {
  if (hideControlsTimer) clearTimeout(hideControlsTimer)
  if (!isPlaying.value || settingsOpen.value) {
    controlsVisible.value = true
    return
  }
  hideControlsTimer = setTimeout(() => {
    if (isPlaying.value && !settingsOpen.value) {
      controlsVisible.value = false
    }
  }, 2500)
}

function revealControls() {
  controlsVisible.value = true
  scheduleHideControls()
}

function togglePlay() {
  const video = videoRef.value
  if (!video) return
  if (video.paused || video.ended) {
    void video.play()
  } else {
    video.pause()
  }
  revealControls()
}

function seekBy(deltaSeconds: number) {
  const video = videoRef.value
  if (!video || !duration.value) return
  video.currentTime = Math.max(0, Math.min(duration.value, video.currentTime + deltaSeconds))
  currentTime.value = video.currentTime
  revealControls()
}

function handleSeekClick(event: MouseEvent) {
  const target = event.currentTarget as HTMLElement | null
  const video = videoRef.value
  if (!target || !video || !duration.value) return
  const rect = target.getBoundingClientRect()
  const ratio = Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width))
  video.currentTime = ratio * duration.value
  currentTime.value = video.currentTime
}

function handleSeekHover(event: MouseEvent) {
  const target = event.currentTarget as HTMLElement | null
  if (!target || !duration.value) return
  const rect = target.getBoundingClientRect()
  const ratio = Math.min(1, Math.max(0, (event.clientX - rect.left) / rect.width))
  hoverPercent.value = ratio * 100
  hoverTime.value = ratio * duration.value
}

function clearSeekHover() {
  hoverTime.value = null
}

function toggleMute() {
  const video = videoRef.value
  if (!video) return
  video.muted = !video.muted
  isMuted.value = video.muted
  if (!video.muted && video.volume === 0) {
    video.volume = 0.6
    volume.value = 0.6
  }
}

function handleVolumeInput(event: Event) {
  const video = videoRef.value
  if (!video) return
  const next = Number((event.target as HTMLInputElement).value)
  video.volume = next
  video.muted = next === 0
  volume.value = next
  isMuted.value = video.muted
}

function toggleSettings() {
  settingsOpen.value = !settingsOpen.value
  settingsView.value = 'root'
  revealControls()
}

function selectPlaybackRate(rate: number) {
  const video = videoRef.value
  playbackRate.value = rate
  if (video) {
    video.playbackRate = rate
  }
  settingsOpen.value = false
  settingsView.value = 'root'
  showToast(`Tốc độ phát: ${rate === 1 ? 'Chuẩn (1x)' : `${rate}x`}`)
}

function selectQuality(quality: VideoQualityKey) {
  const previousSrc = resolvedSrc.value
  selectedQuality.value = quality
  settingsOpen.value = false
  settingsView.value = 'root'

  const video = videoRef.value
  const nextSrc = resolvedSrc.value

  if (video && nextSrc !== previousSrc) {
    const savedTime = video.currentTime
    const wasPlaying = !video.paused && !video.ended
    const savedRate = video.playbackRate

    isBuffering.value = true
    video.src = nextSrc
    video.load()

    const restore = () => {
      video.currentTime = Math.min(savedTime, video.duration || savedTime)
      video.playbackRate = savedRate
      isBuffering.value = false
      if (wasPlaying) {
        void video.play()
      }
    }
    video.addEventListener('loadedmetadata', restore, { once: true })
  }

  showToast(`Chất lượng: ${quality === 'auto' ? `Tự động (${effectiveAutoLabel.value})` : quality}`)
}

async function togglePiP() {
  const video = videoRef.value
  if (!video || !supportsPiP.value) return
  try {
    if (document.pictureInPictureElement) {
      await document.exitPictureInPicture()
    } else {
      await video.requestPictureInPicture()
    }
  } catch {
    // Ignore unsupported PiP errors
  }
}

async function toggleFullscreen() {
  const el = containerRef.value
  if (!el) return
  try {
    if (document.fullscreenElement) {
      await document.exitFullscreen()
    } else {
      await el.requestFullscreen()
    }
  } catch {
    // Ignore fullscreen rejections
  }
}

function handleFullscreenChange() {
  isFullscreen.value = document.fullscreenElement === containerRef.value
}

function handleKeydown(event: KeyboardEvent) {
  const tag = (event.target as HTMLElement | null)?.tagName
  if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return

  if (event.code === 'Space' || event.key.toLowerCase() === 'k') {
    event.preventDefault()
    togglePlay()
  } else if (event.key === 'ArrowLeft') {
    event.preventDefault()
    seekBy(-5)
  } else if (event.key === 'ArrowRight') {
    event.preventDefault()
    seekBy(5)
  } else if (event.key.toLowerCase() === 'm') {
    event.preventDefault()
    toggleMute()
  } else if (event.key.toLowerCase() === 'f') {
    event.preventDefault()
    void toggleFullscreen()
  } else if (event.key === 'Escape' && settingsOpen.value) {
    settingsOpen.value = false
  }
}

function handleDocumentClick(event: MouseEvent) {
  if (!settingsOpen.value) return
  const target = event.target as Node | null
  if (target && settingsMenuRef.value && !settingsMenuRef.value.contains(target)) {
    settingsOpen.value = false
    settingsView.value = 'root'
  }
}

function onLoadedMetadata() {
  const video = videoRef.value
  if (!video) return
  duration.value = Number.isFinite(video.duration) ? video.duration : 0
  nativeHeight.value = video.videoHeight || 0
  video.playbackRate = playbackRate.value
  isBuffering.value = false
}

function onTimeUpdate() {
  const video = videoRef.value
  if (!video) return
  currentTime.value = video.currentTime
  if (video.buffered.length > 0 && duration.value > 0) {
    const end = video.buffered.end(video.buffered.length - 1)
    bufferedPercent.value = Math.min(100, (end / duration.value) * 100)
  }
}

function onPlay() {
  isPlaying.value = true
  isBuffering.value = false
  scheduleHideControls()
}

function onPause() {
  isPlaying.value = false
  controlsVisible.value = true
  if (hideControlsTimer) clearTimeout(hideControlsTimer)
}

onMounted(() => {
  document.addEventListener('fullscreenchange', handleFullscreenChange)
  document.addEventListener('mousedown', handleDocumentClick)
})

onBeforeUnmount(() => {
  if (hideControlsTimer) clearTimeout(hideControlsTimer)
  if (toastTimer) clearTimeout(toastTimer)
  document.removeEventListener('fullscreenchange', handleFullscreenChange)
  document.removeEventListener('mousedown', handleDocumentClick)
})
</script>

<template>
  <div
    ref="containerRef"
    class="lvp-root"
    :class="{ 'is-idle': !controlsVisible && isPlaying, 'is-fullscreen': isFullscreen }"
    tabindex="0"
    :aria-label="title ? `Trình phát video: ${title}` : 'Trình phát video bài giảng'"
    @mousemove="revealControls"
    @mouseleave="scheduleHideControls"
    @keydown="handleKeydown"
  >
    <video
      ref="videoRef"
      class="lvp-video"
      :src="resolvedSrc"
      preload="metadata"
      playsinline
      @click="togglePlay"
      @dblclick="toggleFullscreen"
      @loadedmetadata="onLoadedMetadata"
      @timeupdate="onTimeUpdate"
      @play="onPlay"
      @pause="onPause"
      @waiting="isBuffering = true"
      @playing="isBuffering = false"
      @ended="onPause"
    />

    <!-- Center play overlay when paused -->
    <button
      v-if="!isPlaying && !isBuffering"
      type="button"
      class="lvp-center-play"
      aria-label="Phát video"
      @click="togglePlay"
    >
      <Play :size="30" fill="currentColor" />
    </button>

    <!-- Buffering spinner -->
    <div v-if="isBuffering" class="lvp-spinner" aria-label="Đang tải video" />

    <!-- Quality / speed toast -->
    <div v-if="qualityToast" class="lvp-toast" role="status">
      {{ qualityToast }}
    </div>

    <!-- Bottom controls -->
    <div class="lvp-controls" :class="{ visible: controlsVisible || !isPlaying || settingsOpen }">
      <!-- Progress bar -->
      <div
        class="lvp-progress-wrap"
        role="slider"
        aria-label="Tiến độ video"
        :aria-valuemin="0"
        :aria-valuemax="Math.round(duration)"
        :aria-valuenow="Math.round(currentTime)"
        @click="handleSeekClick"
        @mousemove="handleSeekHover"
        @mouseleave="clearSeekHover"
      >
        <div
          v-if="hoverTime !== null"
          class="lvp-hover-time"
          :style="{ left: `${hoverPercent}%` }"
        >
          {{ formatDurationSeconds(hoverTime) }}
        </div>
        <div class="lvp-progress-track">
          <div class="lvp-progress-buffered" :style="{ width: `${bufferedPercent}%` }" />
          <div class="lvp-progress-filled" :style="{ width: `${progressPercent}%` }">
            <span class="lvp-progress-thumb" />
          </div>
        </div>
      </div>

      <!-- Buttons row -->
      <div class="lvp-bar">
        <div class="lvp-bar-left">
          <button
            type="button"
            class="lvp-btn"
            :aria-label="isPlaying ? 'Tạm dừng' : 'Phát'"
            @click="togglePlay"
          >
            <Pause v-if="isPlaying" :size="18" fill="currentColor" />
            <Play v-else :size="18" fill="currentColor" />
          </button>

          <button
            type="button"
            class="lvp-btn"
            title="Tua lùi 10 giây"
            aria-label="Tua lùi 10 giây"
            @click="seekBy(-10)"
          >
            <RotateCcw :size="16" />
          </button>

          <button
            type="button"
            class="lvp-btn"
            title="Tua tới 10 giây"
            aria-label="Tua tới 10 giây"
            @click="seekBy(10)"
          >
            <RotateCw :size="16" />
          </button>

          <div class="lvp-volume-group">
            <button
              type="button"
              class="lvp-btn"
              :aria-label="isMuted || volume === 0 ? 'Bật âm thanh' : 'Tắt âm thanh'"
              @click="toggleMute"
            >
              <VolumeX v-if="isMuted || volume === 0" :size="18" />
              <Volume2 v-else :size="18" />
            </button>
            <input
              type="range"
              min="0"
              max="1"
              step="0.05"
              class="lvp-volume-slider"
              :value="isMuted ? 0 : volume"
              aria-label="Âm lượng"
              @input="handleVolumeInput"
            />
          </div>

          <span class="lvp-time">
            {{ formatDurationSeconds(currentTime) }} / {{ formatDurationSeconds(duration) }}
          </span>
        </div>

        <div class="lvp-bar-right">
          <!-- YouTube-style Settings (Quality & Speed) -->
          <div ref="settingsMenuRef" class="lvp-settings-wrap">
            <button
              type="button"
              class="lvp-btn lvp-settings-trigger"
              :class="{ active: settingsOpen }"
              title="Cài đặt chất lượng & tốc độ"
              aria-label="Cài đặt video"
              :aria-expanded="settingsOpen"
              @click.stop="toggleSettings"
            >
              <Settings :size="18" :class="{ spun: settingsOpen }" />
              <span v-if="isHdActive" class="lvp-hd-badge">HD</span>
            </button>

            <div
              v-if="settingsOpen"
              class="lvp-settings-menu"
              role="menu"
              @click.stop
            >
              <!-- Root menu -->
              <template v-if="settingsView === 'root'">
                <button
                  type="button"
                  class="lvp-menu-item"
                  role="menuitem"
                  @click="settingsView = 'speed'"
                >
                  <span class="lvp-menu-left">
                    <Gauge :size="15" /> Tốc độ phát
                  </span>
                  <span class="lvp-menu-right">
                    {{ playbackRate === 1 ? 'Chuẩn' : `${playbackRate}x` }}
                    <ChevronRight :size="14" />
                  </span>
                </button>

                <button
                  type="button"
                  class="lvp-menu-item"
                  role="menuitem"
                  @click="settingsView = 'quality'"
                >
                  <span class="lvp-menu-left">
                    <SlidersHorizontal :size="15" /> Chất lượng
                  </span>
                  <span class="lvp-menu-right">
                    {{ currentQualityLabel }}
                    <ChevronRight :size="14" />
                  </span>
                </button>
              </template>

              <!-- Quality submenu -->
              <template v-else-if="settingsView === 'quality'">
                <button
                  type="button"
                  class="lvp-menu-back"
                  @click="settingsView = 'root'"
                >
                  <ChevronLeft :size="15" /> Chất lượng video
                </button>

                <button
                  v-for="opt in qualityOptions"
                  :key="opt.key"
                  type="button"
                  class="lvp-menu-item"
                  :class="{ selected: selectedQuality === opt.key }"
                  role="menuitemradio"
                  :aria-checked="selectedQuality === opt.key"
                  @click="selectQuality(opt.key)"
                >
                  <span class="lvp-menu-left">
                    <span class="lvp-check-slot">
                      <Check v-if="selectedQuality === opt.key" :size="14" />
                    </span>
                    {{ opt.label }}
                    <sup v-if="opt.badge" class="lvp-option-hd">{{ opt.badge }}</sup>
                  </span>
                </button>

                <p v-if="!supportsAdaptiveRenditions" class="lvp-menu-note">
                  Video liên kết ngoài nguồn đơn: tải video trực tiếp lên Cloudinary để kích hoạt chuyển độ phân giải thực 360p–1080p.
                </p>
              </template>

              <!-- Playback speed submenu -->
              <template v-else>
                <button
                  type="button"
                  class="lvp-menu-back"
                  @click="settingsView = 'root'"
                >
                  <ChevronLeft :size="15" /> Tốc độ phát
                </button>

                <button
                  v-for="rate in PLAYBACK_RATES"
                  :key="rate"
                  type="button"
                  class="lvp-menu-item"
                  :class="{ selected: playbackRate === rate }"
                  role="menuitemradio"
                  :aria-checked="playbackRate === rate"
                  @click="selectPlaybackRate(rate)"
                >
                  <span class="lvp-menu-left">
                    <span class="lvp-check-slot">
                      <Check v-if="playbackRate === rate" :size="14" />
                    </span>
                    {{ rate === 1 ? 'Chuẩn (1x)' : `${rate}x` }}
                  </span>
                </button>
              </template>
            </div>
          </div>

          <button
            v-if="supportsPiP"
            type="button"
            class="lvp-btn"
            title="Hình trong hình (PiP)"
            aria-label="Hình trong hình"
            @click="togglePiP"
          >
            <PictureInPicture2 :size="17" />
          </button>

          <button
            type="button"
            class="lvp-btn"
            :title="isFullscreen ? 'Thoát toàn màn hình' : 'Toàn màn hình'"
            :aria-label="isFullscreen ? 'Thoát toàn màn hình' : 'Toàn màn hình'"
            @click="toggleFullscreen"
          >
            <Minimize v-if="isFullscreen" :size="18" />
            <Maximize v-else :size="18" />
          </button>
        </div>
      </div>
    </div>
  </div>
</template>

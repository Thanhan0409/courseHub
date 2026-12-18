import type { LessonResource, LessonResourceProvider } from '../models/chapter'

const YOUTUBE_ID_REGEX = /^[a-zA-Z0-9_-]{11}$/

export function extractYouTubeVideoId(rawUrl: string): string | null {
  const trimmed = rawUrl.trim()
  if (!trimmed) return null
  if (YOUTUBE_ID_REGEX.test(trimmed)) return trimmed

  try {
    const parsed = new URL(trimmed.startsWith('http') ? trimmed : `https://${trimmed}`)
    const host = parsed.hostname.replace(/^www\./, '').toLowerCase()

    if (host === 'youtu.be') {
      const id = parsed.pathname.split('/').filter(Boolean)[0] ?? ''
      return YOUTUBE_ID_REGEX.test(id) ? id : null
    }

    if (host === 'youtube.com' || host === 'm.youtube.com' || host === 'youtube-nocookie.com') {
      const watchId = parsed.searchParams.get('v') ?? ''
      if (YOUTUBE_ID_REGEX.test(watchId)) return watchId

      const segments = parsed.pathname.split('/').filter(Boolean)
      const markerIndex = segments.findIndex(seg => seg === 'embed' || seg === 'shorts' || seg === 'live')
      if (markerIndex >= 0 && segments[markerIndex + 1]) {
        const candidate = segments[markerIndex + 1] ?? ''
        return YOUTUBE_ID_REGEX.test(candidate) ? candidate : null
      }
    }
  } catch {
    return null
  }

  return null
}

export function buildYouTubeEmbedUrl(rawUrl: string): string | null {
  const videoId = extractYouTubeVideoId(rawUrl)
  if (!videoId) return null
  return `https://www.youtube-nocookie.com/embed/${videoId}?rel=0`
}

export function isValidHttpUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl.trim())
    return parsed.protocol === 'http:' || parsed.protocol === 'https:'
  } catch {
    return false
  }
}

export function isBlobUrl(rawUrl: string): boolean {
  return rawUrl.trim().startsWith('blob:')
}

export function extractFileExtension(fileName: string): string | null {
  const cleaned = fileName.trim().split('?')[0] ?? ''
  const dotIndex = cleaned.lastIndexOf('.')
  if (dotIndex <= 0 || dotIndex === cleaned.length - 1) return null
  return cleaned.slice(dotIndex + 1).toUpperCase().slice(0, 30)
}

export function formatFileSize(bytes: number | null | undefined): string {
  if (bytes === null || bytes === undefined || !Number.isFinite(bytes) || bytes < 0) {
    return ''
  }
  if (bytes === 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let size = bytes
  let unitIndex = 0
  while (size >= 1024 && unitIndex < units.length - 1) {
    size /= 1024
    unitIndex += 1
  }
  const formatted = size >= 10 || unitIndex === 0 ? Math.round(size).toString() : size.toFixed(1)
  return `${formatted} ${units[unitIndex]}`
}

export function providerLabel(provider: LessonResourceProvider): string {
  if (provider === 'YOUTUBE') return 'YouTube'
  if (provider === 'CLOUDINARY') return 'Tải lên (Cloudinary)'
  return 'Liên kết ngoài'
}

export function getPrimaryVideoResource(resources: LessonResource[]): LessonResource | null {
  return resources.find(item => item.mediaKind === 'VIDEO') ?? null
}

export function getDocumentResources(resources: LessonResource[]): LessonResource[] {
  return resources.filter(item => item.mediaKind === 'DOCUMENT')
}

export type VideoQualityKey = 'auto' | '1080p' | '720p' | '480p' | '360p'

const QUALITY_HEIGHT_MAP: Record<Exclude<VideoQualityKey, 'auto'>, number> = {
  '1080p': 1080,
  '720p': 720,
  '480p': 480,
  '360p': 360,
}

export function isCloudinaryVideoUrl(rawUrl: string): boolean {
  try {
    const parsed = new URL(rawUrl.trim())
    return parsed.hostname.includes('res.cloudinary.com') && parsed.pathname.includes('/video/upload/')
  } catch {
    return false
  }
}

export function buildCloudinaryQualityUrl(rawUrl: string, quality: VideoQualityKey): string {
  if (!isCloudinaryVideoUrl(rawUrl)) return rawUrl
  const marker = '/video/upload/'
  const markerIndex = rawUrl.indexOf(marker)
  if (markerIndex < 0) return rawUrl

  const prefix = rawUrl.slice(0, markerIndex + marker.length)
  const rest = rawUrl.slice(markerIndex + marker.length)
  // Strip any previously injected c_limit,h_*,q_auto transformation segment
  const cleanedRest = rest.replace(/^c_limit,h_\d+,q_auto[^/]*\//, '')

  if (quality === 'auto') {
    return `${prefix}q_auto/${cleanedRest}`
  }

  const height = QUALITY_HEIGHT_MAP[quality]
  return `${prefix}c_limit,h_${height},q_auto/${cleanedRest}`
}

export function formatDurationSeconds(totalSeconds: number): string {
  if (!Number.isFinite(totalSeconds) || totalSeconds < 0) return '0:00'
  const rounded = Math.floor(totalSeconds)
  const hours = Math.floor(rounded / 3600)
  const minutes = Math.floor((rounded % 3600) / 60)
  const seconds = rounded % 60
  const secStr = String(seconds).padStart(2, '0')
  if (hours > 0) {
    return `${hours}:${String(minutes).padStart(2, '0')}:${secStr}`
  }
  return `${minutes}:${secStr}`
}

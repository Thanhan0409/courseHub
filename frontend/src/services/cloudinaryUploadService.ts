import { ApiClientError } from '../api/httpClient'
import type { CloudinaryDirectUploadResponseDto } from '../dtos/chapter.dto'
import type {
  CloudinaryUploadPurpose,
  CloudinaryUploadSignature,
  UploadedCloudinaryAsset,
} from '../models/chapter'
import { extractFileExtension, formatFileSize } from '../utils/lessonMedia'
import { chapterService } from './chapterService'

function uploadToCloudinary(
  signature: CloudinaryUploadSignature,
  file: File,
  onProgress?: (percent: number) => void,
): Promise<CloudinaryDirectUploadResponseDto> {
  return new Promise((resolve, reject) => {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('api_key', signature.apiKey)
    formData.append('timestamp', String(signature.timestamp))
    formData.append('folder', signature.folder)
    formData.append('signature', signature.signature)

    const xhr = new XMLHttpRequest()
    xhr.open('POST', signature.uploadUrl, true)

    xhr.upload.addEventListener('progress', (event) => {
      if (!onProgress || !event.lengthComputable || event.total <= 0) return
      const percent = Math.min(99, Math.max(0, Math.round((event.loaded / event.total) * 100)))
      onProgress(percent)
    })

    xhr.addEventListener('load', () => {
      let parsed: CloudinaryDirectUploadResponseDto | null
      try {
        parsed = JSON.parse(xhr.responseText) as CloudinaryDirectUploadResponseDto
      } catch {
        parsed = null
      }

      if (xhr.status >= 200 && xhr.status < 300 && parsed?.public_id && (parsed.secure_url || parsed.url)) {
        onProgress?.(100)
        resolve(parsed)
        return
      }

      const detail = parsed?.error?.message
      reject(
        new ApiClientError(
          detail
            ? `Tải tệp lên Cloudinary thất bại: ${detail}`
            : 'Tải tệp lên Cloudinary thất bại. Vui lòng thử lại.',
          xhr.status || 502,
          'CLOUDINARY_UPLOAD_FAILED',
        ),
      )
    })

    xhr.addEventListener('error', () => {
      reject(
        new ApiClientError(
          'Không thể kết nối máy chủ Cloudinary để tải tệp. Hãy kiểm tra mạng và thử lại.',
          0,
          'CLOUDINARY_NETWORK_ERROR',
        ),
      )
    })

    xhr.addEventListener('abort', () => {
      reject(new ApiClientError('Quá trình tải tệp lên Cloudinary đã bị hủy.', 0, 'UPLOAD_ABORTED'))
    })

    xhr.send(formData)
  })
}

export const cloudinaryUploadService = {
  async uploadFile(
    courseId: number,
    file: File,
    purpose: CloudinaryUploadPurpose,
    accessToken: string,
    onProgress?: (percent: number) => void,
  ): Promise<UploadedCloudinaryAsset> {
    const signature = await chapterService.createUploadSignature(courseId, purpose, accessToken)

    if (file.size > signature.maxFileSizeBytes) {
      throw new ApiClientError(
        `Tệp "${file.name}" vượt quá giới hạn ${formatFileSize(signature.maxFileSizeBytes)}.`,
        400,
        'FILE_TOO_LARGE',
      )
    }

    onProgress?.(0)
    const uploaded = await uploadToCloudinary(signature, file, onProgress)
    const resolvedUrl = uploaded.secure_url || uploaded.url || ''
    const resolvedFormat = (
      uploaded.format ||
      extractFileExtension(file.name) ||
      (purpose === 'LESSON_VIDEO' ? 'MP4' : 'FILE')
    )
      .toUpperCase()
      .slice(0, 30)

    return {
      providerAssetId: uploaded.asset_id ?? null,
      providerPublicId: uploaded.public_id,
      sourceUrl: resolvedUrl,
      fileName: file.name,
      fileFormat: resolvedFormat,
      fileSizeBytes: typeof uploaded.bytes === 'number' ? uploaded.bytes : file.size,
    }
  },
}

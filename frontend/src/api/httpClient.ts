import type { ApiErrorDto } from '../dtos/auth.dto'

export class ApiClientError extends Error {
  readonly status: number
  readonly code: string
  readonly fieldErrors: Record<string, string>

  constructor(
    message: string,
    status: number,
    code: string,
    fieldErrors: Record<string, string> = {},
  ) {
    super(message)
    this.name = 'ApiClientError'
    this.status = status
    this.code = code
    this.fieldErrors = fieldErrors
  }
}

const apiBaseUrl = (import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000').replace(/\/+$/, '')

interface RequestOptions {
  method: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  accessToken?: string
}

export async function requestJson<T>(path: string, options: RequestOptions): Promise<T> {
  const headers = new Headers({ Accept: 'application/json' })
  if (options.body !== undefined) headers.set('Content-Type', 'application/json')
  if (options.accessToken) headers.set('Authorization', `Bearer ${options.accessToken}`)

  let response: Response
  try {
    response = await fetch(`${apiBaseUrl}${path}`, {
      method: options.method,
      headers,
      ...(options.body === undefined ? {} : { body: JSON.stringify(options.body) }),
    })
  } catch {
    throw new ApiClientError(
      'Không thể kết nối máy chủ. Hãy kiểm tra Gateway và thử lại.',
      0,
      'NETWORK_ERROR',
    )
  }

  const payload = (await response.json().catch(() => null)) as ApiErrorDto | T | null
  if (!response.ok) {
    const error = (payload ?? {}) as ApiErrorDto
    throw new ApiClientError(
      error.message || 'Đã xảy ra lỗi. Vui lòng thử lại.',
      response.status,
      error.code || 'REQUEST_FAILED',
      error.fieldErrors || {},
    )
  }

  return payload as T
}

export function postJson<T>(path: string, body: unknown): Promise<T> {
  return requestJson<T>(path, { method: 'POST', body })
}

# CourseHub Frontend Feature Templates

Copy and adapt these templates when implementing a new domain `<domain>` (replace `Example`/`example` with the actual domain name).

## 1. DTO (`frontend/src/dtos/example.dto.ts`)

```ts
export type ExampleStatusDto = 'ACTIVE' | 'DRAFT'

export interface ExampleItemDto {
  id: string
  title: string
  status: ExampleStatusDto
  updatedAt: string
}

export interface CreateExampleRequestDto {
  title: string
}
```

## 2. Model (`frontend/src/models/example.ts`)

```ts
export type ExampleStatus = 'Đang hoạt động' | 'Bản nháp'

export interface ExampleItem {
  id: string
  title: string
  status: ExampleStatus
  updatedAt: string
}
```

## 3. Mapper (`frontend/src/mappers/exampleMapper.ts`)

```ts
import type { ExampleItemDto, ExampleStatusDto } from '../dtos/example.dto'
import type { ExampleItem, ExampleStatus } from '../models/example'

const statusLabels: Record<ExampleStatusDto, ExampleStatus> = {
  ACTIVE: 'Đang hoạt động',
  DRAFT: 'Bản nháp',
}

export function toExampleItem(dto: ExampleItemDto): ExampleItem {
  return {
    id: dto.id,
    title: dto.title,
    status: statusLabels[dto.status],
    updatedAt: dto.updatedAt,
  }
}
```

## 4. API Client (`frontend/src/api/exampleApi.ts`)

```ts
import type { CreateExampleRequestDto, ExampleItemDto } from '../dtos/example.dto'
import { requestJson } from './httpClient'

export const exampleApi = {
  list(accessToken: string) {
    return requestJson<ExampleItemDto[]>('/api/examples', {
      method: 'GET',
      accessToken,
    })
  },

  create(request: CreateExampleRequestDto, accessToken: string) {
    return requestJson<ExampleItemDto>('/api/examples', {
      method: 'POST',
      body: request,
      accessToken,
    })
  },
}
```

## 5. Service (`frontend/src/services/exampleService.ts`)

```ts
import { exampleApi } from '../api/exampleApi'
import { toExampleItem } from '../mappers/exampleMapper'
import type { ExampleItem } from '../models/example'

export const exampleService = {
  async list(accessToken: string): Promise<ExampleItem[]> {
    const items = await exampleApi.list(accessToken)
    return items.map(toExampleItem)
  },

  async create(title: string, accessToken: string): Promise<ExampleItem> {
    const item = await exampleApi.create({ title }, accessToken)
    return toExampleItem(item)
  },
}
```

## 6. Pinia Setup Store (`frontend/src/stores/example.ts`)

```ts
import { ref } from 'vue'
import { defineStore } from 'pinia'
import { ApiClientError } from '../api/httpClient'
import type { ExampleItem } from '../models/example'
import { exampleService } from '../services/exampleService'
import { useAuthStore } from './auth'

export const useExampleStore = defineStore('example', () => {
  const items = ref<ExampleItem[]>([])
  const pending = ref(false)
  const error = ref('')
  const errorCode = ref('')
  const fieldErrors = ref<Record<string, string>>({})

  function clearError() {
    error.value = ''
    errorCode.value = ''
    fieldErrors.value = {}
  }

  function setError(cause: unknown) {
    if (cause instanceof ApiClientError) {
      error.value = cause.message
      errorCode.value = cause.code
      fieldErrors.value = cause.fieldErrors
      return
    }
    error.value = 'Đã xảy ra lỗi. Vui lòng thử lại.'
    errorCode.value = 'UNKNOWN_ERROR'
  }

  async function loadItems(): Promise<boolean> {
    clearError()
    const auth = useAuthStore()
    if (!(await auth.ensureValidSession())) return false

    pending.value = true
    try {
      items.value = await exampleService.list(auth.accessToken)
      return true
    } catch (cause) {
      setError(cause)
      return false
    } finally {
      pending.value = false
    }
  }

  return {
    items,
    pending,
    error,
    errorCode,
    fieldErrors,
    clearError,
    loadItems,
  }
})
```

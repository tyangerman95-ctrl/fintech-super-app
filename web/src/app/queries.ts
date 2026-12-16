import { QueryClient } from '@tanstack/vue-query'
import { ApiError } from '@/shared/api/errors'

const MAX_RETRIES = 2

export function createQueries(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: 10_000,
        retry: (failures, error) =>
          failures < MAX_RETRIES &&
          error instanceof ApiError &&
          (error.status === 0 || error.status === 429 || error.status >= 500),
      },
      mutations: { retry: false },
    },
  })
}

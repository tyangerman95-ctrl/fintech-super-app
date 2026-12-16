import { infiniteQueryOptions } from '@tanstack/vue-query'

const PAGE_SIZE = 20

export interface PageRequest {
  limit: number
  before?: string
}

export function pagesOf<Page extends { nextBefore: string | null }>(
  queryKey: readonly string[],
  read: (request: PageRequest) => Promise<Page>,
) {
  return infiniteQueryOptions({
    queryKey,
    queryFn: ({ pageParam }) =>
      read(pageParam === undefined ? { limit: PAGE_SIZE } : { limit: PAGE_SIZE, before: pageParam }),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (page) => page.nextBefore ?? undefined,
  })
}

import { queryOptions, useInfiniteQuery, useQueries } from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, bank } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/bank'
import { pagesOf, type PageRequest } from '@/shared/api/pages'

export type StatementLine = components['schemas']['StatementLineResponse']

const LATEST_COUNT = 5

function readStatement(accountId: string, query: PageRequest) {
  return answerOf(bank.GET('/v1/accounts/{accountId}/statement', { params: { path: { accountId }, query } }))
}

export function useStatement(accountId: () => string) {
  return useInfiniteQuery(
    computed(() => pagesOf(['statement', accountId()], (query) => readStatement(accountId(), query))),
  )
}

export function useLatestLines(accountIds: () => string[]) {
  return useQueries({
    queries: computed(() =>
      accountIds().map((accountId) =>
        queryOptions({
          queryKey: ['statement', accountId, 'latest'],
          queryFn: () => readStatement(accountId, { limit: LATEST_COUNT }),
        }),
      ),
    ),
    combine: (results) => ({
      lines: newestFirst(results.flatMap(({ data }) => data?.lines ?? [])).slice(0, LATEST_COUNT),
      error: results.find(({ error }) => error !== null)?.error ?? null,
      isPending: results.some(({ isPending }) => isPending),
      retry: () => results.forEach(({ refetch }) => void refetch()),
    }),
  })
}

export function newestFirst(lines: StatementLine[]): StatementLine[] {
  return lines.toSorted((one, other) => Date.parse(other.postedAt) - Date.parse(one.postedAt))
}

export function signedAmount({ direction, amount }: StatementLine): number {
  return direction === 'CREDIT' ? amount : -amount
}

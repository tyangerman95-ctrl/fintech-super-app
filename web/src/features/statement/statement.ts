import { infiniteQueryOptions, queryOptions, useInfiniteQuery, useQueries } from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, bank } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/bank'
import { dayTitle } from '@/shared/dates/dates'

export type StatementLine = components['schemas']['StatementLineResponse']

const PAGE_SIZE = 20
const LATEST_COUNT = 5

function readStatement(accountId: string, limit: number, before?: string) {
  return answerOf(
    bank.GET('/v1/accounts/{accountId}/statement', {
      params: { path: { accountId }, query: before === undefined ? { limit } : { limit, before } },
    }),
  )
}

export function useStatement(accountId: () => string) {
  return useInfiniteQuery(
    computed(() =>
      infiniteQueryOptions({
        queryKey: ['statement', accountId()],
        queryFn: ({ pageParam }) => readStatement(accountId(), PAGE_SIZE, pageParam),
        initialPageParam: undefined as string | undefined,
        getNextPageParam: (page) => page.nextBefore ?? undefined,
      }),
    ),
  )
}

export function useLatestLines(accountIds: () => string[]) {
  return useQueries({
    queries: computed(() =>
      accountIds().map((accountId) =>
        queryOptions({
          queryKey: ['statement', accountId, 'latest'],
          queryFn: () => readStatement(accountId, LATEST_COUNT),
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

export interface StatementDay {
  title: string
  lines: StatementLine[]
}

export function groupByDay(lines: StatementLine[], locale: string, now = new Date()): StatementDay[] {
  const days: StatementDay[] = []
  for (const line of lines) {
    const title = dayTitle(line.postedAt, locale, now)
    const last = days.at(-1)
    if (last?.title === title) {
      last.lines.push(line)
    } else {
      days.push({ title, lines: [line] })
    }
  }
  return days
}

export function signedAmount({ direction, amount }: StatementLine): number {
  return direction === 'CREDIT' ? amount : -amount
}

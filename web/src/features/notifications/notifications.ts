import { infiniteQueryOptions, useInfiniteQuery } from '@tanstack/vue-query'
import { answerOf, notifications } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/notification'

export type Notification = components['schemas']['NotificationResponse']
export type Delivery = components['schemas']['DeliveryResponse']

const PAGE_SIZE = 20
const REREAD_EVERY_MS = 15_000

const feedQuery = infiniteQueryOptions({
  queryKey: ['notifications'],
  queryFn: ({ pageParam }) =>
    answerOf(
      notifications.GET('/v1/notifications', {
        params: {
          query: pageParam === undefined ? { limit: PAGE_SIZE } : { limit: PAGE_SIZE, before: pageParam },
        },
      }),
    ),
  initialPageParam: undefined as string | undefined,
  getNextPageParam: (page) => page.nextBefore ?? undefined,
  staleTime: 0,
  refetchInterval: REREAD_EVERY_MS,
})

export function useFeed() {
  return useInfiniteQuery(feedQuery)
}

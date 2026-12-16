import { useInfiniteQuery } from '@tanstack/vue-query'
import { answerOf, notifications } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/notification'
import { pagesOf } from '@/shared/api/pages'

export type Notification = components['schemas']['NotificationResponse']
export type Delivery = components['schemas']['DeliveryResponse']

const REREAD_EVERY_MS = 15_000

export function useFeed() {
  return useInfiniteQuery({
    ...pagesOf(['notifications'], (query) =>
      answerOf(notifications.GET('/v1/notifications', { params: { query } })),
    ),
    staleTime: 0,
    refetchInterval: REREAD_EVERY_MS,
  })
}

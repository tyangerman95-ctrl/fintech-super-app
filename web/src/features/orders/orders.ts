import { queryOptions, useInfiniteQuery, useQuery } from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, marketplace } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/marketplace'
import { pagesOf } from '@/shared/api/pages'
import { checkAgainIn } from '@/shared/api/polling'
import { runOnce } from '@/shared/idempotency/operation'

export type Order = components['schemas']['OrderResponse']
export type OrderStatus = Order['status']
export type OrderForm = components['schemas']['CreateOrderRequest']

const REREAD_EVERY_MS = 15_000
const IN_PROGRESS: readonly OrderStatus[] = ['PROCESSING', 'REFUNDING', 'PAYING_OUT']

export function placeOrder(form: OrderForm): Promise<Order> {
  return runOnce('order', form, (key) =>
    answerOf(marketplace.POST('/v1/orders', { params: { header: { 'Idempotency-Key': key } }, body: form })),
  )
}

export function confirmReceipt(id: string): Promise<Order> {
  return runOnce('confirm-receipt', { id }, (key) =>
    answerOf(
      marketplace.POST('/v1/orders/{id}/confirm-receipt', {
        params: { path: { id }, header: { 'Idempotency-Key': key } },
      }),
    ),
  )
}

export function refundOrder(id: string): Promise<Order> {
  return runOnce('refund', { id }, (key) =>
    answerOf(
      marketplace.POST('/v1/orders/{id}/refund', {
        params: { path: { id }, header: { 'Idempotency-Key': key } },
      }),
    ),
  )
}

export function orderQuery(id: string) {
  return queryOptions({
    queryKey: ['order', id],
    queryFn: () => answerOf(marketplace.GET('/v1/orders/{id}', { params: { path: { id } } })),
    refetchInterval: ({ state }) =>
      checkAgainIn(
        state.data !== undefined && IN_PROGRESS.includes(state.data.status),
        state.dataUpdateCount,
      ),
  })
}

export function useOrder(id: () => string) {
  return useQuery(computed(() => orderQuery(id())))
}

export function useMyOrders() {
  return useInfiniteQuery({
    ...pagesOf(['orders'], (query) => answerOf(marketplace.GET('/v1/orders', { params: { query } }))),
    refetchInterval: REREAD_EVERY_MS,
  })
}

export function useShopOrders() {
  return useInfiniteQuery({
    ...pagesOf(['shop-orders'], (query) =>
      answerOf(marketplace.GET('/v1/sellers/me/orders', { params: { query } })),
    ),
    refetchInterval: REREAD_EVERY_MS,
  })
}

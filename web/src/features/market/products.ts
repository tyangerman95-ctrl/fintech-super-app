import { queryOptions, useInfiniteQuery, useQuery, type QueryClient } from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, marketplace } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/marketplace'
import { pagesOf } from '@/shared/api/pages'

export type Product = components['schemas']['Product']

const MAX_QUANTITY = 1_000

const catalogQuery = pagesOf(['catalog'], (query) =>
  answerOf(marketplace.GET('/v1/products', { params: { query } })),
)

export function useCatalog() {
  return useInfiniteQuery(catalogQuery)
}

export function useProduct(id: () => string) {
  return useQuery(
    computed(() =>
      queryOptions({
        queryKey: ['product', id()],
        queryFn: () => answerOf(marketplace.GET('/v1/products/{id}', { params: { path: { id: id() } } })),
      }),
    ),
  )
}

export function mostToBuy({ stock }: Pick<Product, 'stock'>): number {
  return Math.min(stock, MAX_QUANTITY)
}

export function wantedQuantity(value: unknown, product: Pick<Product, 'stock'>): number {
  const wanted = typeof value === 'string' && /^\d{1,4}$/.test(value) ? Number(value) : 1
  return Math.max(Math.min(wanted, mostToBuy(product)), 1)
}

export function rereadProducts(queries: QueryClient): void {
  for (const name of ['catalog', 'product', 'shop-products']) {
    void queries.invalidateQueries({ queryKey: [name] })
  }
}

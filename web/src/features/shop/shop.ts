import { queryOptions, useInfiniteQuery, useQuery } from '@tanstack/vue-query'
import type { Product } from '@/features/market/products'
import { answerOf, marketplace } from '@/shared/api/client'
import { ApiError } from '@/shared/api/errors'
import type { components } from '@/shared/api/generated/marketplace'
import { pagesOf } from '@/shared/api/pages'
import { runOnce } from '@/shared/idempotency/operation'

export type Shop = components['schemas']['SellerResponse']
export type ShopForm = components['schemas']['RegisterSellerRequest']
export type ProductForm = components['schemas']['CreateProductRequest']

export const MAX_PRICE = 1_000_000_000_000
export const MAX_STOCK = 1_000_000

async function loadShop(): Promise<Shop | null> {
  try {
    return await answerOf(marketplace.GET('/v1/sellers/me'))
  } catch (error) {
    if (error instanceof ApiError && error.code === 'SELLER_NOT_REGISTERED') {
      return null
    }
    throw error
  }
}

export const shopQuery = queryOptions({ queryKey: ['shop'], queryFn: loadShop, staleTime: Infinity })

export function useShop() {
  return useQuery(shopQuery)
}

export function useShopProducts() {
  return useInfiniteQuery(
    pagesOf(['shop-products'], (query) =>
      answerOf(marketplace.GET('/v1/sellers/me/products', { params: { query } })),
    ),
  )
}

export function openShop(form: ShopForm): Promise<Shop> {
  return runOnce('open-shop', form, (key) =>
    answerOf(marketplace.POST('/v1/sellers', { params: { header: { 'Idempotency-Key': key } }, body: form })),
  )
}

export function addProduct(form: ProductForm): Promise<Product> {
  return runOnce('add-product', form, (key) =>
    answerOf(
      marketplace.POST('/v1/products', { params: { header: { 'Idempotency-Key': key } }, body: form }),
    ),
  )
}

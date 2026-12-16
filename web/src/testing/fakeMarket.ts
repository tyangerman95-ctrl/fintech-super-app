import type { Product } from '@/features/market/products'
import type { Order } from '@/features/orders/orders'
import type { Shop } from '@/features/shop/shop'
import { TENGE, type Handlers } from './fakeBank'

export const MARKET = '/api/marketplace/v1'

export const TEA: Product = {
  id: '0197c0de-0000-7000-8000-000000007ea0',
  sellerId: 's-bob',
  shopName: 'Чайная',
  title: 'Чай улун',
  description: 'Высокогорный',
  price: 250_000,
  currency: 'KZT',
  stock: 5,
  createdAt: '2026-12-01T08:00:00Z',
}

export const SHOP: Shop = {
  id: 's-alice',
  shopName: 'Лавка Алисы',
  currency: 'KZT',
  payoutAccountId: TENGE.id,
  createdAt: '2026-12-01T08:00:00Z',
}

export const order = (status: Order['status'], extra: Partial<Order> = {}): Order => ({
  id: 'o-1',
  productId: TEA.id,
  productTitle: TEA.title,
  quantity: 2,
  amount: 500_000,
  currency: 'KZT',
  status,
  failureReason: status === 'FAILED' ? 'Insufficient funds on the card' : null,
  createdAt: '2026-12-01T08:00:00Z',
  ...extra,
})

export const notASeller: Handlers = {
  [`GET ${MARKET}/sellers/me`]: () => [403, { code: 'SELLER_NOT_REGISTERED' }],
}

export const seller: Handlers = {
  [`GET ${MARKET}/sellers/me`]: () => [200, SHOP],
  [`GET ${MARKET}/sellers/me/products`]: () => [200, { products: [], nextBefore: null }],
}

export const teaInCatalog: Handlers = {
  ...notASeller,
  [`GET ${MARKET}/products`]: () => [200, { products: [TEA], nextBefore: null }],
  [`GET ${MARKET}/products/${TEA.id}`]: () => [200, TEA],
  [`GET ${MARKET}/orders`]: () => [200, { orders: [], nextBefore: null }],
}

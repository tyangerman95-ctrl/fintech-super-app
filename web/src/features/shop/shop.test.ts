import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { fakeBank, TENGE, type Handlers } from '@/testing/fakeBank'
import { MARKET, notASeller, order, seller, SHOP, TEA } from '@/testing/fakeMarket'
import { openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

const posts = (requests: ReturnType<typeof fakeBank>) => requests.filter(({ method }) => method === 'POST')

describe('shop', () => {
  beforeEach(() => sessionStorage.clear())

  it('is opened with a name and an account for payouts', async () => {
    let open = false
    const requests = fakeBank({
      ...seller,
      [`GET ${MARKET}/sellers/me`]: () => (open ? [200, SHOP] : [403, { code: 'SELLER_NOT_REGISTERED' }]),
      [`POST ${MARKET}/sellers`]: () => {
        open = true
        return [201, SHOP]
      },
    })
    const { page, router } = await openPage('/shop')
    expect(page.text()).toContain('Продавайте в маркете')

    await router.push('/shop/open')
    await flushPromises()
    await page.get('form').trigger('submit')
    expect(page.text()).toContain('Введите название')
    expect(posts(requests)).toHaveLength(0)

    await page.get('input[maxlength="100"]').setValue('  Лавка Алисы ')
    await page.get('form').trigger('submit')
    await eventually(() => expect(router.currentRoute.value.name).toBe('shop'))
    await flushPromises()
    expect(posts(requests)).toMatchObject([{ body: { shopName: 'Лавка Алисы', payoutAccountId: TENGE.id } }])
    expect(page.text()).toContain('Лавка Алисы')
    expect(page.text()).toContain('В магазине нет товаров')
    page.unmount()
  })

  it('that was opened on another device is simply shown', async () => {
    let known = false
    fakeBank({
      ...seller,
      [`GET ${MARKET}/sellers/me`]: () => (known ? [200, SHOP] : [403, { code: 'SELLER_NOT_REGISTERED' }]),
      [`POST ${MARKET}/sellers`]: () => {
        known = true
        return [409, { code: 'SELLER_ALREADY_REGISTERED' }]
      },
    })
    const { page, router } = await openPage('/shop')
    await router.push('/shop/open')
    await flushPromises()
    await page.get('input[maxlength="100"]').setValue('Вторая лавка')
    await page.get('form').trigger('submit')
    await eventually(() => expect(page.text()).toContain('Лавка Алисы'))
    page.unmount()
  })

  it('needs an account', async () => {
    fakeBank({ ...notASeller, 'GET /v1/accounts': () => [200, []] })
    const { page } = await openPage('/shop/open')
    expect(page.text()).toContain('Откройте первый счёт')
    expect(page.find('form').exists()).toBe(false)
    page.unmount()
  })

  it('shows its orders from the side of the seller', async () => {
    fakeBank({
      ...seller,
      [`GET ${MARKET}/sellers/me/orders`]: () => [200, { orders: [order('PAID')], nextBefore: null }],
    })
    const { page } = await openPage('/shop/orders')
    expect(page.text()).toContain('Оплачен, ждёт получения')
    expect(page.find('a[href="/market/orders/o-1"]').exists()).toBe(false)
    page.unmount()
  })
})

describe('new product', () => {
  beforeEach(() => sessionStorage.clear())

  const open = async (handlers: Handlers = {}) => {
    const requests = fakeBank({ ...seller, ...handlers })
    return { requests, ...(await openPage('/shop/products/new')) }
  }

  it('is sent with the price in minor units', async () => {
    const { page, router, requests } = await open({ [`POST ${MARKET}/products`]: () => [201, TEA] })
    const [title, price, stock] = page.findAll('input')
    await title?.setValue('Чай улун')
    await price?.setValue('2 500,50')
    await stock?.setValue('12')
    await page.get('form').trigger('submit')
    await eventually(() => expect(router.currentRoute.value.name).toBe('shop'))
    expect(posts(requests)).toMatchObject([
      { body: { title: 'Чай улун', description: null, price: 250_050, stock: 12 } },
    ])
    page.unmount()
  })

  it('is checked before it is sent', async () => {
    const { page, requests } = await open()
    await page.get('form').trigger('submit')
    expect(page.findAll('[role=alert]')).toHaveLength(3)

    const [title, price, stock] = page.findAll('input')
    await title?.setValue('Чай')
    await price?.setValue('10000000001')
    await stock?.setValue('1.5')
    expect(page.findAll('[role=alert]').map((alert) => alert.text())).toEqual([
      expect.stringContaining('Цена не может быть больше'),
      expect.stringContaining('целое число'),
    ])
    await page.get('form').trigger('submit')
    expect(posts(requests)).toHaveLength(0)
    page.unmount()
  })
})

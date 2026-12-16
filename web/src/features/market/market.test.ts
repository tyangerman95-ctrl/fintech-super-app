import { flushPromises } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { fakeBank } from '@/testing/fakeBank'
import { MARKET, SHOP, TEA, teaInCatalog } from '@/testing/fakeMarket'
import { buttonWith, openPage } from '@/testing/openPage'
import { wantedQuantity } from './products'

const PRODUCT = `GET ${MARKET}/products/${TEA.id}`

describe('catalog', () => {
  it('shows products and loads older ones', async () => {
    const pages = [
      { products: [TEA], nextBefore: TEA.id },
      { products: [{ ...TEA, id: 'p-2', title: 'Пиала', stock: 0 }], nextBefore: null },
    ]
    fakeBank({ ...teaInCatalog, [`GET ${MARKET}/products`]: () => [200, pages.shift()] })
    const { page } = await openPage('/market')
    expect(page.text()).toContain('Чай улун')
    expect(page.text()).toContain('2 500 ₸'.replaceAll(' ', ' '))
    expect(page.text()).not.toContain('Нет в наличии')

    await buttonWith(page, 'Показать ещё').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Чай улун')
    expect(page.text()).toContain('Пиала')
    expect(page.text()).toContain('Нет в наличии')
    expect(page.text()).not.toContain('Показать ещё')
    page.unmount()
  })

  it('works while the bank is down', async () => {
    fakeBank({ ...teaInCatalog, 'GET /v1/clients/me': () => [503, {}], 'GET /v1/accounts': () => [503, {}] })
    const { page, router } = await openPage('/market')
    expect(router.currentRoute.value.name).toBe('market')
    expect(page.text()).toContain('Чай улун')
    page.unmount()
  })
})

describe('product', () => {
  const quantityOf = (page: Awaited<ReturnType<typeof openPage>>['page']) =>
    page.get<HTMLInputElement>('input[inputmode=numeric]')

  it('never offers more than there is', async () => {
    fakeBank(teaInCatalog)
    const { page } = await openPage(`/market/products/${TEA.id}`)
    const input = quantityOf(page)
    await page.get('[aria-label="Больше"]').trigger('click')
    expect(input.element.value).toBe('2')

    await input.setValue('40')
    await input.trigger('change')
    expect(input.element.value).toBe('5')
    expect(page.get('[aria-label="Больше"]').attributes('disabled')).toBeDefined()

    await input.setValue('0')
    await input.trigger('change')
    expect(input.element.value).toBe('1')
    expect(page.get('[aria-label="Меньше"]').attributes('disabled')).toBeDefined()
    page.unmount()
  })

  it('cannot be bought when it is sold out or belongs to the buyer', async () => {
    fakeBank({ ...teaInCatalog, [PRODUCT]: () => [200, { ...TEA, stock: 0 }] })
    const soldOut = await openPage(`/market/products/${TEA.id}`)
    expect(soldOut.page.text()).toContain('Нет в наличии')
    expect(soldOut.page.text()).not.toContain('Купить')
    soldOut.page.unmount()

    fakeBank({ ...teaInCatalog, [`GET ${MARKET}/sellers/me`]: () => [200, { ...SHOP, id: TEA.sellerId }] })
    const own = await openPage(`/market/products/${TEA.id}`)
    expect(own.page.text()).toContain('товар вашего магазина')
    expect(own.page.text()).not.toContain('Купить')
    own.page.unmount()
  })

  it('reads the quantity from the address carefully', () => {
    expect(wantedQuantity('3', TEA)).toBe(3)
    expect(wantedQuantity('99', TEA)).toBe(5)
    expect(wantedQuantity('0', TEA)).toBe(1)
    expect(wantedQuantity('-2', TEA)).toBe(1)
    expect(wantedQuantity(undefined, TEA)).toBe(1)
    expect(wantedQuantity('9999', { stock: 1_000_000 })).toBe(1_000)
  })
})

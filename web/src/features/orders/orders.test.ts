import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { fakeBank, type Answer, type Handlers } from '@/testing/fakeBank'
import { MARKET, order, TEA, teaInCatalog } from '@/testing/fakeMarket'
import { buttonWith, openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

const PLACE = `POST ${MARKET}/orders`
const ORDER = `GET ${MARKET}/orders/o-1`
const RECEIPT = `POST ${MARKET}/orders/o-1/confirm-receipt`
const REFUND = `POST ${MARKET}/orders/o-1/refund`

const bank = (handlers: Handlers) => fakeBank({ ...teaInCatalog, ...handlers })

function dialogButton(text: string): HTMLButtonElement {
  const buttons = document.body.querySelectorAll<HTMLButtonElement>('[role=dialog] button')
  const found = Array.from(buttons).find((button) => button.textContent.includes(text))
  if (!found) {
    throw new Error(`There is no button "${text}" in the dialog`)
  }
  return found
}

describe('checkout', () => {
  beforeEach(() => sessionStorage.clear())

  it('pays for the chosen quantity with the chosen card', async () => {
    const requests = bank({ [PLACE]: () => [201, order('PAID')], [ORDER]: () => [200, order('PAID')] })
    const { page, router } = await openPage(`/market/products/${TEA.id}/buy?quantity=2`)
    expect(page.text()).toContain('Оплатить 5 000 ₸'.replace('5 000 ₸', '5 000 ₸'))
    await page.get('input[value=tok_delayed]').setValue()
    await page.get('form').trigger('submit')

    await eventually(() => expect(router.currentRoute.value.name).toBe('order'))
    await flushPromises()
    expect(requests.filter(({ method }) => method === 'POST')).toMatchObject([
      { body: { productId: TEA.id, quantity: 2, cardToken: 'tok_delayed' } },
    ])
    expect(page.text()).toContain('Заказ оплачен')
    page.unmount()
  })

  it('repeats a lost purchase with the same key', async () => {
    const answers: Answer[] = ['lost', [201, order('PAID')]]
    const requests = bank({
      [PLACE]: () => answers.shift() ?? [500, {}],
      [ORDER]: () => [200, order('PAID')],
    })
    const { page, router } = await openPage(`/market/products/${TEA.id}/buy`)
    await page.get('form').trigger('submit')
    await eventually(() => expect(router.currentRoute.value.name).toBe('order'))
    const keys = requests.filter(({ method }) => method === 'POST').map(({ key }) => key)
    expect(keys).toHaveLength(2)
    expect(keys[0]).toBeTruthy()
    expect(new Set(keys).size).toBe(1)
    page.unmount()
  })

  it('explains that somebody has bought the last piece', async () => {
    bank({ [PLACE]: () => [409, { code: 'OUT_OF_STOCK', detail: 'Product p is out of stock' }] })
    const { page } = await openPage(`/market/products/${TEA.id}/buy`)
    await page.get('form').trigger('submit')
    await eventually(() => expect(page.get('[role=alert]').text()).toContain('нет в наличии'))
    page.unmount()
  })

  it('offers another card after a refusal and hides the technical reason', async () => {
    bank({ [ORDER]: () => [200, order('FAILED')] })
    const { page } = await openPage('/market/orders/o-1')
    expect(page.text()).toContain('Оплата не прошла')
    expect(page.text()).not.toContain('Insufficient')
    expect(page.get('section a').attributes('href')).toBe(`/market/products/${TEA.id}/buy?quantity=2`)
    page.unmount()
  })
})

describe('order', () => {
  beforeEach(() => sessionStorage.clear())

  it('waits for an unfinished payment', async () => {
    const statuses = ['PROCESSING', 'PAID'] as const
    let reads = 0
    bank({ [ORDER]: () => [200, order(statuses[Math.min(reads++, 1)] ?? 'PAID')] })
    const { page } = await openPage('/market/orders/o-1')
    expect(page.text()).toContain('Оплата обрабатывается')
    expect(page.text()).not.toContain('Вернуть деньги')
    await eventually(() => expect(page.text()).toContain('Заказ оплачен'))
    page.unmount()
  })

  it('confirms the receipt only after a question', async () => {
    const requests = bank({
      [ORDER]: () => [200, order('PAID')],
      [RECEIPT]: () => [200, order('COMPLETED')],
    })
    const { page } = await openPage('/market/orders/o-1')
    await buttonWith(page, 'Товар получен').trigger('click')
    await flushPromises()
    expect(document.body.textContent).toContain('вернуть их здесь будет нельзя')
    expect(requests.some(({ method }) => method === 'POST')).toBe(false)

    dialogButton('Да, получен').click()
    await eventually(() => expect(page.text()).toContain('Продавец получил деньги'))
    expect(requests.filter(({ method }) => method === 'POST')).toHaveLength(1)
    expect(document.body.querySelector('[role=dialog]')).toBeNull()
    page.unmount()
  })

  it('returns the money', async () => {
    const requests = bank({
      [ORDER]: () => [200, order('PAID')],
      [REFUND]: () => [200, order('REFUNDED')],
    })
    const { page } = await openPage('/market/orders/o-1')
    await buttonWith(page, 'Вернуть деньги').trigger('click')
    await flushPromises()
    dialogButton('Да, вернуть деньги').click()
    await eventually(() => expect(page.text()).toContain('Деньги возвращены'))
    expect(requests.find(({ method }) => method === 'POST')?.key).toBeTruthy()
    page.unmount()
  })

  it('shows the real state when the order was changed on another device', async () => {
    let refunded = false
    bank({
      [ORDER]: () => [200, order(refunded ? 'REFUNDED' : 'PAID')],
      [RECEIPT]: () => [409, { code: 'ORDER_NOT_PAID' }],
    })
    const { page } = await openPage('/market/orders/o-1')
    refunded = true
    await buttonWith(page, 'Товар получен').trigger('click')
    await flushPromises()
    dialogButton('Да, получен').click()
    await eventually(() => expect(page.text()).toContain('Деньги возвращены'))
    expect(document.body.querySelector('[role=dialog]')).toBeNull()
    page.unmount()
  })
})

describe('my orders', () => {
  it('lists orders with links, and invites to the catalog when there are none', async () => {
    bank({ [`GET ${MARKET}/orders`]: () => [200, { orders: [order('PAYING_OUT')], nextBefore: null }] })
    const filled = await openPage('/market/orders')
    expect(filled.page.get('a[href="/market/orders/o-1"]').text()).toContain('Получен')
    expect(filled.page.findAll('[data-open]').map((section) => section.text())).toEqual(['Маркет'])
    filled.page.unmount()

    bank({})
    const empty = await openPage('/market/orders')
    expect(empty.page.text()).toContain('Заказов нет')
    empty.page.unmount()
  })
})

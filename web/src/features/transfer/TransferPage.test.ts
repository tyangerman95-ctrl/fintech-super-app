import { flushPromises, type VueWrapper } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { fakeBank, TENGE, type Answer, type Handlers } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import { checkAgainIn } from './transfer'

const BOB = { phone: '+77010000002', displayName: 'Bob J.' }
const REASON = `Account ${TENGE.id} has insufficient funds`

const transfer = (status: 'PROCESSING' | 'COMPLETED' | 'FAILED') => ({
  id: 't-1',
  fromAccountId: TENGE.id,
  recipientName: BOB.displayName,
  amount: 150_000,
  currency: 'KZT',
  status,
  failureReason: status === 'FAILED' ? REASON : null,
  createdAt: '2026-12-16T10:00:00Z',
})

describe('transfer by phone', () => {
  beforeEach(() => sessionStorage.clear())

  async function open(handlers: Handlers) {
    const requests = fakeBank({ 'POST /v1/recipients/search': () => [200, BOB], ...handlers })
    const opened = await openPage('/transfer')
    const sent = () => requests.filter(({ method, path }) => method === 'POST' && path === '/v1/transfers')
    return { ...opened, sent, requests }
  }

  async function submit(page: VueWrapper, value: string) {
    await page.get('input:not([type=radio])').setValue(value)
    await page.get('form').trigger('submit')
    await flushPromises()
  }

  it('goes from the phone to the result and sends the money once', async () => {
    const { page, router, sent } = await open({
      'POST /v1/transfers': () => [201, transfer('COMPLETED')],
    })
    await submit(page, '701 000 00 02')
    expect(page.text()).toContain('Bob J.')
    await submit(page, '1 500')
    expect(page.text()).toContain('Проверьте перевод')
    expect(router.currentRoute.value.fullPath).not.toContain('7010000002')

    const send = buttonWith(page, 'Перевести')
    await Promise.all([send.trigger('click'), send.trigger('click')])
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('transfer-result'))
    await flushPromises()

    expect(page.text()).toContain('Перевод выполнен')
    expect(sent()).toHaveLength(1)
    expect(sent()[0]?.body).toEqual({ fromAccountId: TENGE.id, phone: BOB.phone, amount: 150_000 })
    page.unmount()
  })

  it('repeats a lost transfer with the same key', async () => {
    vi.useFakeTimers({ toFake: ['setTimeout'] })
    let lost = true
    const { page, router, sent } = await open({
      'POST /v1/transfers': (): Answer => (lost ? 'lost' : [201, transfer('COMPLETED')]),
    })
    await submit(page, '701 000 00 02')
    await submit(page, '1 500')
    await buttonWith(page, 'Перевести').trigger('click')
    await vi.waitFor(async () => {
      await vi.advanceTimersByTimeAsync(5_000)
      expect(page.text()).toContain('второй раз деньги не спишутся')
    })
    lost = false
    await buttonWith(page, 'Повторить').trigger('click')
    await vi.waitFor(() => expect(router.currentRoute.value.name).toBe('transfer-result'))
    vi.useRealTimers()

    expect(sent().length).toBeGreaterThan(1)
    expect(new Set(sent().map(({ key }) => key)).size).toBe(1)
    page.unmount()
  })

  it('does not offer to send more than the available amount', async () => {
    const { page } = await open({})
    await submit(page, '701 000 00 02')
    await submit(page, '9 500')
    expect(page.text()).toContain('недостаточно денег')
    expect(page.text()).not.toContain('Проверьте перевод')
    page.unmount()
  })

  it('explains an unknown number and the own one', async () => {
    const { page, requests } = await open({
      'POST /v1/recipients/search': () => [404, { code: 'RECIPIENT_NOT_FOUND' }],
    })
    await submit(page, '701 999 99 99')
    expect(page.text()).toContain('нет клиента банка')
    await submit(page, '701 000 00 01')
    expect(page.text()).toContain('самому себе')
    expect(requests.filter(({ path }) => path === '/v1/recipients/search')).toHaveLength(1)
    page.unmount()
  })

  it('starts again when the page is opened in the middle', async () => {
    fakeBank()
    const { page } = await openPage('/transfer?step=confirm')
    expect(page.text()).toContain('Телефон получателя')
    page.unmount()
  })
})

describe('transfer result', () => {
  it('says that the money is still there and hides the technical reason', async () => {
    fakeBank({ 'GET /v1/transfers/t-1': () => [200, transfer('FAILED')] })
    const { page } = await openPage('/transfers/t-1')
    expect(page.text()).toContain('Деньги остались на вашем счёте')
    expect(page.text()).not.toContain(REASON)
    page.unmount()
  })

  it('checks an unfinished transfer often at first, then rarely, then stops', () => {
    expect(checkAgainIn('PROCESSING', 1)).toBe(2_000)
    expect(checkAgainIn('PROCESSING', 100)).toBe(10_000)
    expect(checkAgainIn('COMPLETED', 1)).toBe(false)
    expect(checkAgainIn(undefined, 0)).toBe(false)
  })
})

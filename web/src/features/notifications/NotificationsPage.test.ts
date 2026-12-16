import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { fakeBank } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import type { Notification } from './notifications'

const FEED = 'GET /api/notifications/v1/notifications'

const notification = (id: string, extra: Partial<Notification> = {}): Notification => ({
  id,
  template: 'bank.transfer.received',
  title: 'Поступление',
  body: 'Alice S. перевёл(а) вам 12 500 ₸',
  requestedAt: new Date().toISOString(),
  deliveries: [{ channel: 'PUSH', status: 'SENT', attempts: 1, sentAt: new Date().toISOString() }],
  ...extra,
})

describe('notifications page', () => {
  beforeEach(() => sessionStorage.clear())

  it('shows messages by day and loads older ones', async () => {
    const pages = [
      { notifications: [notification('n2')], nextBefore: 'n2' },
      {
        notifications: [notification('n1', { title: 'Старое', requestedAt: '2025-01-05T08:00:00Z' })],
        nextBefore: null,
      },
    ]
    fakeBank({ [FEED]: () => [200, pages.shift()] })
    const { page } = await openPage('/notifications')
    expect(page.text()).toContain('Сегодня')
    expect(page.text()).toContain('Alice S. перевёл(а) вам')

    await buttonWith(page, 'Показать ещё').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Старое')
    expect(page.text()).toContain('2025')
    expect(page.text()).not.toContain('Показать ещё')
    page.unmount()
  })

  it('says honestly which channels did not work', async () => {
    const delivery = (channel: string, status: string) => ({ channel, status, attempts: 1, sentAt: null })
    const deliveries = [
      delivery('PUSH', 'SENT'),
      delivery('SMS', 'FAILED'),
      delivery('EMAIL', 'UNCERTAIN'),
      delivery('FAX', 'PENDING'),
    ]
    fakeBank({
      [FEED]: () => [200, { notifications: [notification('n1', { deliveries })], nextBefore: null }],
    })
    const { page } = await openPage('/notifications')
    expect(page.text()).toContain(
      'Push · SMS: не доставлено · Эл. почта: доставка не подтверждена · FAX: отправляется',
    )
    page.unmount()
  })

  it('hides amounts inside messages', async () => {
    fakeBank({ [FEED]: () => [200, { notifications: [notification('n1')], nextBefore: null }] })
    const { page } = await openPage('/notifications')
    await page.get('button[aria-pressed]').trigger('click')
    expect(page.text()).not.toContain('500')
    expect(page.text()).toContain('Alice S. перевёл(а) вам ••••')
    await page.get('button[aria-pressed]').trigger('click')
    page.unmount()
  })

  it('explains an empty list and offers to repeat after a failure', async () => {
    let works = false
    fakeBank({ [FEED]: () => (works ? [200, { notifications: [], nextBefore: null }] : [503, {}]) })
    const { page } = await openPage('/notifications')
    expect(page.text()).toContain('временно недоступен')
    expect(page.text()).not.toContain('Уведомлений нет')

    works = true
    await buttonWith(page, 'Повторить').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Уведомлений нет')
    page.unmount()
  })
})

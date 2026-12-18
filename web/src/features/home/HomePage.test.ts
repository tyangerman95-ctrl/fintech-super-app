import { flushPromises } from '@vue/test-utils'
import { beforeEach, describe, expect, it } from 'vitest'
import { fakeBank, TENGE } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

describe('home page', () => {
  beforeEach(() => sessionStorage.clear())

  it('shows the available money and what is set aside, and hides both on request', async () => {
    fakeBank()
    const { page } = await openPage('/')
    const text = () => page.text().replace(/\s/g, ' ')
    expect(text()).toContain('Здравствуйте, Alice')
    expect(text()).toContain('9 000 ₸')
    expect(text()).toContain('В обработке: 1 000 ₸')

    await page.get('button[aria-pressed]').trigger('click')
    expect(text()).not.toContain('9 000')
    expect(localStorage.getItem('amounts-hidden')).toBe('true')
    await page.get('button[aria-pressed]').trigger('click')
    page.unmount()
  })

  it('offers to open the first account', async () => {
    let accounts: unknown[] = []
    const requests = fakeBank({
      'GET /v1/accounts': () => [200, accounts],
      'POST /v1/accounts': () => {
        accounts = [TENGE]
        return [201, TENGE]
      },
    })
    const { page } = await openPage('/')
    await buttonWith(page, 'Открыть счёт').trigger('click')
    await flushPromises()
    document.querySelector<HTMLButtonElement>('[role=dialog] footer button')?.click()
    await eventually(() => expect(page.text()).toContain('Счёт в тенге'))
    expect(requests.find(({ method }) => method === 'POST')?.body).toEqual({ currency: 'KZT' })
    page.unmount()
  })

  it('moves the focus to the new page for screen readers', async () => {
    fakeBank()
    const { page, router } = await openPage('/')
    await router.push('/transfer')
    await flushPromises()
    expect(document.activeElement?.id).toBe('content')
    page.unmount()
  })
})

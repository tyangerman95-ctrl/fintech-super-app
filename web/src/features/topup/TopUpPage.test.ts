import { describe, expect, it } from 'vitest'
import { fakeBank, TENGE } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import { eventually } from '@/testing/eventually'

describe('top-up', () => {
  it('adds the chosen amount and returns to the account', async () => {
    const requests = fakeBank({
      [`POST /v1/accounts/${TENGE.id}/top-ups`]: () => [
        201,
        { id: 'u-1', accountId: TENGE.id, amount: 500_000, currency: 'KZT' },
      ],
    })
    const { page, router } = await openPage(`/accounts/${TENGE.id}/top-up`)
    await page.get('form').trigger('submit')
    expect(page.text()).toContain('Введите сумму')

    await buttonWith(page, '5').trigger('click')
    await page.get('form').trigger('submit')
    await eventually(() => expect(router.currentRoute.value.name).toBe('account'))
    expect(requests.filter(({ method }) => method === 'POST')).toMatchObject([{ body: { amount: 500_000 } }])
    page.unmount()
  })
})

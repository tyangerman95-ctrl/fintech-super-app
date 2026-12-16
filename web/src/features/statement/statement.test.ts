import { flushPromises } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import { groupByDay } from '@/shared/dates/dates'
import { fakeBank, TENGE } from '@/testing/fakeBank'
import { buttonWith, openPage } from '@/testing/openPage'
import { newestFirst, type StatementLine } from './statement'

const line = (entryId: string, postedAt: Date, extra: Partial<StatementLine> = {}): StatementLine => ({
  entryId,
  type: 'TRANSFER_OUT',
  direction: 'DEBIT',
  amount: 150_000,
  currency: 'KZT',
  counterpartyName: 'Bob J.',
  description: 'Transfer to Bob J.',
  postedAt: postedAt.toISOString(),
  ...extra,
})

describe('statement', () => {
  it('groups operations by day and orders them from the newest', () => {
    const now = new Date(2026, 11, 16, 12)
    const lines = [
      line('old', new Date(2026, 11, 10, 9)),
      line('morning', new Date(2026, 11, 16, 8)),
      line('noon', new Date(2026, 11, 16, 11)),
    ]
    const days = groupByDay(newestFirst(lines), ({ postedAt }) => postedAt, 'ru', now)
    expect(days.map(({ title }) => title)).toEqual(['Сегодня', '10 декабря'])
    expect(days[0]?.items.map(({ entryId }) => entryId)).toEqual(['noon', 'morning'])
  })

  it('shows translated operations and loads the next page after the last one', async () => {
    const before: (string | null)[] = []
    fakeBank({
      [`GET /v1/accounts/${TENGE.id}/statement`]: () => {
        const first = before.length === 0
        before.push(first ? null : 'e1')
        return [
          200,
          {
            accountId: TENGE.id,
            lines: [
              first
                ? line('e1', new Date())
                : line('e0', new Date(2026, 0, 5), {
                    type: 'TOP_UP',
                    direction: 'CREDIT',
                    counterpartyName: null,
                    description: 'Top-up',
                  }),
            ],
            nextBefore: first ? 'e1' : null,
          },
        ]
      },
    })
    const { page } = await openPage(`/accounts/${TENGE.id}`)
    await flushPromises()
    expect(page.text()).toContain('Bob J.')
    expect(page.text()).not.toContain('Transfer to')

    await buttonWith(page, 'Показать ещё').trigger('click')
    await flushPromises()
    expect(page.text()).toContain('Пополнение')
    expect(page.text()).not.toContain('Показать ещё')
    page.unmount()
  })
})

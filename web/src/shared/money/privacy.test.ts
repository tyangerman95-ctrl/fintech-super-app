import { describe, expect, it } from 'vitest'
import { concealAmounts } from './privacy'

describe('concealAmounts', () => {
  it('hides every amount of a message and keeps the rest', () => {
    expect(concealAmounts('Вы перевели 12 500,50 ₸ получателю Bob J.')).toBe(
      'Вы перевели •••• ₸ получателю Bob J.',
    )
    expect(concealAmounts('You paid 1,234.50 $ for Tea 100')).toBe('You paid •••• $ for Tea 100')
    expect(concealAmounts('Чай 100, 2 шт., 24 000 ₸')).toBe('Чай 100, 2 шт., •••• ₸')
    expect(concealAmounts('100 JPY')).toBe('•••• JPY')
  })
})

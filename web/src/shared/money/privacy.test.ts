import { describe, expect, it } from 'vitest'
import { concealAmounts, concealNumbers } from './privacy'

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

describe('concealNumbers', () => {
  it('hides numbers in any form and keeps the names of accounts', () => {
    expect(concealNumbers('•• 336C: 273 239,50 ₸\n•• 1234: 5 теңге')).toBe(
      '•• 336C: •••• ₸\n•• 1234: •••• теңге',
    )
    expect(concealNumbers('You have $1,234.50.')).toBe('You have $••••.')
    expect(concealNumbers('15\u00a0000KZT')).toBe('••••KZT')
  })
})

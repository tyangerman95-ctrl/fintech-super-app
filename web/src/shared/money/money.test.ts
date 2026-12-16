import { describe, expect, it } from 'vitest'
import { formatMoney, parseAmount, toDecimal } from './money'

const spaces = (text: string) => text.replace(/\s/g, ' ')

describe('parseAmount', () => {
  it.each([
    ['1500', 150_000],
    ['1 500,5', 150_050],
    ['1 500.05', 150_005],
    ['0,01', 1],
    ['19,99', 1999],
    ['1.', 100],
  ])('reads %s as whole minor units', (text, expected) => {
    expect(parseAmount(text, 'KZT')).toBe(expected)
  })

  it.each(['', ' ', '-5', '+5', '1,234', '1e3', '12abc', ',5', '1.2.3', '99999999999999999'])(
    'rejects %j',
    (text) => {
      expect(parseAmount(text, 'KZT')).toBeNull()
    },
  )
})

describe('formatMoney', () => {
  it('shows minor units only when there are any', () => {
    expect(spaces(formatMoney({ amount: 1_500_000, currency: 'KZT' }, 'ru'))).toBe('15 000 ₸')
    expect(spaces(formatMoney({ amount: 1_500_050, currency: 'KZT' }, 'ru'))).toBe('15 000,50 ₸')
  })

  it('keeps every digit of a large amount', () => {
    expect(spaces(formatMoney({ amount: 900_719_925_474_099, currency: 'KZT' }, 'ru'))).toBe(
      '9 007 199 254 740,99 ₸',
    )
  })

  it('works for every language of the app', () => {
    for (const locale of ['ru', 'kk', 'en']) {
      expect(formatMoney({ amount: 100, currency: 'KZT' }, locale)).toContain('₸')
    }
  })

  it('writes amounts in Kazakh as in Russian, because browsers do not know the Kazakh format', () => {
    const price = { amount: 819_950, currency: 'KZT' }
    expect(formatMoney(price, 'kk')).toBe(formatMoney(price, 'ru'))
  })
})

describe('toDecimal', () => {
  it('places the point without floating point arithmetic', () => {
    expect(toDecimal(5, 2)).toBe('0.05')
    expect(toDecimal(-1999, 2)).toBe('-19.99')
    expect(toDecimal(7, 0)).toBe('7')
  })

  it('rejects fractions of a minor unit', () => {
    expect(() => toDecimal(0.5, 2)).toThrow(RangeError)
  })
})

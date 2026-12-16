import { describe, expect, it, vi } from 'vitest'
import { dateAndTime, dayTitle } from './dates'

describe('dayTitle', () => {
  const now = new Date(2026, 11, 16, 0, 30)
  const at = (year: number, month: number, day: number, hour: number) =>
    new Date(year, month, day, hour).toISOString()

  it('compares calendar days, not hours', () => {
    expect(dayTitle(at(2026, 11, 16, 0), 'ru', now)).toBe('Сегодня')
    expect(dayTitle(at(2026, 11, 15, 23), 'ru', now)).toBe('Вчера')
    expect(dayTitle(at(2026, 11, 15, 1), 'en', now)).toBe('Yesterday')
  })

  it('names the year only when it is another one', () => {
    expect(dayTitle(at(2026, 11, 1, 12), 'ru', now)).toBe('1 декабря')
    expect(dayTitle(at(2025, 11, 1, 12), 'ru', now)).toContain('2025')
  })

  it('speaks Kazakh without the help of the browser', () => {
    const supported = vi.spyOn(Intl, 'DateTimeFormat')
    expect(dayTitle(at(2026, 11, 16, 0), 'kk', now)).toBe('Бүгін')
    expect(dayTitle(at(2026, 11, 15, 0), 'kk', now)).toBe('Кеше')
    expect(dayTitle(at(2025, 11, 1, 12), 'kk', now)).toBe('2025 ж. 1 желтоқсан')
    expect(dateAndTime(at(2026, 0, 5, 9), 'kk')).toBe('2026 ж. 5 қаңтар, 09:00')
    expect(supported.mock.calls.every(([locale]) => locale !== 'kk')).toBe(true)
  })
})

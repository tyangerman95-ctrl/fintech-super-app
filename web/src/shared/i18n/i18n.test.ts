import { describe, expect, it } from 'vitest'
import { OutcomeUnknownError } from '@/shared/idempotency/operation'
import { ApiError } from '@/shared/api/errors'
import { errorMessage } from '@/shared/api/errorMessage'
import { detectLocale, i18n, LOCALES } from '.'

type Tree = { [key: string]: string | Tree }

function placeholders(tree: Tree, path = ''): string[] {
  return Object.entries(tree).flatMap(([key, value]) =>
    typeof value === 'string'
      ? (value.match(/\{\w+\}/g) ?? []).map((name) => `${path}${key}${name}`)
      : placeholders(value, `${path}${key}.`),
  )
}

describe('translations', () => {
  it('use the same placeholders in every language', () => {
    const expected = placeholders(i18n.global.getLocaleMessage('ru'))
    for (const locale of LOCALES) {
      expect(placeholders(i18n.global.getLocaleMessage(locale))).toEqual(expected)
    }
  })

  it('start from the choice of the user, then from the device', () => {
    expect(detectLocale('kk', ['en-US'])).toBe('kk')
    expect(detectLocale('xx', ['de-DE', 'kk-KZ'])).toBe('kk')
    expect(detectLocale(null, ['de-DE'])).toBe('ru')
  })
})

describe('errorMessage', () => {
  it('translates codes and never shows technical details', () => {
    i18n.global.locale.value = 'ru'
    expect(errorMessage(new ApiError(404, 'RECIPIENT_NOT_FOUND', 'No bank client'))).toContain('нет клиента')
    expect(errorMessage(new ApiError(500, undefined, 'NullPointerException'))).not.toContain('NullPointer')
    expect(errorMessage(new TypeError('x is not a function'))).not.toContain('function')
    expect(errorMessage(new OutcomeUnknownError(new ApiError(0, undefined)))).toContain('второй раз')
  })
})

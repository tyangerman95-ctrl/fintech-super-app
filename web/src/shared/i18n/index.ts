import { createI18n } from 'vue-i18n'
import { en } from './en'
import { kk } from './kk'
import { ru, type Messages } from './ru'

export const LOCALES = ['ru', 'kk', 'en'] as const
export type Locale = (typeof LOCALES)[number]

export const LOCALE_NAMES: Record<Locale, string> = { ru: 'Русский', kk: 'Қазақша', en: 'English' }

const STORAGE_KEY = 'locale'

export function isLocale(value: string | null | undefined): value is Locale {
  return LOCALES.some((locale) => locale === value)
}

export function detectLocale(stored: string | null, preferred: readonly string[]): Locale {
  if (isLocale(stored)) {
    return stored
  }
  return preferred.map((language) => language.split('-')[0]).find(isLocale) ?? 'ru'
}

export const i18n = createI18n<[Messages], Locale, false>({
  legacy: false,
  locale: detectLocale(localStorage.getItem(STORAGE_KEY), navigator.languages),
  fallbackLocale: 'ru',
  messages: { ru, kk, en },
})

export function currentLocale(): Locale {
  return i18n.global.locale.value
}

export function setLocale(locale: Locale): void {
  i18n.global.locale.value = locale
  localStorage.setItem(STORAGE_KEY, locale)
  document.documentElement.lang = locale
}

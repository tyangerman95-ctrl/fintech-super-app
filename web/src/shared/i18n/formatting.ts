const SAME_CONVENTIONS: Record<string, string> = { kk: 'ru' }

export function formattingLocale(locale: string): string {
  return SAME_CONVENTIONS[locale] ?? locale
}

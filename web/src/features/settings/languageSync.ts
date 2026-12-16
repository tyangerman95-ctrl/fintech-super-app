import type { QueryClient } from '@tanstack/vue-query'
import { clientQuery } from '@/features/client/client'
import { currentLocale, isLocale, setLocale } from '@/shared/i18n'
import { isLanguageUnsaved } from '@/shared/i18n/unsavedLanguage'
import { changeLanguage, preferencesQuery, savePreferences } from './preferences'

export async function syncLanguage(queries: QueryClient): Promise<void> {
  const shown = currentLocale()
  try {
    if (isLanguageUnsaved()) {
      const saved = await savePreferences(queries, changeLanguage(shown))
      queries.setQueryData(preferencesQuery.queryKey, saved)
      return
    }
    if ((await queries.ensureQueryData(clientQuery)) === null) {
      return
    }
    const { locale } = await queries.ensureQueryData(preferencesQuery)
    if (isLocale(locale) && currentLocale() === shown) {
      setLocale(locale)
    }
  } catch {
    return
  }
}

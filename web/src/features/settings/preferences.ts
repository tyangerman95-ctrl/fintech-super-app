import { queryOptions, useMutation, useQuery, useQueryClient, type QueryClient } from '@tanstack/vue-query'
import { answerOf, notifications } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/notification'
import { currentLocale, type Locale } from '@/shared/i18n'
import { forgetUnsavedLanguage } from '@/shared/i18n/unsavedLanguage'

export type Preferences = components['schemas']['Preferences']
export type Channel = Preferences['channels'][number]

export type PreferencesChange = (current: Preferences) => Preferences

export const CHANNELS = ['PUSH', 'SMS', 'EMAIL'] as const satisfies readonly Channel[]

export function changeLanguage(locale: Locale): PreferencesChange {
  return (current) => ({ ...current, locale })
}

export function turnChannel(channel: Channel, on: boolean): PreferencesChange {
  return (current) => ({
    ...current,
    channels: CHANNELS.filter((other) => (other === channel ? on : current.channels.includes(other))),
  })
}

const MUTATION_KEY = ['preferences']

export const preferencesQuery = queryOptions({
  queryKey: ['preferences'],
  queryFn: () => answerOf(notifications.GET('/v1/preferences')),
  refetchOnWindowFocus: false,
  refetchOnReconnect: false,
})

export function usePreferences() {
  return useQuery(preferencesQuery)
}

export async function savePreferences(queries: QueryClient, change: PreferencesChange): Promise<Preferences> {
  const current = await queries.ensureQueryData(preferencesQuery)
  const saved = await answerOf(notifications.PUT('/v1/preferences', { body: change(current) }))
  if (saved.locale === currentLocale()) {
    forgetUnsavedLanguage()
  }
  return saved
}

export function useSavePreferences() {
  const queries = useQueryClient()
  const { queryKey } = preferencesQuery

  return useMutation({
    mutationKey: MUTATION_KEY,
    scope: { id: 'preferences' },
    mutationFn: (change: PreferencesChange) => savePreferences(queries, change),
    onMutate: async (change) => {
      if (queries.getQueryData(queryKey) === undefined) {
        return undefined
      }
      await queries.cancelQueries({ queryKey })
      const before = queries.getQueryData(queryKey)
      queries.setQueryData(queryKey, (current) => current && change(current))
      return before
    },
    onSuccess: (saved) => {
      if (queries.isMutating({ mutationKey: MUTATION_KEY }) === 1) {
        queries.setQueryData(queryKey, saved)
      }
    },
    onError: (_error, _change, before) => {
      queries.setQueryData(queryKey, before)
      return queries.invalidateQueries({ queryKey })
    },
  })
}

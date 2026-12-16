import { queryOptions, useQuery } from '@tanstack/vue-query'
import { answerOf, bank } from '@/shared/api/client'
import { csrfToken } from '@/shared/api/cookies'
import { ApiError } from '@/shared/api/errors'
import type { components } from '@/shared/api/generated/bank'
import { currentLocale } from '@/shared/i18n'
import { forgetUnsavedLanguage } from '@/shared/i18n/unsavedLanguage'
import { forgetOperations } from '@/shared/idempotency/operation'
import { forgetReturnPath } from './returnPath'

export type User = components['schemas']['CurrentUserResponse']

async function loadUser(): Promise<User | null> {
  try {
    return await answerOf(bank.GET('/v1/me'))
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}

export const sessionQuery = queryOptions({
  queryKey: ['session'],
  queryFn: loadUser,
  staleTime: Infinity,
  gcTime: Infinity,
})

export function useUser() {
  return useQuery(sessionQuery).data
}

function openKeycloak(parameters: Record<string, string>): void {
  const query = new URLSearchParams({ ui_locales: currentLocale(), ...parameters })
  window.location.assign(`/oauth2/authorization/keycloak?${query}`)
}

export function signIn(): void {
  openKeycloak({})
}

export function register(): void {
  openKeycloak({ prompt: 'create' })
}

export function signOut(): void {
  forgetOperations()
  forgetReturnPath()
  forgetUnsavedLanguage()
  const form = document.createElement('form')
  form.method = 'post'
  form.action = '/logout'
  const token = document.createElement('input')
  token.type = 'hidden'
  token.name = '_csrf'
  token.value = csrfToken()
  form.append(token)
  document.body.append(form)
  form.submit()
}

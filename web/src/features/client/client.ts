import { queryOptions, useQuery } from '@tanstack/vue-query'
import { answerOf, bank } from '@/shared/api/client'
import { ApiError } from '@/shared/api/errors'
import type { components } from '@/shared/api/generated/bank'
import { runOnce } from '@/shared/idempotency/operation'

export type Client = components['schemas']['ClientResponse']
export type ClientForm = components['schemas']['OnboardClientRequest']

async function loadClient(): Promise<Client | null> {
  try {
    return await answerOf(bank.GET('/v1/clients/me'))
  } catch (error) {
    if (error instanceof ApiError && error.code === 'ONBOARDING_REQUIRED') {
      return null
    }
    throw error
  }
}

export const clientQuery = queryOptions({
  queryKey: ['client'],
  queryFn: loadClient,
  staleTime: Infinity,
  gcTime: Infinity,
})

export function useClient() {
  return useQuery(clientQuery).data
}

export function becomeClient(form: ClientForm): Promise<Client> {
  return runOnce('onboarding', form, (key) =>
    answerOf(bank.POST('/v1/clients', { params: { header: { 'Idempotency-Key': key } }, body: form })),
  )
}

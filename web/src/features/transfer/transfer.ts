import { queryOptions, useQuery } from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, bank } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/bank'
import { runOnce } from '@/shared/idempotency/operation'

export type Transfer = components['schemas']['TransferResponse']
export type TransferOrder = components['schemas']['CreateTransferRequest']
export type Recipient = components['schemas']['RecipientResponse']

const FAST_CHECKS = 15
const FAST_CHECK_MS = 2_000
const SLOW_CHECK_MS = 10_000

export function findRecipient(search: { phone: string; currency: string }): Promise<Recipient> {
  return answerOf(bank.POST('/v1/recipients/search', { body: search }))
}

export function sendTransfer(order: TransferOrder): Promise<Transfer> {
  return runOnce('transfer', order, (key) =>
    answerOf(bank.POST('/v1/transfers', { params: { header: { 'Idempotency-Key': key } }, body: order })),
  )
}

export function transferQuery(id: string) {
  return queryOptions({
    queryKey: ['transfer', id],
    queryFn: () => answerOf(bank.GET('/v1/transfers/{id}', { params: { path: { id } } })),
    refetchInterval: ({ state }) => checkAgainIn(state.data?.status, state.dataUpdateCount),
  })
}

export function useTransfer(id: () => string) {
  return useQuery(computed(() => transferQuery(id())))
}

export function checkAgainIn(status: Transfer['status'] | undefined, checks: number): number | false {
  if (status !== 'PROCESSING') {
    return false
  }
  return checks <= FAST_CHECKS ? FAST_CHECK_MS : SLOW_CHECK_MS
}

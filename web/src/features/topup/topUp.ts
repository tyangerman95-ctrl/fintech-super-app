import { answerOf, bank } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/bank'
import { runOnce } from '@/shared/idempotency/operation'

export type TopUp = components['schemas']['TopUpResponse']

export function topUp(order: { accountId: string; amount: number }): Promise<TopUp> {
  const { accountId, amount } = order
  return runOnce('top-up', order, (key) =>
    answerOf(
      bank.POST('/v1/accounts/{accountId}/top-ups', {
        params: { path: { accountId }, header: { 'Idempotency-Key': key } },
        body: { amount },
      }),
    ),
  )
}

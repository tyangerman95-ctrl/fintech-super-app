import { queryOptions, useQuery, type QueryClient } from '@tanstack/vue-query'
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { answerOf, bank } from '@/shared/api/client'
import type { components } from '@/shared/api/generated/bank'
import { runOnce } from '@/shared/idempotency/operation'

export type Account = components['schemas']['AccountResponse']

export const CURRENCIES = ['KZT', 'USD', 'EUR'] as const
export type Currency = (typeof CURRENCIES)[number]

const REREAD_DELAYS_MS = [1_000, 4_000]

export const accountsQuery = queryOptions({
  queryKey: ['accounts'],
  queryFn: () => answerOf(bank.GET('/v1/accounts')),
})

export function useAccounts() {
  return useQuery(accountsQuery)
}

export function useAccount(id: () => string) {
  const { data, error, refetch } = useAccounts()
  const account = computed(() => data.value?.find((found) => found.id === id()))
  const missing = computed(() => data.value !== undefined && account.value === undefined)
  return { account, missing, error, refetch }
}

export function openAccount(currency: Currency): Promise<Account> {
  return runOnce('open-account', { currency }, (key) =>
    answerOf(
      bank.POST('/v1/accounts', { params: { header: { 'Idempotency-Key': key } }, body: { currency } }),
    ),
  )
}

export function refreshMoney(queries: QueryClient): void {
  const reread = (name: string) => void queries.invalidateQueries({ queryKey: [name] })
  reread('accounts')
  reread('statement')
  REREAD_DELAYS_MS.forEach((delay) => setTimeout(() => reread('statement'), delay))
}

export function useAccountNames() {
  const { t } = useI18n()

  function accountName({ currency }: Pick<Account, 'currency'>): string {
    const known = CURRENCIES.find((code) => code === currency)
    return known ? t(`accounts.names.${known}`) : t('accounts.otherName', { currency })
  }

  function accountNumber({ id }: Pick<Account, 'id'>): string {
    return `•• ${id.slice(-4).toUpperCase()}`
  }

  return { accountName, accountNumber }
}

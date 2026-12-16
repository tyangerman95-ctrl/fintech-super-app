import { useI18n } from 'vue-i18n'
import { amountProblem, MAX_OPERATION_AMOUNT } from './limits'
import { formatMoney } from './money'

export function useAmountCheck() {
  const { t, locale } = useI18n()

  return (amount: number | null, currency: string, available?: number): string | undefined => {
    const problem = amountProblem(amount, available)
    const limit = formatMoney({ amount: MAX_OPERATION_AMOUNT, currency }, locale.value)
    return problem && t(`amount.${problem}`, { limit })
  }
}

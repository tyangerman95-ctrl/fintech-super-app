export const MAX_OPERATION_AMOUNT = 100_000_000

export type AmountProblem = 'missing' | 'limit' | 'insufficient'

export function amountProblem(amount: number | null, available = Infinity): AmountProblem | undefined {
  if (amount === null || amount <= 0) {
    return 'missing'
  }
  if (amount > available) {
    return 'insufficient'
  }
  return amount > MAX_OPERATION_AMOUNT ? 'limit' : undefined
}

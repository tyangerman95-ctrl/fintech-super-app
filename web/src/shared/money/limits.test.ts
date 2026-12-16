import { describe, expect, it } from 'vitest'
import { amountProblem, MAX_OPERATION_AMOUNT } from './limits'

describe('amountProblem', () => {
  it('finds what is wrong with an amount', () => {
    expect(amountProblem(null)).toBe('missing')
    expect(amountProblem(0)).toBe('missing')
    expect(amountProblem(101, 100)).toBe('insufficient')
    expect(amountProblem(MAX_OPERATION_AMOUNT + 1)).toBe('limit')
  })

  it('accepts the whole balance and the limit itself', () => {
    expect(amountProblem(100, 100)).toBeUndefined()
    expect(amountProblem(MAX_OPERATION_AMOUNT)).toBeUndefined()
  })
})

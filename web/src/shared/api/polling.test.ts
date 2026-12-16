import { describe, expect, it } from 'vitest'
import { checkAgainIn } from './polling'

describe('checkAgainIn', () => {
  it('asks often at first, then rarely, and stops when the work is done', () => {
    expect(checkAgainIn(true, 1)).toBe(2_000)
    expect(checkAgainIn(true, 100)).toBe(10_000)
    expect(checkAgainIn(false, 1)).toBe(false)
  })
})

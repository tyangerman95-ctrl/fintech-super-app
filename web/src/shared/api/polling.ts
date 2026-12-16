const FAST_CHECKS = 15
const FAST_CHECK_MS = 2_000
const SLOW_CHECK_MS = 10_000

export function checkAgainIn(inProgress: boolean, checks: number): number | false {
  if (!inProgress) {
    return false
  }
  return checks <= FAST_CHECKS ? FAST_CHECK_MS : SLOW_CHECK_MS
}

export type SignOutReason = 'idle' | 'ended' | 'failed'

const STORAGE_KEY = 'sign-out-reason'

export function rememberSignOutReason(reason: SignOutReason): void {
  sessionStorage.setItem(STORAGE_KEY, reason)
}

export function takeSignOutReason(): SignOutReason | null {
  const reason = sessionStorage.getItem(STORAGE_KEY)
  sessionStorage.removeItem(STORAGE_KEY)
  return reason === 'idle' || reason === 'ended' || reason === 'failed' ? reason : null
}

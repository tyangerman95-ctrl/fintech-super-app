export interface IdleTimerOptions {
  limit: number
  warning: number
  onWarning: (secondsLeft: number) => void
  onActive: () => void
  onExpired: () => void
}

export interface IdleTimer {
  stay: () => void
  stop: () => void
}

const STORAGE_KEY = 'last-activity'
const CHECK_EVERY_MS = 1_000
const ACTIVITY_EVENTS = ['pointerdown', 'keydown', 'scroll'] as const

export function startIdleTimer(options: IdleTimerOptions): IdleTimer {
  let warned = false

  const lastActivity = () => Number(localStorage.getItem(STORAGE_KEY) ?? 0)
  const touch = () => localStorage.setItem(STORAGE_KEY, String(Date.now()))

  const onActivity = () => {
    if (!warned && Date.now() - lastActivity() >= CHECK_EVERY_MS) {
      check()
      if (!warned) {
        touch()
        options.onActive()
      }
    }
  }

  const check = () => {
    const left = lastActivity() + options.limit - Date.now()
    if (left <= 0) {
      stop()
      options.onExpired()
    } else if (left <= options.warning) {
      warned = true
      options.onWarning(Math.ceil(left / 1000))
    } else if (warned) {
      warned = false
      options.onActive()
    }
  }

  const stop = () => {
    clearInterval(interval)
    ACTIVITY_EVENTS.forEach((event) => removeEventListener(event, onActivity, { capture: true }))
    document.removeEventListener('visibilitychange', check)
  }

  const stay = () => {
    touch()
    check()
  }

  touch()
  const interval = setInterval(check, CHECK_EVERY_MS)
  ACTIVITY_EVENTS.forEach((event) => addEventListener(event, onActivity, { capture: true, passive: true }))
  document.addEventListener('visibilitychange', check)

  return { stay, stop }
}

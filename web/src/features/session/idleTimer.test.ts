import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { startIdleTimer, type IdleTimer } from './idleTimer'

const MINUTE = 60_000

describe('startIdleTimer', () => {
  const onWarning = vi.fn()
  const onActive = vi.fn()
  const onExpired = vi.fn()
  let timer: IdleTimer

  beforeEach(() => {
    vi.useFakeTimers()
    localStorage.clear()
    vi.clearAllMocks()
    timer = startIdleTimer({ limit: 15 * MINUTE, warning: MINUTE, onWarning, onActive, onExpired })
  })

  afterEach(() => {
    timer.stop()
    vi.useRealTimers()
  })

  it('warns a minute before and then ends the session once', () => {
    vi.advanceTimersByTime(14 * MINUTE - 1_000)
    expect(onWarning).not.toHaveBeenCalled()

    vi.advanceTimersByTime(1_000)
    expect(onWarning).toHaveBeenLastCalledWith(60)

    vi.advanceTimersByTime(5 * MINUTE)
    expect(onExpired).toHaveBeenCalledOnce()
  })

  it('counts from the last action of the user', () => {
    vi.advanceTimersByTime(10 * MINUTE)
    window.dispatchEvent(new Event('keydown'))
    expect(onActive).toHaveBeenCalledOnce()

    vi.advanceTimersByTime(13 * MINUTE)
    expect(onWarning).not.toHaveBeenCalled()
  })

  it('needs a clear answer once the warning is shown', () => {
    vi.advanceTimersByTime(14 * MINUTE)
    window.dispatchEvent(new Event('scroll'))
    vi.advanceTimersByTime(1_000)
    expect(onWarning).toHaveBeenLastCalledWith(59)

    timer.stay()
    expect(onActive).toHaveBeenCalledOnce()
    vi.advanceTimersByTime(13 * MINUTE)
    expect(onExpired).not.toHaveBeenCalled()
  })

  it('respects activity in another tab', () => {
    vi.advanceTimersByTime(14 * MINUTE)
    localStorage.setItem('last-activity', String(Date.now()))
    vi.advanceTimersByTime(1_000)
    expect(onActive).toHaveBeenCalledOnce()
  })

  it('ends the session when the laptop wakes up too late', () => {
    vi.setSystemTime(Date.now() + 60 * MINUTE)
    window.dispatchEvent(new Event('pointerdown'))
    expect(onExpired).toHaveBeenCalledOnce()
  })
})

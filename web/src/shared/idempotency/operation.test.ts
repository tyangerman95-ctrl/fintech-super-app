import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '@/shared/api/errors'
import { OutcomeUnknownError, runOnce } from './operation'

const transfer = { phone: '+77010000000', amount: 100_000 }

function recorder(...outcomes: (ApiError | 'ok')[]) {
  const keys: string[] = []
  const send = (key: string) => {
    keys.push(key)
    const outcome = outcomes[Math.min(keys.length, outcomes.length) - 1]
    return outcome === 'ok' ? Promise.resolve('done') : Promise.reject(outcome)
  }
  return { keys, send }
}

function settle<T>(promise: Promise<T>): Promise<unknown> {
  return promise.catch((error: unknown) => error)
}

describe('runOnce', () => {
  beforeEach(() => {
    sessionStorage.clear()
    vi.useFakeTimers({ toFake: ['setTimeout'] })
    vi.setTimerTickMode('nextTimerAsync')
  })

  afterEach(() => {
    vi.useRealTimers()
  })

  it.each([
    new ApiError(0, undefined),
    new ApiError(503, 'SERVICE_UNAVAILABLE'),
    new ApiError(409, 'REQUEST_IN_PROGRESS'),
  ])('repeats with the same key when the outcome is unknown: $status', async (failure) => {
    const { keys, send } = recorder(failure, failure, 'ok')

    expect(await settle(runOnce('transfer', transfer, send))).toBe('done')
    expect(keys).toHaveLength(3)
    expect(new Set(keys).size).toBe(1)
  })

  it('keeps the key after giving up, so a manual repeat cannot pay twice', async () => {
    const failing = recorder(new ApiError(503, undefined))
    const error = await settle(runOnce('transfer', transfer, failing.send))
    expect(error).toBeInstanceOf(OutcomeUnknownError)

    const repeated = recorder('ok')
    await settle(runOnce('transfer', transfer, repeated.send))
    expect(repeated.keys[0]).toBe(failing.keys[0])
  })

  it('does not wait for retries when the session has ended, and keeps the key for after sign-in', async () => {
    const ended = recorder(new ApiError(401, undefined))
    expect(await settle(runOnce('transfer', transfer, ended.send))).toBeInstanceOf(OutcomeUnknownError)
    expect(ended.keys).toHaveLength(1)

    const afterSignIn = recorder('ok')
    await settle(runOnce('transfer', transfer, afterSignIn.send))
    expect(afterSignIn.keys[0]).toBe(ended.keys[0])
  })

  it('takes a new key for changed data', async () => {
    const first = recorder(new ApiError(503, undefined))
    await settle(runOnce('transfer', transfer, first.send))

    const changed = recorder('ok')
    await settle(runOnce('transfer', { ...transfer, amount: 200_000 }, changed.send))
    expect(changed.keys[0]).not.toBe(first.keys[0])
  })

  it('takes a new key after a final answer', async () => {
    const rejected = recorder(new ApiError(404, 'RECIPIENT_NOT_FOUND'))
    expect(await settle(runOnce('transfer', transfer, rejected.send))).toMatchObject({
      code: 'RECIPIENT_NOT_FOUND',
    })
    expect(rejected.keys).toHaveLength(1)

    const { keys, send } = recorder('ok')
    await settle(runOnce('transfer', transfer, send))
    await settle(runOnce('transfer', transfer, send))
    expect(new Set([...rejected.keys, ...keys]).size).toBe(3)
  })

  it('sends a double click once', async () => {
    const { keys, send } = recorder('ok')
    await settle(Promise.all([runOnce('transfer', transfer, send), runOnce('transfer', transfer, send)]))
    expect(keys).toHaveLength(1)
  })

  it('stores no personal data', async () => {
    await settle(runOnce('transfer', transfer, recorder(new ApiError(0, undefined)).send))
    expect(JSON.stringify({ ...sessionStorage })).not.toContain(transfer.phone)
  })
})

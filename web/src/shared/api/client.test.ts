import { beforeEach, describe, expect, it, vi } from 'vitest'
import { answerOf, bank, onSignedOut } from './client'
import { ApiError } from './errors'

function answerWith(status: number, body: unknown) {
  const requests: Request[] = []
  vi.stubGlobal('fetch', (request: Request) => {
    requests.push(request)
    return Promise.resolve(
      new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } }),
    )
  })
  return requests
}

const openAccount = () =>
  answerOf(
    bank.POST('/v1/accounts', {
      params: { header: { 'Idempotency-Key': 'key-1' } },
      body: { currency: 'KZT' },
    }),
  )

describe('api client', () => {
  beforeEach(() => {
    document.cookie = 'XSRF-TOKEN=csrf-token'
  })

  it('proves that a changing request comes from the app', async () => {
    const requests = answerWith(201, { id: '1' })
    await openAccount()
    expect(requests[0]?.url).toContain('/api/bank/v1/accounts')
    expect(requests[0]?.headers.get('X-XSRF-TOKEN')).toBe('csrf-token')
    expect(requests[0]?.headers.get('Idempotency-Key')).toBe('key-1')
  })

  it('does not send the CSRF token with reads', async () => {
    const requests = answerWith(200, [])
    await answerOf(bank.GET('/v1/accounts'))
    expect(requests[0]?.headers.has('X-XSRF-TOKEN')).toBe(false)
  })

  it('turns a problem into an error with a code', async () => {
    answerWith(403, { status: 403, code: 'ONBOARDING_REQUIRED', detail: 'Complete onboarding first' })
    await expect(openAccount()).rejects.toMatchObject({ status: 403, code: 'ONBOARDING_REQUIRED' })
  })

  it('reports a lost connection as an unknown outcome', async () => {
    vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')))
    const error = await openAccount().catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).mayHaveBeenProcessed).toBe(true)
  })

  it('reports a broken body as an unknown outcome', async () => {
    vi.stubGlobal('fetch', () => Promise.resolve(new Response('{"id":', { status: 201 })))
    await expect(openAccount()).rejects.toMatchObject({ mayHaveBeenProcessed: true })
  })

  it('tells the app that the session has ended', async () => {
    const listener = vi.fn()
    const stop = onSignedOut(listener)
    answerWith(401, null)
    await expect(answerOf(bank.GET('/v1/me'))).rejects.toMatchObject({ status: 401 })
    expect(listener).toHaveBeenCalledOnce()
    stop()
  })
})

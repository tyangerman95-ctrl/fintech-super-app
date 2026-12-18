import { vi } from 'vitest'

export interface BankRequest {
  method: string
  path: string
  key: string | null
  body: unknown
}

export type Answer = [status: number, body: unknown] | 'lost'
export type Handlers = Record<string, (request: BankRequest) => Answer | Promise<Answer>>

export const ALICE = {
  id: 'c-alice',
  phone: '+77010000001',
  firstName: 'Alice',
  lastName: 'Smith',
  createdAt: '2026-12-01T08:00:00Z',
}

export const TENGE = {
  id: '0197c0de-0000-7000-8000-00000000aaaa',
  currency: 'KZT',
  balance: 1_000_000,
  availableBalance: 900_000,
  openedAt: '2026-12-01T08:00:00Z',
}

const signedInClient: Handlers = {
  'GET /v1/me': () => [200, { userId: 'alice', username: 'alice' }],
  'GET /v1/clients/me': () => [200, ALICE],
  'GET /v1/accounts': () => [200, [TENGE]],
  'GET /api/notifications/v1/preferences': () => [200, { locale: 'ru', channels: ['PUSH'] }],
  'PUT /api/notifications/v1/preferences': ({ body }) => [200, body],
  'GET /api/assistant/v1/status': () => [200, { enabled: true, questionsLeftToday: 20 }],
  [`GET /v1/accounts/${TENGE.id}/statement`]: () => [
    200,
    { accountId: TENGE.id, lines: [], nextBefore: null },
  ],
}

export function fakeBank(handlers: Handlers = {}): BankRequest[] {
  const requests: BankRequest[] = []
  const all = { ...signedInClient, ...handlers }
  vi.stubGlobal('fetch', async (request: Request) => {
    const path = new URL(request.url).pathname.replace('/api/bank', '')
    const text = await request.text()
    const received: BankRequest = {
      method: request.method,
      path,
      key: request.headers.get('Idempotency-Key'),
      body: text === '' ? null : JSON.parse(text),
    }
    requests.push(received)
    const handler = all[`${request.method} ${path}`]
    if (!handler) {
      throw new Error(`Unexpected request ${request.method} ${path}`)
    }
    const answer = await handler(received)
    if (answer === 'lost') {
      throw new TypeError('Failed to fetch')
    }
    const [status, body] = answer
    return new Response(status === 204 ? null : JSON.stringify(body), { status })
  })
  return requests
}

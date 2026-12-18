import createClient, { type Middleware } from 'openapi-fetch'
import { csrfToken } from './cookies'
import { ApiError, NETWORK_FAILURE, readProblem } from './errors'
import type { paths as AssistantPaths } from './generated/assistant'
import type { paths as BankPaths } from './generated/bank'
import type { paths as MarketplacePaths } from './generated/marketplace'
import type { paths as NotificationPaths } from './generated/notification'

const REQUEST_TIMEOUT_MS = 30_000
const SAFE_METHODS = ['GET', 'HEAD']

type Listener = () => void

const signedOutListeners = new Set<Listener>()
let lastAnswerAt = 0

export function onSignedOut(listener: Listener): Listener {
  signedOutListeners.add(listener)
  return () => signedOutListeners.delete(listener)
}

export function millisecondsSinceLastAnswer(): number {
  return Date.now() - lastAnswerAt
}

const transport: Middleware = {
  onRequest({ request }) {
    if (!SAFE_METHODS.includes(request.method)) {
      request.headers.set('X-XSRF-TOKEN', csrfToken())
    }
    return request
  },
  async onResponse({ response }) {
    lastAnswerAt = Date.now()
    if (response.ok) {
      return
    }
    if (response.status === 401) {
      signedOutListeners.forEach((notify) => notify())
    }
    throw await readProblem(response)
  },
  onError({ error }) {
    return error instanceof ApiError
      ? error
      : new ApiError(NETWORK_FAILURE, undefined, error instanceof Error ? error.message : undefined)
  },
}

function client<Paths extends object>(path: string) {
  const created = createClient<Paths>({
    baseUrl: window.location.origin + path,
    fetch: (request) => fetch(request, { signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS) }),
  })
  created.use(transport)
  return created
}

export const bank = client<BankPaths>('/api/bank')
export const notifications = client<NotificationPaths>('/api/notifications')
export const marketplace = client<MarketplacePaths>('/api/marketplace')
export const assistant = client<AssistantPaths>('/api/assistant')

export async function answerOf<T>(call: Promise<{ data?: T }>): Promise<T> {
  try {
    const { data } = await call
    return data as T
  } catch (error) {
    throw error instanceof ApiError ? error : new ApiError(NETWORK_FAILURE, undefined, String(error))
  }
}

import { ApiError } from '@/shared/api/errors'

const PREFIX = 'operation:'
const RETRY_DELAYS_MS = [1_000, 2_000, 4_000]

interface StoredKey {
  key: string
  fingerprint: string
}

export class OutcomeUnknownError extends Error {
  constructor(override readonly cause: ApiError) {
    super('The server did not confirm the result of the operation')
    this.name = 'OutcomeUnknownError'
  }
}

async function fingerprintOf(payload: unknown): Promise<string> {
  const bytes = new TextEncoder().encode(JSON.stringify(payload))
  const digest = await crypto.subtle.digest('SHA-256', bytes)
  return Array.from(new Uint8Array(digest), (byte) => byte.toString(16).padStart(2, '0')).join('')
}

function read(name: string): StoredKey | null {
  const stored = sessionStorage.getItem(PREFIX + name)
  return stored === null ? null : (JSON.parse(stored) as StoredKey)
}

async function keyFor(name: string, payload: unknown): Promise<string> {
  const fingerprint = await fingerprintOf(payload)
  const stored = read(name)
  if (stored?.fingerprint === fingerprint) {
    return stored.key
  }
  const key = crypto.randomUUID()
  sessionStorage.setItem(PREFIX + name, JSON.stringify({ key, fingerprint } satisfies StoredKey))
  return key
}

function release(name: string, key: string): void {
  if (read(name)?.key === key) {
    sessionStorage.removeItem(PREFIX + name)
  }
}

const pause = (milliseconds: number) => new Promise((resolve) => setTimeout(resolve, milliseconds))

const running = new Map<string, Promise<unknown>>()

export function runOnce<T>(name: string, payload: unknown, send: (key: string) => Promise<T>): Promise<T> {
  const id = name + JSON.stringify(payload)
  const current = running.get(id)
  if (current) {
    return current as Promise<T>
  }
  const started = execute(name, payload, send).finally(() => running.delete(id))
  running.set(id, started)
  return started
}

async function execute<T>(name: string, payload: unknown, send: (key: string) => Promise<T>): Promise<T> {
  const key = await keyFor(name, payload)
  for (let attempt = 0; ; attempt++) {
    try {
      const result = await send(key)
      release(name, key)
      return result
    } catch (error) {
      if (!(error instanceof ApiError)) {
        throw error
      }
      if (!error.mayHaveBeenProcessed) {
        release(name, key)
        throw error
      }
      const delay = RETRY_DELAYS_MS[attempt]
      if (delay === undefined || error.status === 401) {
        throw new OutcomeUnknownError(error)
      }
      await pause(delay)
    }
  }
}

export function forgetOperations(): void {
  Object.keys(sessionStorage)
    .filter((name) => name.startsWith(PREFIX))
    .forEach((name) => sessionStorage.removeItem(name))
}

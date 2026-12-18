import { QueryClient } from '@tanstack/vue-query'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createMemoryHistory } from 'vue-router'
import { takeReturnPath } from '@/features/session/returnPath'
import { answerOf, bank } from '@/shared/api/client'
import { createAppRouter } from './router'
import { leaveWhenSessionEnds } from './sessionEnd'
import { eventually } from '@/testing/eventually'

function answerWith(status: number, body: unknown = null) {
  vi.stubGlobal('fetch', () => Promise.resolve(new Response(JSON.stringify(body), { status })))
}

async function open(path: string) {
  const queries = new QueryClient({ defaultOptions: { queries: { retry: false } } })
  const router = createAppRouter(queries, createMemoryHistory())
  await router.push(path)
  return router.currentRoute.value
}

describe('router', () => {
  beforeEach(() => {
    sessionStorage.clear()
  })

  it('sends a visitor to the welcome page and remembers where they were going', async () => {
    answerWith(401)
    expect((await open('/settings?tab=1')).name).toBe('welcome')
    expect(sessionStorage.getItem('return-path')).toBe('/settings?tab=1')
  })

  it('returns to the remembered page after sign-in, once', async () => {
    sessionStorage.setItem('return-path', '/settings')
    answerWith(200, { userId: '1', username: 'alice' })
    expect((await open('/')).name).toBe('settings')
    expect((await open('/')).name).toBe('home')
  })

  it('forgets the data and leaves when the session ends during work', async () => {
    answerWith(200, { userId: '1', username: 'alice' })
    const queries = new QueryClient()
    const router = createAppRouter(queries, createMemoryHistory())
    const stop = leaveWhenSessionEnds(queries, router)
    await router.push('/settings')
    queries.setQueryData(['accounts'], [{ balance: 100 }])

    answerWith(401)
    await answerOf(bank.GET('/v1/accounts')).catch(() => undefined)

    await eventually(() => expect(router.currentRoute.value.name).toBe('welcome'))
    expect(queries.getQueryData(['accounts'])).toBeUndefined()
    expect(sessionStorage.getItem('return-path')).toBe('/settings')
    expect(sessionStorage.getItem('sign-out-reason')).toBe('ended')
    stop()
  })

  it('explains a failed sign-in', async () => {
    answerWith(401)
    expect((await open('/?sign-in=failed')).fullPath).toBe('/welcome')
    expect(sessionStorage.getItem('sign-out-reason')).toBe('failed')
  })

  it('shows the unavailable page when the bank does not answer', async () => {
    answerWith(503)
    const route = await open('/settings')
    expect(route.name).toBe('unavailable')
    expect(route.query.from).toBe('/settings')
  })

  it('never returns to another site', () => {
    for (const path of ['https://evil.example', '//evil.example', '/\\evil.example']) {
      sessionStorage.setItem('return-path', path)
      expect(takeReturnPath()).toBeNull()
    }
  })
})

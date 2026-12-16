import type { QueryClient } from '@tanstack/vue-query'
import type { Router } from 'vue-router'
import { rememberReturnPath } from '@/features/session/returnPath'
import { sessionQuery } from '@/features/session/session'
import { rememberSignOutReason } from '@/features/session/signOutReason'
import { onSignedOut } from '@/shared/api/client'

export function leaveWhenSessionEnds(queries: QueryClient, router: Router): () => void {
  return onSignedOut(() => {
    if (!queries.getQueryData(sessionQuery.queryKey)) {
      return
    }
    rememberReturnPath(router.currentRoute.value.fullPath)
    rememberSignOutReason('ended')
    queries.clear()
    queries.setQueryData(sessionQuery.queryKey, null)
    void router.push({ name: 'welcome' })
  })
}

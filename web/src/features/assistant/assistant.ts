import {
  useInfiniteQuery,
  useMutation,
  useMutationState,
  useQuery,
  useQueryClient,
  type InfiniteData,
  type MutationState,
  type QueryClient,
} from '@tanstack/vue-query'
import { computed } from 'vue'
import { answerOf, assistant } from '@/shared/api/client'
import { ApiError } from '@/shared/api/errors'
import type { components } from '@/shared/api/generated/assistant'
import { pagesOf } from '@/shared/api/pages'

type Schemas = components['schemas']
export type AnsweredQuestion = Schemas['AnsweredQuestion']
export type NewQuestion = Schemas['AskRequest'] & { key: string }

export const QUESTION_MAX_LENGTH = 500

const CHECK_EVERY_MS = 2_000
const MAX_CHECKS = 13
const STATUS_IS_FRESH_MS = 60_000

const questionsKey = ['assistant', 'questions']
const statusKey = ['assistant', 'status']
const askKey = ['assistant', 'ask']

export function useAssistantStatus() {
  return useQuery({
    queryKey: statusKey,
    queryFn: () => answerOf(assistant.GET('/v1/status')),
    staleTime: STATUS_IS_FRESH_MS,
  })
}

export function useConversation() {
  return useInfiniteQuery(
    pagesOf(questionsKey, (query) => answerOf(assistant.GET('/v1/questions', { params: { query } }))),
  )
}

export function useAsk() {
  const queries = useQueryClient()
  return useMutation({
    mutationKey: askKey,
    networkMode: 'always',
    mutationFn: ({ key, ...body }: NewQuestion) =>
      answerOf(assistant.POST('/v1/questions', { params: { header: { 'Idempotency-Key': key } }, body })),
    retry: (checks, error) =>
      checks < MAX_CHECKS && error instanceof ApiError && error.code === 'REQUEST_IN_PROGRESS',
    retryDelay: CHECK_EVERY_MS,
    onSuccess: (answered) => addToConversation(queries, answered),
    onSettled: () => void queries.invalidateQueries({ queryKey: statusKey }),
  })
}

export function useLastAsked() {
  const asked = useMutationState({
    filters: { mutationKey: askKey },
    select: ({ state }) => state as MutationState<AnsweredQuestion, Error, NewQuestion>,
  })
  return computed(() => asked.value.at(-1))
}

export function useForget() {
  const queries = useQueryClient()
  return useMutation({
    mutationFn: () => answerOf(assistant.DELETE('/v1/questions')),
    onSuccess: () => {
      const asked = queries.getMutationCache()
      asked.findAll({ mutationKey: askKey }).forEach((mutation) => asked.remove(mutation))
      return queries.resetQueries({ queryKey: questionsKey })
    },
  })
}

function addToConversation(queries: QueryClient, answered: AnsweredQuestion): void {
  const known = queries.getQueryData<InfiniteData<Schemas['Conversation']>>(questionsKey)
  if (!known) {
    void queries.invalidateQueries({ queryKey: questionsKey })
    return
  }
  const pages = known.pages.map((page, index) => {
    const others = page.questions.filter(({ id }) => id !== answered.id)
    return { ...page, questions: index === 0 ? [answered, ...others] : others }
  })
  queries.setQueryData(questionsKey, { ...known, pages })
}

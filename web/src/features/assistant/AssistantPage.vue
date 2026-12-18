<script setup lang="ts">
import { computed, nextTick, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { ApiError, type ErrorCode } from '@/shared/api/errors'
import { groupByDay } from '@/shared/dates/dates'
import { amountsHidden, concealNumbers } from '@/shared/money/privacy'
import BaseButton from '@/shared/ui/BaseButton.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import ListSkeleton from '@/shared/ui/ListSkeleton.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import { useAsk, useAssistantStatus, useConversation, useLastAsked, type NewQuestion } from './assistant'
import ForgetConversation from './ForgetConversation.vue'
import MessageText from './MessageText.vue'
import QuestionForm from './QuestionForm.vue'

const { t, locale } = useI18n()
const { data: status, error: statusError, refetch: readStatus } = useAssistantStatus()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = useConversation()
const { mutate, data: answered } = useAsk()
const asked = useLastAsked()
const end = useTemplateRef('end')
const conversation = useTemplateRef('conversation')

const FINAL_REFUSALS: (ErrorCode | undefined)[] = ['ANSWER_BLOCKED', 'DAILY_LIMIT_REACHED']
const SUGGESTIONS = ['balance', 'month', 'operations', 'order'] as const

const answers = computed(() => data.value?.pages.flatMap(({ questions }) => questions).reverse() ?? [])
const days = computed(() => groupByDay(answers.value, ({ askedAt }) => askedAt, locale.value))
const thinking = computed(() => asked.value?.status === 'pending')
const unanswered = computed(() => (asked.value?.status === 'success' ? undefined : asked.value))
const isEmpty = computed(() => data.value !== undefined && answers.value.length === 0 && !unanswered.value)
const canRepeat = computed(() => {
  const failure = unanswered.value?.error
  return !(failure instanceof ApiError && FINAL_REFUSALS.includes(failure.code))
})
const announcement = computed(() => {
  if (thinking.value) {
    return t('assistant.thinking')
  }
  const answer = answered.value?.answer ?? ''
  return amountsHidden.value ? concealNumbers(answer) : answer
})

function ask(text: string): void {
  mutate({ text, language: locale.value as NewQuestion['language'], key: crypto.randomUUID() })
}

async function askSuggested(text: string): Promise<void> {
  ask(text)
  await nextTick()
  conversation.value?.focus({ preventScroll: true })
}

function repeat(): void {
  const question = unanswered.value?.variables
  if (question) {
    mutate(question)
  }
}

watch(
  [() => answers.value.at(-1)?.id, () => asked.value?.status, () => status.value?.enabled],
  async () => {
    await nextTick()
    end.value?.scrollIntoView({ block: 'end' })
  },
  { immediate: true },
)
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-end justify-between gap-3">
      <PageTitle :title="t('pages.assistant')" back="/" />
      <div v-if="answers.length > 0" class="flex">
        <HideAmounts />
        <ForgetConversation v-if="!thinking" />
      </div>
    </div>
    <ErrorNote v-if="statusError" :error="statusError" :retry="readStatus" />
    <EmptyState v-else-if="status?.enabled === false" :title="t('errors.codes.ASSISTANT_DISABLED')" />
    <template v-else>
      <ErrorNote v-if="error" :error="error" :retry="refetch" />
      <ListSkeleton v-else-if="!data" />
      <div ref="conversation" tabindex="-1" class="grid gap-6 outline-none empty:hidden">
        <EmptyState v-if="isEmpty" :title="t('assistant.emptyTitle')" :text="t('assistant.emptyText')">
          <ul class="flex flex-wrap gap-2">
            <li v-for="suggestion in SUGGESTIONS" :key="suggestion">
              <BaseButton variant="secondary" @click="askSuggested(t(`assistant.suggestions.${suggestion}`))">
                {{ t(`assistant.suggestions.${suggestion}`) }}
              </BaseButton>
            </li>
          </ul>
        </EmptyState>
        <BaseButton
          v-if="hasNextPage"
          variant="secondary"
          :loading="isFetchingNextPage"
          @click="fetchNextPage()"
        >
          {{ t('app.more') }}
        </BaseButton>
        <section v-for="day in days" :key="day.title" class="grid gap-4">
          <h2 class="text-center text-sm font-medium text-muted">{{ day.title }}</h2>
          <article v-for="item in day.items" :key="item.id" class="grid gap-2">
            <MessageText :text="item.text" mine />
            <MessageText :text="item.answer" />
          </article>
        </section>
        <div v-if="unanswered?.variables" class="grid gap-2">
          <MessageText :text="unanswered.variables.text" mine />
          <p v-if="thinking" class="animate-pulse text-muted">{{ t('assistant.thinking') }}</p>
          <ErrorNote v-else :error="unanswered.error" v-bind="canRepeat ? { retry: repeat } : {}" />
        </div>
      </div>
      <p class="sr-only" role="status">{{ announcement }}</p>
      <div
        class="sticky bottom-[calc(4rem+env(safe-area-inset-bottom))] z-20 -mx-4 bg-page px-4 py-3 md:bottom-0"
      >
        <QuestionForm :busy="thinking" :left="status?.questionsLeftToday" @ask="ask" />
      </div>
      <div ref="end" class="scroll-mb-40"></div>
    </template>
  </div>
</template>

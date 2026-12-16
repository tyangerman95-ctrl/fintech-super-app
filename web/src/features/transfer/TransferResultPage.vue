<script setup lang="ts">
import { CircleCheck, CircleX, Clock } from '@lucide/vue'
import { useQueryClient } from '@tanstack/vue-query'
import { watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { refreshMoney } from '@/features/accounts/accounts'
import { dateAndTime } from '@/shared/dates/dates'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { useTransfer } from './transfer'

const { id } = defineProps<{ id: string }>()
const { t, locale } = useI18n()
const queries = useQueryClient()
const { data: transfer, error, refetch } = useTransfer(() => id)

const looks = {
  PROCESSING: { icon: Clock, color: 'text-sun' },
  COMPLETED: { icon: CircleCheck, color: 'text-success' },
  FAILED: { icon: CircleX, color: 'text-danger' },
}

watch(
  () => transfer.value?.status,
  (status, previous) => {
    if (previous === 'PROCESSING' && status !== undefined) {
      refreshMoney(queries)
    }
  },
)
</script>

<template>
  <div class="grid gap-6">
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <section
      v-if="transfer"
      class="grid max-w-lg justify-items-center gap-4 rounded-card bg-surface p-6 text-center sm:p-8"
    >
      <component
        :is="looks[transfer.status].icon"
        class="size-16"
        :class="looks[transfer.status].color"
        aria-hidden="true"
      />
      <div class="grid gap-2" role="status">
        <h1 class="text-2xl font-bold">{{ t(`transfer.results.${transfer.status}.title`) }}</h1>
        <p class="text-muted">{{ t(`transfer.results.${transfer.status}.text`) }}</p>
      </div>
      <MoneyText :amount="transfer.amount" :currency="transfer.currency" class="text-4xl font-bold" />
      <p>
        <span class="block font-medium">{{ transfer.recipientName }}</span>
        <span class="text-sm text-muted">{{ dateAndTime(transfer.createdAt, locale) }}</span>
      </p>
      <div class="mt-2 grid w-full gap-2 sm:grid-cols-2">
        <ButtonLink to="/">{{ t('notFound.home') }}</ButtonLink>
        <ButtonLink :to="{ name: 'transfer', query: { from: transfer.fromAccountId } }" variant="secondary">
          {{ t('transfer.again') }}
        </ButtonLink>
      </div>
    </section>
    <SkeletonBlock v-else-if="!error" class="h-80 max-w-lg" />
  </div>
</template>

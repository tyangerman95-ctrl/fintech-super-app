<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { useLatestLines } from './statement'
import StatementLines from './StatementLines.vue'
import StatementSkeleton from './StatementSkeleton.vue'

const { accountIds } = defineProps<{ accountIds: string[] }>()
const { t } = useI18n()
const latest = useLatestLines(() => accountIds)
</script>

<template>
  <section class="grid gap-4 rounded-card bg-surface p-5 sm:p-6">
    <h2 class="text-xl font-semibold">{{ t('statement.latest') }}</h2>
    <ErrorNote v-if="latest.error" :error="latest.error" :retry="latest.retry" />
    <StatementSkeleton v-else-if="latest.isPending" />
    <StatementLines v-else-if="latest.lines.length > 0" :lines="latest.lines" />
    <p v-else class="text-muted">{{ t('statement.empty') }}</p>
  </section>
</template>

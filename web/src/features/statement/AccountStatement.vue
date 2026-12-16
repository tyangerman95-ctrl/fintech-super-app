<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { useStatement } from './statement'
import StatementLines from './StatementLines.vue'
import StatementSkeleton from './StatementSkeleton.vue'

const { accountId } = defineProps<{ accountId: string }>()
const { t } = useI18n()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = useStatement(() => accountId)
const lines = computed(() => data.value?.pages.flatMap((page) => page.lines) ?? [])
</script>

<template>
  <section class="grid gap-4 rounded-card bg-surface p-5 sm:p-6">
    <h2 class="text-xl font-semibold">{{ t('statement.title') }}</h2>
    <StatementLines v-if="lines.length > 0" :lines="lines" />
    <p v-else-if="data" class="text-muted">{{ t('statement.empty') }}</p>
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <StatementSkeleton v-else-if="!data" />
    <BaseButton v-if="hasNextPage" variant="secondary" :loading="isFetchingNextPage" @click="fetchNextPage()">
      {{ t('statement.more') }}
    </BaseButton>
  </section>
</template>

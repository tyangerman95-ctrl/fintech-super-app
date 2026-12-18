<script setup lang="ts">
import { ChevronRight, MessageCircleQuestionMark } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { useAssistantStatus } from './assistant'

const { t } = useI18n()
const { data: status } = useAssistantStatus()
</script>

<template>
  <RouterLink
    v-if="status?.enabled"
    to="/assistant"
    class="flex items-center gap-4 rounded-card bg-surface p-5 hover:bg-brand-soft"
  >
    <span class="grid size-11 shrink-0 place-items-center rounded-full bg-brand-soft text-brand">
      <MessageCircleQuestionMark class="size-6" aria-hidden="true" />
    </span>
    <span class="grid grow gap-0.5">
      <span class="font-semibold">{{ t('assistant.cardTitle') }}</span>
      <span class="text-sm text-muted">{{ t('assistant.cardText') }}</span>
    </span>
    <ChevronRight class="size-5 shrink-0 text-muted" aria-hidden="true" />
  </RouterLink>
</template>

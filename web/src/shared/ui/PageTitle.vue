<script setup lang="ts">
import { ChevronLeft } from '@lucide/vue'
import { useTemplateRef } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, type RouteLocationRaw } from 'vue-router'

defineProps<{ title: string; back?: RouteLocationRaw | undefined }>()
const { t } = useI18n()
const heading = useTemplateRef('heading')

defineExpose({ focus: () => heading.value?.focus() })
</script>

<template>
  <header class="grid justify-items-start gap-1">
    <RouterLink
      v-if="back"
      :to="back"
      class="-ml-2 inline-flex min-h-11 items-center gap-1 rounded-control pr-3 pl-1 font-medium text-muted hover:text-ink"
    >
      <ChevronLeft class="size-5" aria-hidden="true" />
      {{ t('app.back') }}
    </RouterLink>
    <h1 ref="heading" tabindex="-1" class="text-3xl font-bold outline-none">{{ title }}</h1>
  </header>
</template>

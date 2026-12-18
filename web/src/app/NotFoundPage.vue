<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import EmptyState from '@/shared/ui/EmptyState.vue'

const { t } = useI18n()
</script>

<template>
  <EmptyState whole-page :title="t('notFound.title')" :text="t('notFound.text')">
    <RouterLink to="/" class="font-semibold text-brand underline underline-offset-4">
      {{ t('notFound.home') }}
    </RouterLink>
  </EmptyState>
</template>

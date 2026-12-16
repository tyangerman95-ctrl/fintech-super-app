<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { errorMessage } from '@/shared/api/errorMessage'
import BaseButton from './BaseButton.vue'

const { error, retry } = defineProps<{ error: unknown; retry?: () => unknown }>()
const { t } = useI18n()
const text = computed(() => errorMessage(error))
</script>

<template>
  <div class="grid justify-items-start gap-3 rounded-control bg-danger-soft p-4 text-danger" role="alert">
    <p>{{ text }}</p>
    <BaseButton v-if="retry" variant="secondary" @click="retry()">{{ t('app.retry') }}</BaseButton>
  </div>
</template>

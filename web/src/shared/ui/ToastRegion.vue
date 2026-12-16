<script setup lang="ts">
import { CircleAlert, CircleCheck, X } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import { dismissToast, toasts } from './toasts'

const { t } = useI18n()
</script>

<template>
  <div
    class="pointer-events-none fixed inset-x-4 bottom-[calc(5rem+env(safe-area-inset-bottom))] z-60 mx-auto grid max-w-md gap-2 md:bottom-6"
    role="status"
    aria-live="polite"
  >
    <div
      v-for="toast in toasts"
      :key="toast.id"
      class="pointer-events-auto flex items-center gap-3 rounded-control bg-ink py-2 pr-2 pl-4 text-page shadow-lg"
    >
      <CircleCheck v-if="toast.tone === 'success'" class="size-5 shrink-0" aria-hidden="true" />
      <CircleAlert v-else class="size-5 shrink-0" aria-hidden="true" />
      <p class="grow">{{ toast.text }}</p>
      <button
        type="button"
        class="grid size-11 shrink-0 place-items-center"
        :aria-label="t('app.close')"
        @click="dismissToast(toast.id)"
      >
        <X class="size-4" aria-hidden="true" />
      </button>
    </div>
  </div>
</template>

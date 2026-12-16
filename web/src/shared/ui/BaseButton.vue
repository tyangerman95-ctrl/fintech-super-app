<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'

const {
  variant = 'primary',
  loading = false,
  type = 'button',
} = defineProps<{
  variant?: 'primary' | 'secondary' | 'danger'
  type?: 'button' | 'submit'
  loading?: boolean
}>()

const variants = {
  primary: 'bg-brand text-on-brand hover:bg-brand-hover',
  secondary: 'bg-sunken text-ink hover:bg-line',
  danger: 'bg-danger-soft text-danger hover:brightness-95',
}
</script>

<template>
  <button
    :type="type"
    :disabled="loading"
    :aria-busy="loading"
    class="relative inline-flex min-h-12 items-center justify-center gap-2 rounded-control px-5 font-semibold transition-colors disabled:opacity-60"
    :class="variants[variant]"
  >
    <span class="inline-flex items-center gap-2" :class="{ invisible: loading }"><slot /></span>
    <LoaderCircle v-if="loading" class="absolute size-5 animate-spin" aria-hidden="true" />
  </button>
</template>

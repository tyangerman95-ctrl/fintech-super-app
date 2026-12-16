<script setup lang="ts">
import { LoaderCircle } from '@lucide/vue'
import { buttonBase, buttonVariants, type ButtonVariant } from './buttonStyles'

const {
  variant = 'primary',
  loading = false,
  type = 'button',
} = defineProps<{
  variant?: ButtonVariant
  type?: 'button' | 'submit'
  loading?: boolean
}>()
</script>

<template>
  <button
    :type="type"
    :disabled="loading"
    :aria-busy="loading"
    class="disabled:opacity-60"
    :class="[buttonBase, buttonVariants[variant]]"
  >
    <span class="inline-flex items-center gap-2" :class="{ invisible: loading }"><slot /></span>
    <LoaderCircle v-if="loading" class="absolute size-5 animate-spin" aria-hidden="true" />
  </button>
</template>

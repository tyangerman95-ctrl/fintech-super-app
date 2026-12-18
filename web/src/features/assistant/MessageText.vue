<script setup lang="ts">
import { computed } from 'vue'
import { amountsHidden, concealNumbers } from '@/shared/money/privacy'

const { text, mine = false } = defineProps<{ text: string; mine?: boolean }>()
const shown = computed(() => (amountsHidden.value ? concealNumbers(text) : text))
</script>

<template>
  <p
    class="w-fit max-w-[85%] rounded-card px-4 py-3 wrap-anywhere whitespace-pre-line"
    :class="mine ? 'ml-auto rounded-br-sm bg-brand-soft' : 'rounded-bl-sm bg-surface'"
  >
    {{ shown }}
  </p>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatMoney } from '@/shared/money/money'

const props = defineProps<{ amount: number; currency: string }>()
const { locale } = useI18n()
const text = computed(() => formatMoney(props, locale.value))
</script>

<template>
  <span class="whitespace-nowrap tabular-nums">{{ text }}</span>
</template>

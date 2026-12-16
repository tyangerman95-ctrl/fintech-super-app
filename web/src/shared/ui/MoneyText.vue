<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { currencySymbol, formatMoney } from '@/shared/money/money'
import { amountsHidden } from '@/shared/money/privacy'

const { amount, currency, signed, concealable } = defineProps<{
  amount: number
  currency: string
  signed?: boolean
  concealable?: boolean
}>()
const { t, locale } = useI18n()
const concealed = computed(() => concealable && amountsHidden.value)
const text = computed(
  () => (signed && amount > 0 ? '+' : '') + formatMoney({ amount, currency }, locale.value),
)
</script>

<template>
  <span class="whitespace-nowrap tabular-nums">
    <template v-if="concealed">
      <span aria-hidden="true">•••• {{ currencySymbol(currency) }}</span>
      <span class="sr-only">{{ t('money.hidden') }}</span>
    </template>
    <template v-else>{{ text }}</template>
  </span>
</template>

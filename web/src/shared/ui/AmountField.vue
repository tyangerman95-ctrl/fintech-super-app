<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { currencySymbol, fractionDigits, parseAmount, toDecimal } from '@/shared/money/money'
import FormField from './FormField.vue'

const { currency } = defineProps<{
  label: string
  currency: string
  hint?: string
  error?: string | undefined
}>()
const amount = defineModel<number | null>({ required: true })

const text = ref('')
const symbol = computed(() => currencySymbol(currency))

watch(
  amount,
  (value) => {
    if (
      value === null
        ? parseAmount(text.value, currency) !== null
        : value !== parseAmount(text.value, currency)
    ) {
      text.value =
        value === null
          ? ''
          : toDecimal(value, fractionDigits(currency)).replace(/\.0+$/, '').replace('.', ',')
    }
  },
  { immediate: true },
)

function read(): void {
  amount.value = parseAmount(text.value, currency)
}
</script>

<template>
  <FormField v-slot="{ control }" :label="label" :hint="hint" :error="error">
    <div class="relative">
      <input
        v-model="text"
        v-bind="control"
        type="text"
        inputmode="decimal"
        autocomplete="off"
        class="min-h-16 w-full rounded-control border border-line bg-surface pr-12 pl-4 text-3xl font-semibold aria-invalid:border-danger"
        @input="read"
      />
      <span class="absolute inset-y-0 right-4 flex items-center text-2xl text-muted" aria-hidden="true">
        {{ symbol }}
      </span>
    </div>
  </FormField>
</template>

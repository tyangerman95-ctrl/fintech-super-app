<script setup lang="ts">
import { computed, nextTick } from 'vue'
import { formatNational, readPhone } from '@/shared/phone/phone'
import FormField from './FormField.vue'

defineProps<{ label: string; hint?: string; error?: string | undefined; autocomplete?: string }>()
const phone = defineModel<string>({ required: true })
const text = computed(() => formatNational(phone.value))

const countDigits = (value: string) => value.replace(/\D/g, '').length

function positionAfter(digits: number, value: string): number {
  let position = 0
  for (let seen = 0; seen < digits && position < value.length; position++) {
    if (/\d/.test(value.charAt(position))) {
      seen++
    }
  }
  return position
}

async function read(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const caret = input.selectionStart ?? input.value.length
  const digitsAfterCaret = countDigits(input.value.slice(caret))
  phone.value = readPhone(input.value)
  await nextTick()
  input.value = text.value
  const position = positionAfter(countDigits(text.value) - digitsAfterCaret, text.value)
  input.setSelectionRange(position, position)
}
</script>

<template>
  <FormField v-slot="{ control }" :label="label" :hint="hint" :error="error">
    <div class="relative">
      <span class="absolute inset-y-0 left-4 flex items-center text-lg text-muted" aria-hidden="true"
        >+7</span
      >
      <input
        v-bind="control"
        :value="text"
        type="tel"
        inputmode="tel"
        :autocomplete="autocomplete ?? 'off'"
        class="min-h-14 w-full rounded-control border border-line bg-surface pr-4 pl-12 text-lg tabular-nums aria-invalid:border-danger"
        @input="read"
      />
    </div>
  </FormField>
</template>

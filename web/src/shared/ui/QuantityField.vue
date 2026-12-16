<script setup lang="ts">
import { Minus, Plus } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import FormField from './FormField.vue'

const { max } = defineProps<{ label: string; max: number }>()
const quantity = defineModel<number>({ required: true })
const { t } = useI18n()

const buttonStyle =
  'grid size-12 place-items-center rounded-control bg-sunken hover:bg-line disabled:opacity-40 disabled:hover:bg-sunken'

function choose(wanted: number): number {
  const allowed = Math.min(Math.max(wanted, 1), max)
  quantity.value = allowed
  return allowed
}

function read(event: Event): void {
  const input = event.target as HTMLInputElement
  input.value = String(choose(Number(input.value.replace(/\D/g, ''))))
}
</script>

<template>
  <FormField v-slot="{ control }" :label="label">
    <div class="flex items-center gap-2">
      <button
        type="button"
        :class="buttonStyle"
        :aria-label="t('quantity.less')"
        :disabled="quantity <= 1"
        @click="choose(quantity - 1)"
      >
        <Minus class="size-5" aria-hidden="true" />
      </button>
      <input
        v-bind="control"
        :value="quantity"
        type="text"
        inputmode="numeric"
        autocomplete="off"
        maxlength="4"
        class="min-h-12 w-20 rounded-control border border-line bg-surface text-center text-lg font-semibold tabular-nums"
        @change="read"
      />
      <button
        type="button"
        :class="buttonStyle"
        :aria-label="t('quantity.more')"
        :disabled="quantity >= max"
        @click="choose(quantity + 1)"
      >
        <Plus class="size-5" aria-hidden="true" />
      </button>
    </div>
  </FormField>
</template>

<script setup lang="ts">
import { CreditCard } from '@lucide/vue'
import { useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { CARDS, type Card } from './cards'

const selected = defineModel<Card>({ required: true })
const { t } = useI18n()
const name = useId()
</script>

<template>
  <fieldset :aria-describedby="`${name}-hint`">
    <legend class="font-semibold">{{ t('cards.title') }}</legend>
    <p :id="`${name}-hint`" class="mb-3 text-sm text-muted">{{ t('cards.hint') }}</p>
    <div class="grid gap-2">
      <label
        v-for="card in CARDS"
        :key="card"
        class="flex min-h-14 items-center gap-3 rounded-control border border-line px-4 py-2 has-checked:border-brand has-checked:bg-brand-soft has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-brand"
      >
        <input v-model="selected" type="radio" :name="name" :value="card" class="sr-only" />
        <CreditCard class="size-6 shrink-0 text-brand" aria-hidden="true" />
        <span class="grid">
          <span class="font-medium">{{ t(`cards.${card}.name`) }}</span>
          <span class="text-sm text-muted">{{ t(`cards.${card}.text`) }}</span>
        </span>
      </label>
    </div>
  </fieldset>
</template>

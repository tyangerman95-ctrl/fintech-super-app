<script setup lang="ts">
import { useId } from 'vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import { useAccountNames, type Account } from './accounts'

defineProps<{ legend: string; accounts: readonly Account[] }>()
const selected = defineModel<string>({ required: true })
const name = useId()
const { accountName, accountNumber } = useAccountNames()
</script>

<template>
  <fieldset>
    <legend class="mb-1.5 text-sm font-medium">{{ legend }}</legend>
    <div class="grid gap-2">
      <label
        v-for="account in accounts"
        :key="account.id"
        class="flex min-h-14 items-center justify-between gap-3 rounded-control border border-line px-4 py-2 has-checked:border-brand has-checked:bg-brand-soft has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-brand"
      >
        <input v-model="selected" type="radio" :name="name" :value="account.id" class="sr-only" />
        <span class="grid">
          <span class="font-medium">{{ accountName(account) }}</span>
          <span class="text-sm text-muted tabular-nums">{{ accountNumber(account) }}</span>
        </span>
        <MoneyText
          :amount="account.availableBalance"
          :currency="account.currency"
          concealable
          class="font-semibold"
        />
      </label>
    </div>
  </fieldset>
</template>

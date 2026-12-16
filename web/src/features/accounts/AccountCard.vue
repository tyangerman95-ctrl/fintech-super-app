<script setup lang="ts">
import MoneyText from '@/shared/ui/MoneyText.vue'
import ShanyrakMark from '@/shared/ui/ShanyrakMark.vue'
import { useAccountNames, type Account } from './accounts'
import ReservedAmount from './ReservedAmount.vue'

defineProps<{ account: Account }>()
const { accountName, accountNumber } = useAccountNames()
</script>

<template>
  <div class="relative isolate grid min-h-40 content-between gap-6 overflow-hidden rounded-card bg-panel p-5">
    <ShanyrakMark class="absolute -right-10 -bottom-20 -z-10 size-48 text-on-panel-muted opacity-20" />
    <p class="flex items-baseline justify-between gap-3 text-on-panel-muted">
      <span>{{ accountName(account) }}</span>
      <span class="text-sm tabular-nums">{{ accountNumber(account) }}</span>
    </p>
    <div>
      <MoneyText
        :amount="account.availableBalance"
        :currency="account.currency"
        concealable
        class="text-3xl font-bold text-on-panel"
      />
      <ReservedAmount :account="account" class="text-on-panel-muted" />
    </div>
  </div>
</template>

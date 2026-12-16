<script setup lang="ts">
import { ArrowDownLeft, ArrowUpRight, Plus, ShoppingBag, Store } from '@lucide/vue'
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { groupByDay, timeOfDay } from '@/shared/dates/dates'
import MoneyText from '@/shared/ui/MoneyText.vue'
import { signedAmount, type StatementLine } from './statement'

const { lines } = defineProps<{ lines: StatementLine[] }>()
const { t, locale } = useI18n()
const days = computed(() => groupByDay(lines, ({ postedAt }) => postedAt, locale.value))

const icons = {
  TRANSFER_OUT: ArrowUpRight,
  TRANSFER_IN: ArrowDownLeft,
  TOP_UP: Plus,
  PAYMENT: ShoppingBag,
  INCOMING_PAYMENT: Store,
} satisfies Record<StatementLine['type'], unknown>
</script>

<template>
  <div class="grid gap-5">
    <section v-for="day in days" :key="day.title">
      <h3 class="mb-1 text-sm font-medium text-muted">{{ day.title }}</h3>
      <ul>
        <li v-for="line in day.items" :key="line.entryId" class="flex min-h-16 items-center gap-3">
          <span
            class="grid size-11 shrink-0 place-items-center rounded-full"
            :class="line.direction === 'CREDIT' ? 'bg-brand-soft text-brand' : 'bg-sunken text-muted'"
          >
            <component :is="icons[line.type]" class="size-5" aria-hidden="true" />
          </span>
          <span class="grid min-w-0 grow">
            <span class="truncate font-medium">{{
              line.counterpartyName ?? t(`statement.types.${line.type}`)
            }}</span>
            <span class="text-sm text-muted">
              <template v-if="line.counterpartyName">{{ t(`statement.types.${line.type}`) }}, </template>
              {{ timeOfDay(line.postedAt, locale) }}
            </span>
          </span>
          <MoneyText
            :amount="signedAmount(line)"
            :currency="line.currency"
            signed
            concealable
            class="font-semibold"
            :class="{ 'text-success': line.direction === 'CREDIT' }"
          />
        </li>
      </ul>
    </section>
  </div>
</template>

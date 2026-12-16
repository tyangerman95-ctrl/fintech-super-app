<script setup lang="ts">
import { ArrowDownLeft, ArrowUpRight, Bell, CircleX, ShoppingBag, Store, Undo2 } from '@lucide/vue'
import { computed, type Component } from 'vue'
import { useI18n } from 'vue-i18n'
import { groupByDay, timeOfDay } from '@/shared/dates/dates'
import { amountsHidden, concealAmounts } from '@/shared/money/privacy'
import type { Notification } from './notifications'
import { useDeliveryText } from './useDeliveryText'

const { items } = defineProps<{ items: Notification[] }>()
const { locale } = useI18n()
const deliveryText = useDeliveryText()
const days = computed(() => groupByDay(items, ({ requestedAt }) => requestedAt, locale.value))

type Look = { icon: Component; tone: string }

const NEUTRAL = 'bg-sunken text-muted'
const GOOD = 'bg-brand-soft text-brand'
const BAD = 'bg-danger-soft text-danger'

const looks: Record<string, Look> = {
  'bank.transfer.sent': { icon: ArrowUpRight, tone: NEUTRAL },
  'bank.transfer.received': { icon: ArrowDownLeft, tone: GOOD },
  'bank.transfer.failed': { icon: CircleX, tone: BAD },
  'marketplace.order.paid': { icon: ShoppingBag, tone: NEUTRAL },
  'marketplace.order.failed': { icon: CircleX, tone: BAD },
  'marketplace.order.refunded': { icon: Undo2, tone: GOOD },
  'marketplace.order.received': { icon: Store, tone: GOOD },
  'marketplace.order.cancelled': { icon: CircleX, tone: BAD },
  'marketplace.payout.sent': { icon: ArrowDownLeft, tone: GOOD },
}

function lookOf({ template }: Notification): Look {
  return looks[template] ?? { icon: Bell, tone: NEUTRAL }
}

function details({ requestedAt, deliveries }: Notification): string {
  return [timeOfDay(requestedAt, locale.value), ...deliveries.map(deliveryText)].join(' · ')
}
</script>

<template>
  <div class="grid gap-6">
    <section v-for="day in days" :key="day.title">
      <h2 class="mb-1 text-sm font-medium text-muted">{{ day.title }}</h2>
      <ul class="divide-y divide-line">
        <li v-for="item in day.items" :key="item.id" class="flex gap-3 py-4">
          <span class="grid size-11 shrink-0 place-items-center rounded-full" :class="lookOf(item).tone">
            <component :is="lookOf(item).icon" class="size-5" aria-hidden="true" />
          </span>
          <div class="grid min-w-0 gap-0.5">
            <h3 class="font-semibold">{{ item.title }}</h3>
            <p class="wrap-anywhere">{{ amountsHidden ? concealAmounts(item.body) : item.body }}</p>
            <p class="text-sm text-muted">{{ details(item) }}</p>
          </div>
        </li>
      </ul>
    </section>
  </div>
</template>

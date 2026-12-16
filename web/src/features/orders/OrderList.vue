<script setup lang="ts">
import { CircleCheck, CircleX, Clock, ShoppingBag, Undo2 } from '@lucide/vue'
import { computed, type Component } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { groupByDay, timeOfDay } from '@/shared/dates/dates'
import MoneyText from '@/shared/ui/MoneyText.vue'
import type { Order, OrderStatus } from './orders'

const { orders, side } = defineProps<{ orders: Order[]; side: 'buyer' | 'seller' }>()
const { t, locale } = useI18n()
const days = computed(() => groupByDay(orders, ({ createdAt }) => createdAt, locale.value))

const NEUTRAL = 'bg-sunken text-muted'
const GOOD = 'bg-brand-soft text-brand'
const BAD = 'bg-danger-soft text-danger'

const looks: Record<OrderStatus, { icon: Component; tone: string }> = {
  PROCESSING: { icon: Clock, tone: NEUTRAL },
  PAID: { icon: ShoppingBag, tone: GOOD },
  REFUNDING: { icon: Undo2, tone: NEUTRAL },
  REFUNDED: { icon: Undo2, tone: NEUTRAL },
  PAYING_OUT: { icon: Clock, tone: NEUTRAL },
  COMPLETED: { icon: CircleCheck, tone: GOOD },
  FAILED: { icon: CircleX, tone: BAD },
}

function withoutMoney({ status }: Order): boolean {
  return status === 'FAILED' || status === 'REFUNDED'
}
</script>

<template>
  <div class="grid gap-5">
    <section v-for="day in days" :key="day.title">
      <h2 class="mb-1 text-sm font-medium text-muted">{{ day.title }}</h2>
      <ul>
        <li v-for="order in day.items" :key="order.id">
          <component
            :is="side === 'buyer' ? RouterLink : 'div'"
            v-bind="side === 'buyer' ? { to: { name: 'order', params: { id: order.id } } } : {}"
            class="-mx-2 flex min-h-18 items-center gap-3 rounded-control px-2 py-2"
            :class="{ 'hover:bg-sunken': side === 'buyer' }"
          >
            <span
              class="grid size-11 shrink-0 place-items-center rounded-full"
              :class="looks[order.status].tone"
            >
              <component :is="looks[order.status].icon" class="size-5" aria-hidden="true" />
            </span>
            <span class="grid min-w-0 grow">
              <span class="truncate font-medium">{{ order.productTitle }}</span>
              <span class="text-sm">{{ t(`orders.statuses.${side}.${order.status}`) }}</span>
              <span class="text-sm text-muted">
                {{ t('quantity.pieces', { count: order.quantity }) }},
                {{ timeOfDay(order.createdAt, locale) }}
              </span>
            </span>
            <MoneyText
              :amount="order.amount"
              :currency="order.currency"
              concealable
              class="font-semibold"
              :class="{ 'text-muted line-through': withoutMoney(order) }"
            />
          </component>
        </li>
      </ul>
    </section>
  </div>
</template>

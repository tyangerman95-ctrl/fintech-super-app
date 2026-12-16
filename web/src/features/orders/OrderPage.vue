<script setup lang="ts">
import { CircleCheck, CircleX, Clock, Undo2 } from '@lucide/vue'
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { ref, watch, type Component } from 'vue'
import { useI18n } from 'vue-i18n'
import { rereadProducts } from '@/features/market/products'
import { dateAndTime } from '@/shared/dates/dates'
import BaseButton from '@/shared/ui/BaseButton.vue'
import BaseDialog from '@/shared/ui/BaseDialog.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { confirmReceipt, orderQuery, refundOrder, useOrder, type OrderStatus } from './orders'

const actions = { receipt: confirmReceipt, refund: refundOrder }
type Action = keyof typeof actions

const { id } = defineProps<{ id: string }>()
const { t, locale } = useI18n()
const queries = useQueryClient()
const { data: order, error, refetch } = useOrder(() => id)
const action = ref<Action>('receipt')
const asking = ref(false)

const looks: Record<OrderStatus, { icon: Component; color: string }> = {
  PROCESSING: { icon: Clock, color: 'text-sun' },
  PAID: { icon: CircleCheck, color: 'text-success' },
  REFUNDING: { icon: Clock, color: 'text-sun' },
  REFUNDED: { icon: Undo2, color: 'text-success' },
  PAYING_OUT: { icon: CircleCheck, color: 'text-success' },
  COMPLETED: { icon: CircleCheck, color: 'text-success' },
  FAILED: { icon: CircleX, color: 'text-danger' },
}

const {
  mutate,
  error: actionError,
  isPending,
  reset,
} = useMutation({
  mutationFn: (chosen: Action) => actions[chosen](id),
  onSuccess: (changed) => queries.setQueryData(orderQuery(changed.id).queryKey, changed),
  onError: () => refetch(),
})

watch(
  () => order.value?.status,
  (status, previous) => {
    if (previous !== undefined) {
      void queries.invalidateQueries({ queryKey: ['orders'] })
      rereadProducts(queries)
    }
    if (status !== 'PAID') {
      asking.value = false
    }
  },
)

function ask(chosen: Action): void {
  reset()
  action.value = chosen
  asking.value = true
}
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-end justify-between gap-3">
      <PageTitle :title="t('pages.order')" back="/market/orders" />
      <HideAmounts />
    </div>
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <section v-if="order" class="grid max-w-lg gap-6 rounded-card bg-surface p-6 sm:p-8">
      <div class="grid justify-items-center gap-4 text-center">
        <component
          :is="looks[order.status].icon"
          class="size-16"
          :class="looks[order.status].color"
          aria-hidden="true"
        />
        <div class="grid gap-2" role="status">
          <h2 class="text-2xl font-bold">{{ t(`order.results.${order.status}.title`) }}</h2>
          <p class="text-muted">{{ t(`order.results.${order.status}.text`) }}</p>
        </div>
        <MoneyText :amount="order.amount" :currency="order.currency" concealable class="text-4xl font-bold" />
        <p>
          <span class="block font-medium wrap-anywhere">{{ order.productTitle }}</span>
          <span class="text-sm text-muted">
            {{ t('quantity.pieces', { count: order.quantity }) }}, {{ dateAndTime(order.createdAt, locale) }}
          </span>
        </p>
      </div>
      <div v-if="order.status === 'PAID'" class="grid gap-2">
        <BaseButton @click="ask('receipt')">{{ t('order.receipt.start') }}</BaseButton>
        <BaseButton variant="danger" @click="ask('refund')">{{ t('order.refund.start') }}</BaseButton>
      </div>
      <ButtonLink
        v-else-if="order.status === 'FAILED'"
        :to="{ name: 'checkout', params: { id: order.productId }, query: { quantity: order.quantity } }"
      >
        {{ t('order.payAgain') }}
      </ButtonLink>
      <ButtonLink v-else to="/market" variant="secondary">{{ t('orders.toCatalog') }}</ButtonLink>
    </section>
    <SkeletonBlock v-else-if="!error" class="h-96 max-w-lg" />
    <BaseDialog
      :open="asking"
      :title="t(`order.${action}.title`)"
      :description="t(`order.${action}.text`)"
      @close="asking = false"
    >
      <ErrorNote v-if="actionError" :error="actionError" />
      <template #actions>
        <BaseButton
          :variant="action === 'refund' ? 'danger' : 'primary'"
          :loading="isPending"
          @click="mutate(action)"
        >
          {{ t(actionError ? 'app.retry' : `order.${action}.confirm`) }}
        </BaseButton>
      </template>
    </BaseDialog>
  </div>
</template>

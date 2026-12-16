<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { rereadProducts, useProduct, wantedQuantity } from '@/features/market/products'
import { formatMoney } from '@/shared/money/money'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import CardChoice from './CardChoice.vue'
import type { Card } from './cards'
import { orderQuery, placeOrder } from './orders'

const { id } = defineProps<{ id: string }>()
const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const queries = useQueryClient()
const { data: product, error: productError, refetch } = useProduct(() => id)

const card = ref<Card>('tok_success')
const quantity = ref(1)
const total = computed(() => (product.value?.price ?? 0) * quantity.value)

watch(
  [() => route.query.quantity, () => product.value?.id],
  () => {
    if (product.value) {
      quantity.value = wantedQuantity(route.query.quantity, product.value)
    }
  },
  { immediate: true },
)

const { mutate, error, isPending, reset } = useMutation({
  mutationFn: placeOrder,
  onSuccess: (order) => {
    queries.setQueryData(orderQuery(order.id).queryKey, order)
    void queries.invalidateQueries({ queryKey: ['orders'] })
  },
  onSettled: () => rereadProducts(queries),
})

watch(card, () => reset())

function pay(): void {
  mutate(
    { productId: id, quantity: quantity.value, cardToken: card.value },
    { onSuccess: (order) => void router.replace({ name: 'order', params: { id: order.id } }) },
  )
}
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.checkout')" :back="{ name: 'product', params: { id } }" />
    <ErrorNote v-if="productError" :error="productError" :retry="refetch" />
    <form
      v-if="product"
      class="grid max-w-lg gap-6 rounded-card bg-surface p-5 sm:p-6"
      novalidate
      @submit.prevent="pay"
    >
      <div class="grid gap-1">
        <MoneyText :amount="total" :currency="product.currency" class="text-4xl font-bold" />
        <p class="font-medium wrap-anywhere">{{ product.title }}</p>
        <p class="wrap-anywhere text-muted">
          {{ product.shopName }}, {{ t('quantity.pieces', { count: quantity }) }}
        </p>
      </div>
      <CardChoice v-model="card" />
      <ErrorNote v-if="error" :error="error" />
      <BaseButton type="submit" :loading="isPending">
        {{
          error
            ? t('app.retry')
            : t('checkout.pay', {
                amount: formatMoney({ amount: total, currency: product.currency }, locale),
              })
        }}
      </BaseButton>
    </form>
    <SkeletonBlock v-else-if="!productError" class="h-96 max-w-lg" />
  </div>
</template>

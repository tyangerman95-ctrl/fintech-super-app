<script setup lang="ts">
import { Store } from '@lucide/vue'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useShop } from '@/features/shop/shop'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import QuantityField from '@/shared/ui/QuantityField.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { mostToBuy, useProduct } from './products'
import StockNote from './StockNote.vue'

const { id } = defineProps<{ id: string }>()
const { t } = useI18n()
const { data: product, error, refetch } = useProduct(() => id)
const { data: shop } = useShop()
const own = computed(() => product.value !== undefined && product.value.sellerId === shop.value?.id)
const quantity = ref(1)
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="product?.title ?? t('pages.product')" back="/market" class="wrap-anywhere" />
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <section v-if="product" class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6">
      <div class="grid gap-1">
        <MoneyText :amount="product.price" :currency="product.currency" class="text-4xl font-bold" />
        <StockNote :stock="product.stock" />
      </div>
      <p class="flex items-center gap-2 font-medium">
        <Store class="size-5 shrink-0 text-brand" aria-hidden="true" />
        <span class="wrap-anywhere">{{ product.shopName }}</span>
      </p>
      <p v-if="product.description" class="wrap-anywhere whitespace-pre-line">{{ product.description }}</p>
      <template v-if="own">
        <p class="text-muted">{{ t('product.own') }}</p>
        <ButtonLink to="/shop" variant="secondary">{{ t('pages.shop') }}</ButtonLink>
      </template>
      <template v-else-if="product.stock > 0">
        <QuantityField v-model="quantity" :label="t('quantity.label')" :max="mostToBuy(product)" />
        <ButtonLink :to="{ name: 'checkout', params: { id }, query: { quantity } }">
          {{ t('product.buy') }}
        </ButtonLink>
      </template>
    </section>
    <SkeletonBlock v-else-if="!error" class="h-72 max-w-lg" />
  </div>
</template>

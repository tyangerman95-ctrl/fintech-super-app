<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import StockNote from '@/features/market/StockNote.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import ListSkeleton from '@/shared/ui/ListSkeleton.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import { useShopProducts } from './shop'

const { t } = useI18n()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = useShopProducts()
const products = computed(() => data.value?.pages.flatMap((page) => page.products) ?? [])
</script>

<template>
  <section class="grid gap-4 rounded-card bg-surface p-5 sm:p-6">
    <h2 class="text-xl font-semibold">{{ t('shop.products') }}</h2>
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <ul v-if="products.length > 0" class="divide-y divide-line">
      <li v-for="product in products" :key="product.id">
        <RouterLink
          :to="{ name: 'product', params: { id: product.id } }"
          class="-mx-2 flex min-h-16 items-center justify-between gap-3 rounded-control px-2 py-2 hover:bg-sunken"
        >
          <span class="grid min-w-0">
            <span class="truncate font-medium">{{ product.title }}</span>
            <StockNote :stock="product.stock" class="text-sm" />
          </span>
          <MoneyText :amount="product.price" :currency="product.currency" class="font-semibold" />
        </RouterLink>
      </li>
    </ul>
    <p v-else-if="data" class="text-muted">{{ t('shop.noProducts') }}</p>
    <ListSkeleton v-else-if="!error" />
    <BaseButton v-if="hasNextPage" variant="secondary" :loading="isFetchingNextPage" @click="fetchNextPage()">
      {{ t('app.more') }}
    </BaseButton>
  </section>
</template>

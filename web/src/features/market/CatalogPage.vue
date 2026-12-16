<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import BaseButton from '@/shared/ui/BaseButton.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import MarketTabs from './MarketTabs.vue'
import { useCatalog } from './products'
import StockNote from './StockNote.vue'

const { t } = useI18n()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = useCatalog()
const products = computed(() => data.value?.pages.flatMap((page) => page.products) ?? [])
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.market')" />
    <MarketTabs />
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <EmptyState v-if="data && products.length === 0" :title="t('market.empty')" />
    <template v-else-if="data">
      <ul class="grid grid-cols-2 gap-3 sm:grid-cols-3">
        <li v-for="product in products" :key="product.id">
          <RouterLink
            :to="{ name: 'product', params: { id: product.id } }"
            class="flex h-full min-h-44 flex-col rounded-card bg-surface p-4 hover:ring-1 hover:ring-brand"
          >
            <h2 class="line-clamp-3 font-semibold wrap-anywhere">{{ product.title }}</h2>
            <p class="truncate text-sm text-muted">{{ product.shopName }}</p>
            <p class="mt-auto grid pt-4">
              <MoneyText
                :amount="product.price"
                :currency="product.currency"
                class="text-lg font-bold wrap-anywhere whitespace-normal! sm:text-xl"
              />
              <StockNote :stock="product.stock" class="text-sm" />
            </p>
          </RouterLink>
        </li>
      </ul>
      <BaseButton
        v-if="hasNextPage"
        variant="secondary"
        :loading="isFetchingNextPage"
        @click="fetchNextPage()"
      >
        {{ t('app.more') }}
      </BaseButton>
    </template>
    <div v-else-if="!error" class="grid grid-cols-2 gap-3 sm:grid-cols-3" role="status">
      <span class="sr-only">{{ t('app.loading') }}</span>
      <SkeletonBlock v-for="card in 6" :key="card" class="h-44" />
    </div>
  </div>
</template>

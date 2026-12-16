<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import MarketTabs from '@/features/market/MarketTabs.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import PagedOrders from './PagedOrders.vue'
import { useMyOrders } from './orders'

const { t } = useI18n()
const found = useMyOrders()
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-center justify-between gap-3">
      <PageTitle :title="t('pages.orders')" />
      <HideAmounts />
    </div>
    <MarketTabs />
    <PagedOrders :found="found" side="buyer">
      <EmptyState :title="t('orders.emptyTitle')" :text="t('orders.emptyText')">
        <ButtonLink to="/market">{{ t('orders.toCatalog') }}</ButtonLink>
      </EmptyState>
    </PagedOrders>
  </div>
</template>

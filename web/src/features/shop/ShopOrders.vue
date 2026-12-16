<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useShopOrders } from '@/features/orders/orders'
import PagedOrders from '@/features/orders/PagedOrders.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'

const { t } = useI18n()
const found = useShopOrders()
</script>

<template>
  <PagedOrders :found="found" side="seller">
    <EmptyState :title="t('orders.emptyTitle')" :text="t('shop.noOrders')" />
  </PagedOrders>
</template>

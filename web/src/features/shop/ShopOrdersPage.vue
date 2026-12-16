<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import ShopGate from './ShopGate.vue'
import ShopOrders from './ShopOrders.vue'

const { t } = useI18n()
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-end justify-between gap-3">
      <PageTitle :title="t('pages.shopOrders')" back="/shop" />
      <HideAmounts />
    </div>
    <ShopGate><ShopOrders /></ShopGate>
  </div>
</template>

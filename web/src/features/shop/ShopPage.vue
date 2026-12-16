<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useAccountNames } from '@/features/accounts/accounts'
import MarketTabs from '@/features/market/MarketTabs.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import ShanyrakMark from '@/shared/ui/ShanyrakMark.vue'
import ShopGate from './ShopGate.vue'
import ShopProducts from './ShopProducts.vue'

const { t } = useI18n()
const { accountName, accountNumber } = useAccountNames()
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.shop')" />
    <MarketTabs />
    <ShopGate v-slot="{ shop }">
      <section class="relative isolate grid gap-6 overflow-hidden rounded-card bg-panel p-5">
        <ShanyrakMark class="absolute -right-10 -bottom-20 -z-10 size-48 text-on-panel-muted opacity-20" />
        <h2 class="text-3xl font-bold wrap-anywhere text-on-panel">{{ shop.shopName }}</h2>
        <p class="text-on-panel-muted">
          {{ t('shop.payouts') }}
          <span class="block font-medium text-on-panel">
            {{ accountName(shop) }} {{ accountNumber({ id: shop.payoutAccountId }) }}
          </span>
        </p>
      </section>
      <div class="grid gap-3 sm:grid-cols-2">
        <ButtonLink to="/shop/products/new">{{ t('shop.addProduct') }}</ButtonLink>
        <ButtonLink to="/shop/orders" variant="secondary">{{ t('pages.shopOrders') }}</ButtonLink>
      </div>
      <ShopProducts />
    </ShopGate>
  </div>
</template>

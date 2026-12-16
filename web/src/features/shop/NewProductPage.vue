<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import PageTitle from '@/shared/ui/PageTitle.vue'
import NewProductForm from './NewProductForm.vue'
import ShopGate from './ShopGate.vue'

const { t } = useI18n()
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.newProduct')" back="/shop" />
    <ShopGate v-slot="{ shop }"><NewProductForm :currency="shop.currency" /></ShopGate>
  </div>
</template>

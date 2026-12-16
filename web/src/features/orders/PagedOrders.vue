<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import ListSkeleton from '@/shared/ui/ListSkeleton.vue'
import OrderList from './OrderList.vue'
import type { useMyOrders } from './orders'

const { found } = defineProps<{ found: ReturnType<typeof useMyOrders>; side: 'buyer' | 'seller' }>()
const { t } = useI18n()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = found
const orders = computed(() => data.value?.pages.flatMap((page) => page.orders) ?? [])
</script>

<template>
  <ErrorNote v-if="error" :error="error" :retry="refetch" />
  <slot v-if="data && orders.length === 0"></slot>
  <section v-else-if="data || !error" class="grid gap-4 rounded-card bg-surface p-5 sm:p-6">
    <OrderList v-if="data" :orders="orders" :side="side" />
    <ListSkeleton v-else />
    <BaseButton v-if="hasNextPage" variant="secondary" :loading="isFetchingNextPage" @click="fetchNextPage()">
      {{ t('app.more') }}
    </BaseButton>
  </section>
</template>

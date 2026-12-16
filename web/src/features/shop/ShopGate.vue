<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { useShop, type Shop } from './shop'

defineSlots<{ default(props: { shop: Shop }): unknown }>()
const { t } = useI18n()
const { data: shop, error, refetch } = useShop()
</script>

<template>
  <slot v-if="shop" :shop="shop"></slot>
  <EmptyState v-else-if="shop === null" :title="t('shop.inviteTitle')" :text="t('shop.inviteText')">
    <ButtonLink to="/shop/open">{{ t('shop.open') }}</ButtonLink>
  </EmptyState>
  <ErrorNote v-else-if="error" :error="error" :retry="refetch" />
  <SkeletonBlock v-else class="h-40" />
</template>

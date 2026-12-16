<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'

const { t } = useI18n()
const tabs = [
  { to: '/market', title: 'market.catalog' },
  { to: '/market/orders', title: 'pages.orders' },
  { to: '/shop', title: 'pages.shop' },
] as const
</script>

<template>
  <nav :aria-label="t('market.sections')">
    <ul class="flex gap-1 rounded-control bg-sunken p-1">
      <li v-for="tab in tabs" :key="tab.to" class="flex-auto">
        <RouterLink
          :to="tab.to"
          class="flex min-h-11 items-center justify-center rounded-[0.625rem] px-2 text-center text-sm font-medium text-muted hover:text-ink aria-[current=page]:bg-surface aria-[current=page]:text-ink sm:text-base"
        >
          {{ t(tab.title) }}
        </RouterLink>
      </li>
    </ul>
  </nav>
</template>

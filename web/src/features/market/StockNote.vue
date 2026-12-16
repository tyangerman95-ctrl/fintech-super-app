<script setup lang="ts">
import { useI18n } from 'vue-i18n'

defineProps<{ stock: number }>()
const { t } = useI18n()
</script>

<template>
  <span :class="stock === 0 ? 'text-danger' : 'text-muted'">
    {{ stock === 0 ? t('product.soldOut') : t('product.inStock', { count: stock }) }}
  </span>
</template>

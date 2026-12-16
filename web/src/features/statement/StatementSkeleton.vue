<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'

const { t } = useI18n()
</script>

<template>
  <div class="grid gap-4" role="status">
    <span class="sr-only">{{ t('app.loading') }}</span>
    <SkeletonBlock v-for="line in 3" :key="line" class="h-12" />
  </div>
</template>

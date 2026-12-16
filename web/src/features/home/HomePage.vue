<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useUser } from '@/features/session/session'

const { t } = useI18n()
const user = useUser()
</script>

<template>
  <h1 class="text-3xl font-bold">{{ t('home.greeting', { name: user?.username ?? '' }) }}</h1>
</template>

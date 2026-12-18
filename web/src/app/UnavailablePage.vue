<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import BaseButton from '@/shared/ui/BaseButton.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const checking = ref(false)

async function retry(): Promise<void> {
  checking.value = true
  const { from } = route.query
  await router.push(typeof from === 'string' ? from : '/')
  checking.value = false
}
</script>

<template>
  <main class="mx-auto grid min-h-dvh max-w-xl content-center p-4">
    <EmptyState whole-page :title="t('unavailable.title')" :text="t('unavailable.text')">
      <BaseButton :loading="checking" @click="retry">{{ t('app.retry') }}</BaseButton>
    </EmptyState>
  </main>
</template>

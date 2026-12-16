<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import MoneyText from '@/shared/ui/MoneyText.vue'
import type { Account } from './accounts'

const { account } = defineProps<{ account: Account }>()
const { t } = useI18n()
const reserved = computed(() => account.balance - account.availableBalance)
</script>

<template>
  <p v-if="reserved > 0" class="text-sm">
    {{ t('accounts.reserved') }}
    <MoneyText :amount="reserved" :currency="account.currency" concealable />
  </p>
</template>

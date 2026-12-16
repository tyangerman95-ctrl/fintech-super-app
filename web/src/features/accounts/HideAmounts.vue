<script setup lang="ts">
import { Eye, EyeOff } from '@lucide/vue'
import { useI18n } from 'vue-i18n'
import { amountsHidden, toggleAmounts } from '@/shared/money/privacy'

const { t } = useI18n()
</script>

<template>
  <button
    type="button"
    class="grid size-11 shrink-0 place-items-center rounded-control text-muted hover:bg-sunken hover:text-ink"
    :aria-label="t('money.hide')"
    :aria-pressed="amountsHidden"
    :title="t(amountsHidden ? 'money.show' : 'money.hide')"
    @click="toggleAmounts"
  >
    <component :is="amountsHidden ? EyeOff : Eye" class="size-6" aria-hidden="true" />
  </button>
</template>

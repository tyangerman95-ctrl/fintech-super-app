<script setup lang="ts">
import { Plus } from '@lucide/vue'
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import BaseButton from '@/shared/ui/BaseButton.vue'
import BaseDialog from '@/shared/ui/BaseDialog.vue'
import ChoiceGroup from '@/shared/ui/ChoiceGroup.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { showToast } from '@/shared/ui/toasts'
import { CURRENCIES, openAccount, refreshMoney, type Currency } from './accounts'

defineOptions({ inheritAttrs: false })
defineProps<{ variant: 'primary' | 'quiet' }>()
const { t } = useI18n()
const queries = useQueryClient()
const asking = ref(false)
const currency = ref<Currency>('KZT')
const currencies = CURRENCIES.map((value) => ({ value, label: value }))

const { mutate, error, isPending, reset } = useMutation({
  mutationFn: openAccount,
  onSuccess: () => {
    asking.value = false
    showToast('success', t('accounts.opened'))
    refreshMoney(queries)
  },
})

function ask(): void {
  reset()
  asking.value = true
}
</script>

<template>
  <BaseButton v-bind="$attrs" :variant="variant" @click="ask">
    <Plus class="size-5" aria-hidden="true" />
    {{ t('accounts.open') }}
  </BaseButton>
  <BaseDialog
    :open="asking"
    :title="t('accounts.openTitle')"
    :description="t('accounts.openText')"
    @close="asking = false"
  >
    <ChoiceGroup v-model="currency" :legend="t('accounts.currency')" :options="currencies" />
    <ErrorNote v-if="error" :error="error" />
    <template #actions>
      <BaseButton :loading="isPending" @click="mutate(currency)">{{ t('accounts.open') }}</BaseButton>
    </template>
  </BaseDialog>
</template>

<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { refreshMoney, useAccount, useAccountNames } from '@/features/accounts/accounts'
import { formatMoney } from '@/shared/money/money'
import { useAmountCheck } from '@/shared/money/useAmountCheck'
import AmountField from '@/shared/ui/AmountField.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { focusFirstError } from '@/shared/ui/focusFirstError'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { showToast } from '@/shared/ui/toasts'
import { topUp } from './topUp'

const QUICK_AMOUNTS = [500_000, 1_000_000, 5_000_000]

const { id } = defineProps<{ id: string }>()
const { t, locale } = useI18n()
const router = useRouter()
const queries = useQueryClient()
const { accountName, accountNumber } = useAccountNames()
const { account, missing, error: accountError, refetch } = useAccount(() => id)
const checkAmount = useAmountCheck()

const amount = ref<number | null>(null)
const checked = ref(false)
const amountError = computed(() =>
  checked.value && account.value ? checkAmount(amount.value, account.value.currency) : undefined,
)
const { mutate, error, isPending } = useMutation({
  mutationFn: topUp,
  onSuccess: (done) => showToast('success', t('topUp.done', { amount: formatMoney(done, locale.value) })),
  onSettled: () => refreshMoney(queries),
})

function submit(event: Event): void {
  checked.value = true
  if (amountError.value !== undefined || amount.value === null) {
    void focusFirstError(event)
    return
  }
  mutate(
    { accountId: id, amount: amount.value },
    { onSuccess: () => void router.replace({ name: 'account', params: { id } }) },
  )
}
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.topUp')" :back="{ name: 'account', params: { id } }" />
    <ErrorNote v-if="accountError" :error="accountError" :retry="refetch" />
    <EmptyState v-if="missing" :title="t('errors.codes.ACCOUNT_NOT_FOUND')">
      <ButtonLink to="/" variant="secondary">{{ t('notFound.home') }}</ButtonLink>
    </EmptyState>
    <form
      v-else-if="account"
      class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6"
      novalidate
      @submit.prevent="submit"
    >
      <p class="text-muted">{{ accountName(account) }} {{ accountNumber(account) }}</p>
      <AmountField
        v-model="amount"
        :label="t('amount.label')"
        :currency="account.currency"
        :error="amountError"
      />
      <div class="flex flex-wrap gap-2">
        <button
          v-for="quick in QUICK_AMOUNTS"
          :key="quick"
          type="button"
          class="min-h-11 rounded-control bg-sunken px-4 font-medium hover:bg-line"
          @click="amount = quick"
        >
          <MoneyText :amount="quick" :currency="account.currency" />
        </button>
      </div>
      <p class="text-sm text-muted">{{ t('topUp.text') }}</p>
      <ErrorNote v-if="error" :error="error" />
      <BaseButton type="submit" :loading="isPending">
        {{ t(error ? 'app.retry' : 'topUp.start') }}
      </BaseButton>
    </form>
    <SkeletonBlock v-else-if="!accountError" class="h-64" />
  </div>
</template>

<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, nextTick, ref, useTemplateRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import AccountChoice from '@/features/accounts/AccountChoice.vue'
import { refreshMoney, useAccountNames, useAccounts } from '@/features/accounts/accounts'
import { useClient } from '@/features/client/client'
import { ApiError } from '@/shared/api/errors'
import { useAmountCheck } from '@/shared/money/useAmountCheck'
import { formatPhone, isPhone } from '@/shared/phone/phone'
import AmountField from '@/shared/ui/AmountField.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { focusFirstError } from '@/shared/ui/focusFirstError'
import MoneyText from '@/shared/ui/MoneyText.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import PhoneField from '@/shared/ui/PhoneField.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import { findRecipient, sendTransfer, transferQuery, type Recipient } from './transfer'

type Step = 'recipient' | 'amount' | 'confirm'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const queries = useQueryClient()
const client = useClient()
const { accountName, accountNumber } = useAccountNames()
const { data: accounts, error: accountsError, refetch } = useAccounts()
const checkAmount = useAmountCheck()
const title = useTemplateRef('title')

const chosenAccountId = ref(typeof route.query.from === 'string' ? route.query.from : '')
const phone = ref('')
const recipient = ref<Recipient | null>(null)
const amount = ref<number | null>(null)
const phoneChecked = ref(false)
const amountChecked = ref(false)

const account = computed(
  () =>
    accounts.value?.find(({ id }) => id === chosenAccountId.value) ??
    accounts.value?.find(({ availableBalance }) => availableBalance > 0) ??
    accounts.value?.[0],
)
const accountId = computed({
  get: () => account.value?.id ?? '',
  set: (id) => {
    chosenAccountId.value = id
  },
})

const step = computed<Step>(() => {
  if (recipient.value === null || account.value === undefined) {
    return 'recipient'
  }
  if (route.query.step === 'confirm' && amount.value !== null) {
    return 'confirm'
  }
  return route.query.step === 'amount' || route.query.step === 'confirm' ? 'amount' : 'recipient'
})

const {
  mutate: search,
  error: searchError,
  isPending: searching,
  reset: forgetSearch,
} = useMutation({ mutationFn: findRecipient })

const {
  mutate: transfer,
  error: transferError,
  isPending: transferring,
  reset: forgetTransfer,
} = useMutation({ mutationFn: sendTransfer, onSettled: () => refreshMoney(queries) })

const recipientNotFound = computed(
  () => searchError.value instanceof ApiError && searchError.value.code === 'RECIPIENT_NOT_FOUND',
)
const phoneMistake = computed(() => {
  if (!isPhone(phone.value)) {
    return t('phone.invalid')
  }
  return phone.value === client.value?.phone ? t('errors.codes.SELF_TRANSFER') : undefined
})
const phoneError = computed(() => {
  if (!phoneChecked.value) {
    return undefined
  }
  return phoneMistake.value ?? (recipientNotFound.value ? t('errors.codes.RECIPIENT_NOT_FOUND') : undefined)
})
const amountError = computed(() =>
  amountChecked.value && account.value
    ? checkAmount(amount.value, account.value.currency, account.value.availableBalance)
    : undefined,
)

const titles = computed(() => ({
  recipient: t('transfer.startByPhone'),
  amount: t('transfer.amountTitle'),
  confirm: t('transfer.confirmTitle'),
}))
const back = computed(() => {
  const previous = { recipient: undefined, amount: 'recipient', confirm: 'amount' }[step.value]
  return previous && { name: 'transfer', query: { ...route.query, step: previous } }
})

watch([phone, () => account.value?.currency], () => {
  recipient.value = null
  forgetSearch()
})
watch([phone, accountId, amount], () => forgetTransfer())
watch(step, async () => {
  await nextTick()
  title.value?.focus()
})

function goTo(next: Step): void {
  void router.push({ name: 'transfer', query: { ...route.query, step: next } })
}

function submitRecipient(event: Event): void {
  phoneChecked.value = true
  if (phoneMistake.value !== undefined || !account.value) {
    void focusFirstError(event)
    return
  }
  search(
    { phone: phone.value, currency: account.value.currency },
    {
      onSuccess: (found) => {
        recipient.value = found
        goTo('amount')
      },
      onError: () => void focusFirstError(event),
    },
  )
}

function submitAmount(event: Event): void {
  amountChecked.value = true
  if (amountError.value !== undefined) {
    void focusFirstError(event)
    return
  }
  goTo('confirm')
}

function send(): void {
  if (recipient.value === null || amount.value === null) {
    return
  }
  transfer(
    { fromAccountId: accountId.value, phone: recipient.value.phone, amount: amount.value },
    {
      onSuccess: (accepted) => {
        queries.setQueryData(transferQuery(accepted.id).queryKey, accepted)
        void router.replace({ name: 'transfer-result', params: { id: accepted.id } })
      },
    },
  )
}
</script>

<template>
  <div class="grid gap-6">
    <PageTitle ref="title" :title="titles[step]" :back="back" />
    <ErrorNote v-if="accountsError" :error="accountsError" :retry="refetch" />
    <EmptyState
      v-if="accounts?.length === 0"
      :title="t('accounts.firstTitle')"
      :text="t('transfer.accountNeeded')"
    >
      <ButtonLink to="/">{{ t('notFound.home') }}</ButtonLink>
    </EmptyState>

    <template v-else-if="accounts && account">
      <form
        v-if="step === 'recipient'"
        class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6"
        novalidate
        @submit.prevent="submitRecipient"
      >
        <PhoneField v-model="phone" :label="t('transfer.recipientPhone')" :error="phoneError" />
        <AccountChoice v-model="accountId" :legend="t('transfer.from')" :accounts="accounts" />
        <ErrorNote v-if="searchError && !recipientNotFound" :error="searchError" />
        <BaseButton type="submit" :loading="searching">{{ t('app.next') }}</BaseButton>
      </form>

      <form
        v-else-if="step === 'amount'"
        class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6"
        novalidate
        @submit.prevent="submitAmount"
      >
        <p class="grid">
          <span class="text-lg font-semibold">{{ recipient?.displayName }}</span>
          <span class="text-muted tabular-nums">{{ formatPhone(phone) }}</span>
        </p>
        <AmountField
          v-model="amount"
          :label="t('amount.label')"
          :currency="account.currency"
          :error="amountError"
        />
        <p class="flex flex-wrap items-center justify-between gap-x-3 text-muted">
          <span>
            {{ t('transfer.available') }}
            <MoneyText :amount="account.availableBalance" :currency="account.currency" concealable />
          </span>
          <RouterLink
            :to="{ name: 'top-up', params: { id: account.id } }"
            class="inline-flex min-h-11 items-center font-semibold text-brand underline underline-offset-4"
          >
            {{ t('topUp.start') }}
          </RouterLink>
        </p>
        <BaseButton type="submit">{{ t('app.next') }}</BaseButton>
      </form>

      <section v-else-if="amount !== null" class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6">
        <MoneyText :amount="amount" :currency="account.currency" class="text-4xl font-bold" />
        <dl class="grid gap-3">
          <div class="flex justify-between gap-4">
            <dt class="text-muted">{{ t('transfer.to') }}</dt>
            <dd class="text-right font-medium">
              {{ recipient?.displayName }}
              <span class="block font-normal whitespace-nowrap text-muted tabular-nums">
                {{ formatPhone(phone) }}
              </span>
            </dd>
          </div>
          <div class="flex justify-between gap-4">
            <dt class="text-muted">{{ t('transfer.from') }}</dt>
            <dd class="text-right font-medium">{{ accountName(account) }} {{ accountNumber(account) }}</dd>
          </div>
          <div class="flex justify-between gap-4">
            <dt class="text-muted">{{ t('transfer.fee') }}</dt>
            <dd class="text-right font-medium"><MoneyText :amount="0" :currency="account.currency" /></dd>
          </div>
        </dl>
        <ErrorNote v-if="transferError" :error="transferError" />
        <BaseButton :loading="transferring" @click="send">
          {{ t(transferError ? 'app.retry' : 'transfer.send') }}
        </BaseButton>
      </section>
    </template>

    <SkeletonBlock v-else-if="!accountsError" class="h-64 max-w-lg" />
  </div>
</template>

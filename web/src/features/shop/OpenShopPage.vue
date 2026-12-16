<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import AccountChoice from '@/features/accounts/AccountChoice.vue'
import { useAccounts } from '@/features/accounts/accounts'
import { ApiError } from '@/shared/api/errors'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { focusFirstError } from '@/shared/ui/focusFirstError'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import TextField from '@/shared/ui/TextField.vue'
import { openShop, shopQuery } from './shop'

const { t } = useI18n()
const router = useRouter()
const queries = useQueryClient()
const { data: accounts, error: accountsError, refetch } = useAccounts()

const shopName = ref('')
const checked = ref(false)
const chosenAccountId = ref<string>()
const accountId = computed({
  get: () => chosenAccountId.value ?? accounts.value?.[0]?.id ?? '',
  set: (id) => {
    chosenAccountId.value = id
  },
})
const nameError = computed(() =>
  checked.value && shopName.value.trim() === '' ? t('openShop.nameMissing') : undefined,
)

const { mutate, error, isPending } = useMutation({
  mutationFn: openShop,
  onSuccess: (shop) => queries.setQueryData(shopQuery.queryKey, shop),
  onError: (problem) => {
    if (problem instanceof ApiError && problem.code === 'SELLER_ALREADY_REGISTERED') {
      queries.removeQueries({ queryKey: shopQuery.queryKey })
      toShop()
    }
  },
})

function toShop(): void {
  void router.replace({ name: 'shop' })
}

function submit(event: Event): void {
  checked.value = true
  if (nameError.value !== undefined) {
    void focusFirstError(event)
    return
  }
  mutate({ shopName: shopName.value.trim(), payoutAccountId: accountId.value }, { onSuccess: toShop })
}
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('pages.openShop')" back="/shop" />
    <ErrorNote v-if="accountsError" :error="accountsError" :retry="refetch" />
    <EmptyState
      v-if="accounts?.length === 0"
      :title="t('accounts.firstTitle')"
      :text="t('openShop.accountNeeded')"
    >
      <ButtonLink to="/">{{ t('notFound.home') }}</ButtonLink>
    </EmptyState>
    <form
      v-else-if="accounts"
      class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6"
      novalidate
      @submit.prevent="submit"
    >
      <TextField
        v-model="shopName"
        :label="t('openShop.name')"
        :hint="t('openShop.nameHint')"
        :error="nameError"
        autocomplete="off"
        maxlength="100"
      />
      <AccountChoice v-model="accountId" :legend="t('openShop.account')" :accounts="accounts" />
      <p class="text-sm text-muted">{{ t('openShop.accountHint') }}</p>
      <ErrorNote v-if="error" :error="error" />
      <BaseButton type="submit" :loading="isPending">{{ t(error ? 'app.retry' : 'shop.open') }}</BaseButton>
    </form>
    <SkeletonBlock v-else-if="!accountsError" class="h-72 max-w-lg" />
  </div>
</template>

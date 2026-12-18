<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import AccountStatement from '@/features/statement/AccountStatement.vue'
import { dateAndTime } from '@/shared/dates/dates'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import AccountCard from './AccountCard.vue'
import { useAccount, useAccountNames } from './accounts'
import HideAmounts from '@/shared/ui/HideAmounts.vue'

const { id } = defineProps<{ id: string }>()
const { t, locale } = useI18n()
const { accountName } = useAccountNames()
const { account, missing, error, refetch } = useAccount(() => id)
</script>

<template>
  <div class="grid gap-6">
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <EmptyState v-if="missing" whole-page :title="t('errors.codes.ACCOUNT_NOT_FOUND')">
      <ButtonLink to="/" variant="secondary">{{ t('notFound.home') }}</ButtonLink>
    </EmptyState>
    <template v-else-if="account">
      <div class="flex items-end justify-between gap-3">
        <PageTitle :title="accountName(account)" back="/" />
        <HideAmounts />
      </div>
      <AccountCard :account="account" />
      <p class="-mt-3 text-sm text-muted">
        {{ t('accounts.openedAt', { date: dateAndTime(account.openedAt, locale) }) }}
      </p>
      <div class="grid grid-cols-2 gap-3">
        <ButtonLink :to="{ name: 'transfer', query: { from: account.id } }">{{
          t('transfer.start')
        }}</ButtonLink>
        <ButtonLink :to="{ name: 'top-up', params: { id: account.id } }" variant="secondary">
          {{ t('topUp.start') }}
        </ButtonLink>
      </div>
      <AccountStatement :account-id="account.id" />
    </template>
    <SkeletonBlock v-else-if="!error" class="h-40" />
  </div>
</template>

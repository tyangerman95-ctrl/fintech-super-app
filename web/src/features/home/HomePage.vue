<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import AccountCard from '@/features/accounts/AccountCard.vue'
import { useAccounts } from '@/features/accounts/accounts'
import AssistantCard from '@/features/assistant/AssistantCard.vue'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import OpenAccount from '@/features/accounts/OpenAccount.vue'
import { useClient } from '@/features/client/client'
import LatestOperations from '@/features/statement/LatestOperations.vue'
import ButtonLink from '@/shared/ui/ButtonLink.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'

const { t } = useI18n()
const client = useClient()
const { data: accounts, error, refetch } = useAccounts()
const accountIds = computed(() => accounts.value?.map(({ id }) => id) ?? [])
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-center justify-between gap-3">
      <PageTitle :title="t('home.greeting', { name: client?.firstName ?? '' })" />
      <HideAmounts v-if="accountIds.length > 0" />
    </div>
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <EmptyState
      v-if="accounts?.length === 0"
      :title="t('accounts.firstTitle')"
      :text="t('accounts.firstText')"
    >
      <OpenAccount variant="primary" />
    </EmptyState>
    <template v-else-if="accounts">
      <section class="grid gap-3">
        <div class="-mb-1 flex items-center justify-between gap-3">
          <h2 class="text-xl font-semibold">{{ t('accounts.title') }}</h2>
          <OpenAccount variant="quiet" class="-mr-3" />
        </div>
        <ul class="grid gap-3 sm:grid-cols-2">
          <li v-for="account in accounts" :key="account.id" class="sm:only:col-span-2">
            <RouterLink :to="{ name: 'account', params: { id: account.id } }" class="block rounded-card">
              <AccountCard :account="account" />
            </RouterLink>
          </li>
        </ul>
        <div class="grid gap-3 sm:grid-cols-2">
          <ButtonLink to="/transfer">{{ t('transfer.startByPhone') }}</ButtonLink>
          <ButtonLink
            v-if="accountIds[0]"
            :to="{ name: 'top-up', params: { id: accountIds[0] } }"
            variant="secondary"
          >
            {{ t('topUp.start') }}
          </ButtonLink>
        </div>
      </section>
      <AssistantCard />
      <LatestOperations :account-ids="accountIds" />
    </template>
    <div v-else-if="!error" class="grid gap-3 sm:grid-cols-2" role="status">
      <span class="sr-only">{{ t('app.loading') }}</span>
      <SkeletonBlock class="h-40" />
      <SkeletonBlock class="h-40" />
    </div>
  </div>
</template>

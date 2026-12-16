<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import HideAmounts from '@/shared/ui/HideAmounts.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import EmptyState from '@/shared/ui/EmptyState.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import ListSkeleton from '@/shared/ui/ListSkeleton.vue'
import PageTitle from '@/shared/ui/PageTitle.vue'
import NotificationList from './NotificationList.vue'
import { useFeed } from './notifications'

const { t } = useI18n()
const { data, error, refetch, hasNextPage, fetchNextPage, isFetchingNextPage } = useFeed()
const items = computed(() => data.value?.pages.flatMap((page) => page.notifications) ?? [])
</script>

<template>
  <div class="grid gap-6">
    <div class="flex items-center justify-between gap-3">
      <PageTitle :title="t('pages.notifications')" />
      <HideAmounts v-if="items.length > 0" />
    </div>
    <ErrorNote v-if="error" :error="error" :retry="refetch" />
    <EmptyState
      v-if="data && items.length === 0"
      :title="t('notifications.emptyTitle')"
      :text="t('notifications.emptyText')"
    />
    <section v-else-if="data || !error" class="grid gap-4 rounded-card bg-surface p-5 sm:p-6">
      <NotificationList v-if="data" :items="items" />
      <ListSkeleton v-else />
      <BaseButton
        v-if="hasNextPage"
        variant="secondary"
        :loading="isFetchingNextPage"
        @click="fetchNextPage()"
      >
        {{ t('notifications.more') }}
      </BaseButton>
    </section>
  </div>
</template>

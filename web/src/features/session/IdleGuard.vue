<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { answerOf, bank, millisecondsSinceLastAnswer } from '@/shared/api/client'
import BaseButton from '@/shared/ui/BaseButton.vue'
import BaseDialog from '@/shared/ui/BaseDialog.vue'
import { startIdleTimer, type IdleTimer } from './idleTimer'
import { signOut } from './session'
import { rememberSignOutReason } from './signOutReason'

const LIMIT_MS = 15 * 60_000
const WARNING_MS = 60_000
const KEEP_ALIVE_MS = 5 * 60_000

const { t } = useI18n()
const secondsLeft = ref<number | null>(null)
let timer: IdleTimer | undefined

function keepServerSession(): void {
  if (millisecondsSinceLastAnswer() > KEEP_ALIVE_MS) {
    answerOf(bank.GET('/v1/me')).catch(() => undefined)
  }
}

onMounted(() => {
  timer = startIdleTimer({
    limit: LIMIT_MS,
    warning: WARNING_MS,
    onWarning: (seconds) => {
      secondsLeft.value = seconds
    },
    onActive: () => {
      secondsLeft.value = null
      keepServerSession()
    },
    onExpired: () => {
      rememberSignOutReason('idle')
      signOut()
    },
  })
})

onBeforeUnmount(() => timer?.stop())
</script>

<template>
  <BaseDialog
    :open="secondsLeft !== null"
    :title="t('idle.title')"
    :description="t('idle.text', { seconds: secondsLeft ?? 0 })"
    @close="timer?.stay()"
  >
    <template #actions>
      <BaseButton variant="secondary" @click="signOut">{{ t('idle.signOut') }}</BaseButton>
      <BaseButton @click="timer?.stay()">{{ t('idle.stay') }}</BaseButton>
    </template>
  </BaseDialog>
</template>

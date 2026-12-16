<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import LanguageChoice from '@/features/settings/LanguageChoice.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ShanyrakMark from '@/shared/ui/ShanyrakMark.vue'
import { register, signIn } from './session'
import { takeSignOutReason } from './signOutReason'

const { t } = useI18n()
const reason = takeSignOutReason()
const leaving = ref<'signIn' | 'register' | null>(null)

function leave(target: 'signIn' | 'register'): void {
  if (leaving.value) {
    return
  }
  leaving.value = target
  if (target === 'register') {
    register()
  } else {
    signIn()
  }
}

function stay(): void {
  leaving.value = null
}

onMounted(() => window.addEventListener('pageshow', stay))
onUnmounted(() => window.removeEventListener('pageshow', stay))
</script>

<template>
  <main class="grid min-h-dvh grid-rows-[auto_1fr] lg:grid-cols-[50vw_minmax(0,1fr)] lg:grid-rows-1">
    <section
      class="relative grid min-h-52 place-items-center overflow-hidden bg-[#0d2129] text-[#4cc3d9] lg:sticky lg:top-0 lg:h-dvh lg:content-center lg:gap-10"
    >
      <ShanyrakMark
        class="absolute w-[130%] max-w-xl min-w-96 opacity-25 lg:static lg:w-3/5 lg:min-w-0 lg:opacity-100"
      />
      <p class="relative text-4xl font-bold text-white">FinTech</p>
    </section>
    <section class="mx-auto grid w-full max-w-lg content-center gap-6 p-6 pb-10 sm:p-10">
      <p
        v-if="reason"
        class="rounded-control p-4"
        :class="reason === 'failed' ? 'bg-danger-soft text-danger' : 'bg-brand-soft text-ink'"
        role="status"
      >
        {{ t(`welcome.${reason}`) }}
      </p>
      <h1 class="text-3xl font-bold sm:text-4xl">{{ t('welcome.title') }}</h1>
      <p class="text-lg text-muted">{{ t('welcome.text') }}</p>
      <div class="grid gap-3 sm:grid-cols-2">
        <BaseButton data-action="signIn" :loading="leaving === 'signIn'" @click="leave('signIn')">{{
          t('welcome.signIn')
        }}</BaseButton>
        <BaseButton
          data-action="register"
          variant="secondary"
          :loading="leaving === 'register'"
          @click="leave('register')"
        >
          {{ t('welcome.register') }}
        </BaseButton>
      </div>
      <LanguageChoice />
      <p class="text-sm text-muted">{{ t('welcome.demo') }}</p>
    </section>
  </main>
</template>

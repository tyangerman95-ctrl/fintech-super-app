<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { ApiError } from '@/shared/api/errors'
import { isPhone } from '@/shared/phone/phone'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { focusFirstError } from '@/shared/ui/focusFirstError'
import PageTitle from '@/shared/ui/PageTitle.vue'
import PhoneField from '@/shared/ui/PhoneField.vue'
import TextField from '@/shared/ui/TextField.vue'
import { markLanguageUnsaved } from '@/shared/i18n/unsavedLanguage'
import { syncLanguage } from '@/features/settings/languageSync'
import { becomeClient, clientQuery } from './client'

const { t } = useI18n()
const router = useRouter()
const queries = useQueryClient()

const phone = ref('')
const firstName = ref('')
const lastName = ref('')
const checked = ref(false)
const takenPhone = ref<string | null>(null)

const phoneError = computed(() => {
  if (takenPhone.value !== null && takenPhone.value === phone.value) {
    return t('errors.codes.PHONE_ALREADY_REGISTERED')
  }
  return checked.value && !isPhone(phone.value) ? t('phone.invalid') : undefined
})
const firstNameError = computed(() => requiredName(firstName.value, 'onboarding.firstNameMissing'))
const lastNameError = computed(() => requiredName(lastName.value, 'onboarding.lastNameMissing'))

function requiredName(name: string, message: string): string | undefined {
  return checked.value && name.trim() === '' ? t(message) : undefined
}

const { mutate, error, isPending } = useMutation({ mutationFn: becomeClient })
const otherError = computed(() =>
  error.value && !(error.value instanceof ApiError && error.value.code === 'PHONE_ALREADY_REGISTERED')
    ? error.value
    : null,
)

function submit(event: Event): void {
  checked.value = true
  if (phoneError.value ?? firstNameError.value ?? lastNameError.value) {
    void focusFirstError(event)
    return
  }
  const form = { phone: phone.value, firstName: firstName.value.trim(), lastName: lastName.value.trim() }
  mutate(form, {
    onSuccess: (client) => {
      queries.setQueryData(clientQuery.queryKey, client)
      markLanguageUnsaved()
      void syncLanguage(queries)
      void router.replace({ name: 'home' })
    },
    onError: (problem) => {
      if (!(problem instanceof ApiError)) {
        return
      }
      if (problem.code === 'PHONE_ALREADY_REGISTERED') {
        takenPhone.value = form.phone
        void focusFirstError(event)
      }
      if (problem.code === 'CLIENT_ALREADY_ONBOARDED') {
        queries.removeQueries({ queryKey: clientQuery.queryKey })
        void router.replace({ name: 'home' })
      }
    },
  })
}
</script>

<template>
  <div class="grid gap-6">
    <PageTitle :title="t('onboarding.title')" />
    <p class="max-w-prose text-muted">{{ t('onboarding.text') }}</p>
    <form class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6" novalidate @submit.prevent="submit">
      <PhoneField
        v-model="phone"
        :label="t('phone.label')"
        :hint="t('onboarding.phoneHint')"
        :error="phoneError"
        autocomplete="tel-national"
      />
      <TextField
        v-model="firstName"
        :label="t('onboarding.firstName')"
        :error="firstNameError"
        autocomplete="given-name"
        maxlength="100"
      />
      <TextField
        v-model="lastName"
        :label="t('onboarding.lastName')"
        :hint="t('onboarding.lastNameHint')"
        :error="lastNameError"
        autocomplete="family-name"
        maxlength="100"
      />
      <ErrorNote v-if="otherError" :error="otherError" />
      <BaseButton type="submit" :loading="isPending">{{ t('onboarding.submit') }}</BaseButton>
    </form>
  </div>
</template>

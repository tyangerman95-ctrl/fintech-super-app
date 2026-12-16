<script setup lang="ts">
import { ref } from 'vue'
import AmountField from '@/shared/ui/AmountField.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import BaseDialog from '@/shared/ui/BaseDialog.vue'
import MoneyText from '@/shared/ui/MoneyText.vue'
import SkeletonBlock from '@/shared/ui/SkeletonBlock.vue'
import TextField from '@/shared/ui/TextField.vue'
import { showToast } from '@/shared/ui/toasts'

const amount = ref<number | null>(1_500_050)
const phone = ref('+7701')
const dialogOpen = ref(false)
</script>

<template>
  <main class="mx-auto grid max-w-xl gap-6 p-6">
    <h1 class="text-3xl font-bold">UI kit</h1>
    <section class="grid gap-5 rounded-card bg-surface p-6">
      <AmountField v-model="amount" label="Amount" currency="KZT" hint="Up to 1 000 000 ₸" />
      <p>
        <MoneyText v-if="amount !== null" :amount="amount" currency="KZT" class="text-2xl font-bold" />
      </p>
      <TextField v-model="phone" label="Phone" type="tel" error="Ten digits after +7" />
      <div class="flex flex-wrap gap-2">
        <BaseButton @click="dialogOpen = true">Dialog</BaseButton>
        <BaseButton variant="secondary" @click="showToast('success', 'Saved')">Toast</BaseButton>
        <BaseButton variant="danger" @click="showToast('error', 'Declined')">Error</BaseButton>
        <BaseButton loading>Loading</BaseButton>
      </div>
      <SkeletonBlock class="h-12" />
    </section>
    <BaseDialog
      :open="dialogOpen"
      title="Confirm"
      description="Check the details"
      @close="dialogOpen = false"
    >
      <template #actions>
        <BaseButton variant="secondary" @click="dialogOpen = false">Cancel</BaseButton>
        <BaseButton @click="dialogOpen = false">Send</BaseButton>
      </template>
    </BaseDialog>
  </main>
</template>

<script setup lang="ts">
import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { rereadProducts } from '@/features/market/products'
import { formatMoney } from '@/shared/money/money'
import AmountField from '@/shared/ui/AmountField.vue'
import BaseButton from '@/shared/ui/BaseButton.vue'
import ErrorNote from '@/shared/ui/ErrorNote.vue'
import { focusFirstError } from '@/shared/ui/focusFirstError'
import TextAreaField from '@/shared/ui/TextAreaField.vue'
import TextField from '@/shared/ui/TextField.vue'
import { showToast } from '@/shared/ui/toasts'
import { addProduct, MAX_PRICE, MAX_STOCK } from './shop'

const { currency } = defineProps<{ currency: string }>()
const { t, locale } = useI18n()
const router = useRouter()
const queries = useQueryClient()

const title = ref('')
const description = ref('')
const price = ref<number | null>(null)
const stock = ref('')
const checked = ref(false)

const mistakes = computed(() => ({
  title: title.value.trim() === '' ? t('newProduct.titleMissing') : undefined,
  price: priceMistake(price.value),
  stock: stockMistake(stock.value),
}))
const errors = computed(() => (checked.value ? mistakes.value : undefined))

const { mutate, error, isPending } = useMutation({
  mutationFn: addProduct,
  onSuccess: () => {
    showToast('success', t('newProduct.done'))
    rereadProducts(queries)
  },
})

function priceMistake(amount: number | null): string | undefined {
  if (amount === null || amount === 0) {
    return t('amount.missing')
  }
  return amount > MAX_PRICE
    ? t('newProduct.priceLimit', { limit: formatMoney({ amount: MAX_PRICE, currency }, locale.value) })
    : undefined
}

function stockMistake(text: string): string | undefined {
  const pieces = /^\d+$/.test(text.trim()) ? Number(text) : 0
  return pieces < 1 || pieces > MAX_STOCK ? t('newProduct.stockWrong') : undefined
}

function submit(event: Event): void {
  checked.value = true
  if (price.value === null || Object.values(mistakes.value).some((mistake) => mistake !== undefined)) {
    void focusFirstError(event)
    return
  }
  mutate(
    {
      title: title.value.trim(),
      description: description.value.trim() || null,
      price: price.value,
      stock: Number(stock.value),
    },
    { onSuccess: () => void router.replace({ name: 'shop' }) },
  )
}
</script>

<template>
  <form class="grid max-w-lg gap-5 rounded-card bg-surface p-5 sm:p-6" novalidate @submit.prevent="submit">
    <TextField
      v-model="title"
      :label="t('newProduct.title')"
      :error="errors?.title"
      autocomplete="off"
      maxlength="200"
    />
    <TextAreaField v-model="description" :label="t('newProduct.description')" maxlength="2000" />
    <AmountField v-model="price" :label="t('newProduct.price')" :currency="currency" :error="errors?.price" />
    <TextField
      v-model="stock"
      :label="t('newProduct.stock')"
      :error="errors?.stock"
      inputmode="numeric"
      autocomplete="off"
      maxlength="7"
    />
    <ErrorNote v-if="error" :error="error" />
    <BaseButton type="submit" :loading="isPending">
      {{ t(error ? 'app.retry' : 'shop.addProduct') }}
    </BaseButton>
  </form>
</template>

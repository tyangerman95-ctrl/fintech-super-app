<script setup lang="ts">
import FormField from './FormField.vue'

defineOptions({ inheritAttrs: false })
defineProps<{ label: string; hint?: string; error?: string | undefined }>()
const value = defineModel<string>({ required: true })
</script>

<template>
  <FormField v-slot="{ control }" :label="label" :hint="hint" :error="error">
    <input
      v-model="value"
      v-bind="{ ...$attrs, ...control }"
      class="min-h-12 w-full rounded-control border border-line bg-surface px-4 text-base aria-invalid:border-danger"
    />
  </FormField>
</template>

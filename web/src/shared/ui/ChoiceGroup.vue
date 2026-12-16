<script setup lang="ts" generic="Value extends string">
import { useId } from 'vue'

defineProps<{ legend: string; options: readonly { value: Value; label: string }[] }>()
const selected = defineModel<Value>({ required: true })
const name = useId()
</script>

<template>
  <fieldset class="grid gap-3">
    <legend class="mb-3 font-semibold">{{ legend }}</legend>
    <div class="grid auto-cols-fr grid-flow-col gap-1 rounded-control bg-sunken p-1">
      <label
        v-for="option in options"
        :key="option.value"
        class="flex min-h-11 items-center justify-center rounded-[0.625rem] px-2 text-center text-sm has-checked:bg-brand has-checked:font-semibold has-checked:text-on-brand has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-brand sm:text-base"
      >
        <input v-model="selected" type="radio" :name="name" :value="option.value" class="sr-only" />
        {{ option.label }}
      </label>
    </div>
  </fieldset>
</template>

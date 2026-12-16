<script setup lang="ts">
import { RouterLink, type RouteLocationRaw } from 'vue-router'
import { buttonBase, buttonVariants, type ButtonVariant } from './buttonStyles'

const { variant = 'primary' } = defineProps<{ to: RouteLocationRaw; variant?: ButtonVariant }>()
</script>

<template>
  <RouterLink :to="to" :class="[buttonBase, buttonVariants[variant]]"><slot /></RouterLink>
</template>

<script setup>
import { ChevronDown } from 'lucide-vue-next';
defineOptions({ inheritAttrs: false });
const model = defineModel();
defineProps({ disabled: Boolean });
</script>

<template>
  <span class="ui-select">
    <select v-bind="$attrs" v-model="model" :disabled="disabled">
      <slot />
    </select>
    <ChevronDown aria-hidden="true" />
  </span>
</template>

<style scoped>
.ui-select {
  display: inline-flex;
  position: relative;
  align-items: center;
  width: 100%;
}
.ui-select select {
  appearance: none;
  width: 100%;
  height: var(--control-md);
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-strong);
  padding: var(--space-0) var(--space-6) var(--space-0) var(--space-3);
  margin: var(--space-0);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  background: var(--color-surface);
  color: var(--color-text);
  cursor: pointer;
}
.ui-select select:focus {
  outline: none;
  box-shadow: var(--focus-ring);
  border-color: var(--color-primary);
}
.ui-select select:disabled {
  background: var(--color-surface-muted);
  color: var(--color-text-tertiary);
  border-color: var(--color-border);
  cursor: not-allowed;
}
.ui-select svg {
  pointer-events: none;
  position: absolute;
  right: var(--space-3);
  width: var(--space-3);
  height: var(--space-3);
  margin: var(--space-0);
  color: var(--color-text-tertiary);
}
</style>

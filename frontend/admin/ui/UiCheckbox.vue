<script setup>
import { Check } from 'lucide-vue-next';

defineOptions({ inheritAttrs: false });
const model = defineModel({ type: [Boolean, Array], default: false });
defineProps({ value: { default: true }, disabled: Boolean });
</script>

<template>
  <label class="ui-checkbox" :class="{ 'ui-disabled': disabled }">
    <input v-bind="$attrs" v-model="model" type="checkbox" :value="value" :disabled="disabled" />
    <span class="ui-box"><Check aria-hidden="true" /></span>
    <slot />
  </label>
</template>

<style scoped>
.ui-checkbox {
  position: relative;
  display: inline-flex;
  align-items: center;
  margin: var(--space-0);
  gap: var(--space-2);
  cursor: pointer;
  color: var(--color-text);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-checkbox input {
  position: absolute;
  opacity: 0;
  width: var(--space-3);
  height: var(--space-3);
  margin: var(--space-0);
  padding: var(--space-0);
  cursor: inherit;
}
.ui-box {
  display: grid;
  place-items: center;
  width: var(--line-md);
  height: var(--line-md);
  background: var(--color-surface);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
}
.ui-box svg {
  margin: var(--space-0);
  width: var(--space-3);
  height: var(--space-3);
  stroke-width: 3;
  visibility: hidden;
}
.ui-checkbox input:checked + .ui-box {
  color: var(--color-on-primary);
  border-color: var(--color-primary);
  background: var(--color-primary);
}
.ui-checkbox input:checked + .ui-box svg {
  visibility: visible;
}
.ui-checkbox input:focus-visible + .ui-box {
  box-shadow: var(--focus-ring);
}
.ui-disabled {
  color: var(--color-text-tertiary);
  cursor: not-allowed;
}
.ui-disabled input:disabled + .ui-box {
  background: var(--color-bg);
  border-color: var(--color-border);
  color: var(--color-text-tertiary);
}
</style>

<script setup>
defineOptions({ inheritAttrs: false });
const model = defineModel({ type: [String, Number], default: '' });
</script>

<template>
  <span class="ui-input" :class="{ 'ui-with-icon': $slots.icon }">
    <slot name="icon" />
    <input v-bind="$attrs" v-model="model" />
  </span>
</template>

<style scoped>
.ui-input {
  display: inline-flex;
  align-items: center;
  position: relative;
  min-width: 0;
}
.ui-input input {
  width: 100%;
  height: var(--control-md);
  margin: var(--space-0);
  padding: var(--space-0) var(--space-3);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-input input::placeholder {
  color: var(--color-text-tertiary);
}
.ui-input input:focus {
  outline: none;
  border-color: var(--color-primary);
  box-shadow: var(--focus-ring);
}
.ui-with-icon input {
  padding-left: var(--space-6);
}
.ui-input :deep(svg) {
  position: absolute;
  left: var(--space-3);
  margin: var(--space-0);
  width: var(--space-3);
  height: var(--space-3);
  color: var(--color-text-tertiary);
  pointer-events: none;
}
</style>

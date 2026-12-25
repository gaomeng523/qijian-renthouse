<script setup>
const model = defineModel({ type: String, default: '' });
</script>

<template>
  <textarea v-model="model" class="ui-textarea" rows="4" />
</template>

<style scoped>
.ui-textarea {
  display: block;
  width: 100%;
  min-height: var(--space-7);
  resize: vertical;
  margin: var(--space-0);
  padding: var(--space-2) var(--space-3);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
  background: var(--color-surface);
  color: var(--color-text);
  border: 1px solid var(--color-border-strong);
  border-radius: var(--radius-sm);
}
.ui-textarea::placeholder {
  color: var(--color-text-tertiary);
}
.ui-textarea:focus {
  outline: none;
  border-color: var(--color-primary);
  box-shadow: var(--focus-ring);
}
.ui-textarea:disabled {
  color: var(--color-text-tertiary);
  background: var(--color-surface-muted);
  cursor: not-allowed;
}
</style>

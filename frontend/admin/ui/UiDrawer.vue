<script setup>
import { getCurrentInstance, onBeforeUnmount, ref, watchPostEffect } from 'vue';
import { X } from 'lucide-vue-next';
import UiButton from './UiButton.vue';

const props = defineProps({
  open: Boolean,
  busy: Boolean,
  title: { type: String, required: true },
  subtitle: [String, Number],
  monoSubtitle: { type: Boolean, default: true },
  width: { type: Number, default: 560 },
});
defineEmits(['close']);
const dialog = ref(null);
const titleId = 'ui-dialog-title-' + getCurrentInstance().uid;

// Cycle at both ends instead of letting Tab move into the browser toolbar.
function trapTab(event) {
  const controls = [
    ...dialog.value.querySelectorAll('button, input, select, textarea, a[href], [tabindex]'),
  ].filter((el) => el.tabIndex >= 0 && !el.matches(':disabled') && el.getClientRects().length);
  const first = controls[0],
    last = controls.at(-1);
  const edge = event.shiftKey ? first : last;
  if (
    edge &&
    (event.target === edge || (event.shiftKey && event.target.hasAttribute('autofocus')))
  ) {
    event.preventDefault();
    (event.shiftKey ? last : first).focus();
  }
}

// A modal dialog keeps background controls inert and restores focus on close.
watchPostEffect(() => {
  if (props.open) dialog.value.showModal();
  else dialog.value.close();
});
onBeforeUnmount(() => dialog.value.close());
</script>

<template>
  <dialog
    ref="dialog"
    class="ui-overlay"
    role="dialog"
    aria-modal="true"
    :aria-labelledby="titleId"
    @click.self="!busy && $emit('close')"
    @keydown.tab="trapTab"
    @cancel.prevent="!busy && $emit('close')"
  >
    <div v-if="open" class="ui-drawer drawer" :style="{ width: width + 'px' }">
      <div class="ui-top">
        <div class="ui-titles">
          <div class="ui-title-row">
            <h2 :id="titleId" tabindex="-1" autofocus>{{ title }}</h2>
            <slot name="header-extra" />
          </div>
          <div
            v-if="subtitle != null && subtitle !== ''"
            class="ui-subtitle"
            :class="{ 'ui-mono': monoSubtitle }"
          >
            {{ subtitle }}
          </div>
        </div>
        <UiButton
          class="close"
          variant="ghost"
          size="sm"
          aria-label="关闭"
          :disabled="busy"
          @click="$emit('close')"
        >
          <template #icon><X /></template>
        </UiButton>
      </div>
      <div class="ui-body" tabindex="0"><slot /></div>
      <div v-if="$slots.footer" class="ui-footer"><slot name="footer" /></div>
    </div>
  </dialog>
</template>

<style scoped>
.ui-overlay {
  position: fixed;
  inset: 0;
  margin: var(--space-0);
  padding: var(--space-0);
  border: none;
  max-width: none;
  max-height: none;
  width: 100%;
  height: 100%;
  overflow: hidden;
  overscroll-behavior: contain;
  background: transparent;
  color: var(--color-text);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-overlay::backdrop {
  background: var(--color-backdrop);
}
.ui-drawer {
  margin-left: auto;
  max-width: 100%;
  height: 100%;
  display: grid;
  grid-template-rows: auto minmax(0, 1fr) auto;
  overflow: hidden;
  background: var(--color-surface);
  border-radius: var(--radius-lg) 0 0 var(--radius-lg);
  box-shadow: var(--shadow-lg);
  overflow-wrap: anywhere;
}
.ui-top,
.ui-footer,
.ui-title-row {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}
.ui-top {
  justify-content: space-between;
  align-items: flex-start;
  padding: var(--space-4) var(--space-5);
  border-bottom: 1px solid var(--color-border);
}
.ui-titles {
  min-width: 0;
}
.ui-title-row {
  flex-wrap: wrap;
}
.ui-title-row h2 {
  margin: var(--space-0);
  outline: none;
  font: var(--font-semibold) var(--heading-md) / var(--line-heading-md) var(--font-sans);
}
.ui-subtitle {
  margin-top: var(--space-1);
  color: var(--color-text-tertiary);
}
.ui-mono {
  font-family: var(--font-mono);
}
.ui-body {
  overflow-y: auto;
  overscroll-behavior: contain;
  padding: var(--space-0) var(--space-5);
}
.ui-body:focus-visible {
  outline: none;
  box-shadow: inset var(--focus-ring);
}
.ui-footer {
  justify-content: flex-end;
  border-top: 1px solid var(--color-border);
  padding: var(--space-3) var(--space-5);
}
@media (prefers-reduced-motion: no-preference) {
  .ui-drawer {
    animation: enter 0.2s ease-out;
  }
}
@keyframes enter {
  from {
    transform: translateX(100%);
  }
}
@media (max-width: 480px) {
  .ui-top,
  .ui-body,
  .ui-footer {
    padding-inline: var(--space-3);
  }
}
</style>

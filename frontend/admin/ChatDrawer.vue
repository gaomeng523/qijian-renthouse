<script setup>
import { nextTick, ref, watch } from 'vue';
import { ChevronDown, MessageCircle, Sparkles } from 'lucide-vue-next';
import AiProfile from './AiProfile.vue';
import UiButton from './ui/UiButton.vue';
import UiDrawer from './ui/UiDrawer.vue';
import UiInput from './ui/UiInput.vue';

const props = defineProps({
  selected: { type: Object, required: true },
  chat: { type: Array, required: true },
  busy: Boolean,
  hasMore: Boolean,
  loadingOlder: Boolean,
  error: String,
});
const emit = defineEmits(['close', 'send', 'older']);
const text = defineModel('text', { type: String, required: true });
const profileOpen = ref(false);
const messages = ref(null);

// App 按会话 id 重新挂载抽屉，每个会话仅在首次展开时加载画像。
const profileLoaded = ref(false);
watch(profileOpen, (open) => {
  if (open) profileLoaded.value = true;
});

watch(
  () => props.chat,
  async (next, previous) => {
    const log = messages.value;
    if (!log || !next.length) return;
    const prepended = previous.length && previous[0].id !== next[0].id;
    const appended = previous.at(-1)?.id !== next.at(-1).id;
    if (!prepended && !appended) return;
    const nearBottom = log.scrollHeight - log.scrollTop - log.clientHeight <= 64;
    const anchor = prepended && log.querySelector('.ui-message');
    const top = anchor && anchor.getBoundingClientRect().top;
    await nextTick();
    if (anchor) log.scrollTop += anchor.getBoundingClientRect().top - top;
    else if (appended && nearBottom) log.scrollTop = log.scrollHeight;
  },
);
</script>

<template>
  <UiDrawer
    open
    title="在线咨询详情"
    :subtitle="[selected.userName, selected.houseTitle].filter(Boolean).join(' · ')"
    :mono-subtitle="false"
    @close="emit('close')"
  >
    <div class="chat-layout">
      <div class="ui-disclosure">
        <button
          type="button"
          class="ui-profile-toggle"
          :aria-expanded="profileOpen"
          aria-controls="chat-profile"
          @click="profileOpen = !profileOpen"
        >
          <Sparkles aria-hidden="true" />AI 客户画像
          <ChevronDown class="ui-chevron" aria-hidden="true" />
        </button>
        <div id="chat-profile" v-show="profileOpen">
          <AiProfile v-if="profileLoaded" embedded :user-id="selected.userId" />
        </div>
      </div>

      <div v-if="error" class="ui-chat-error" role="alert">{{ error }}</div>
      <div class="ui-chat">
        <div class="log-heading">
          <h3><MessageCircle aria-hidden="true" />聊天记录</h3>
          <UiButton
            v-if="hasMore"
            size="sm"
            variant="link"
            :loading="loadingOlder"
            @click="emit('older')"
            >加载更早消息</UiButton
          >
        </div>
        <div ref="messages" tabindex="0" role="log" aria-label="聊天记录" class="ui-messages">
          <div
            v-for="m in chat"
            :key="m.id"
            class="ui-message"
            :class="{ 'ui-outgoing': m.senderFrom === 'sys' }"
          >
            <div class="ui-meta">
              <span>{{ m.senderName }}</span>
              <time>{{ m.createTime }}</time>
            </div>
            <div class="ui-bubble">{{ m.content }}</div>
          </div>
          <div v-if="!chat.length" class="ui-no-messages">暂无消息记录</div>
        </div>
      </div>
    </div>
    <template #footer>
      <form class="ui-reply" @submit.prevent="emit('send')">
        <UiInput v-model="text" aria-label="输入回复" placeholder="输入回复" required />
        <UiButton type="submit" :disabled="busy">发送</UiButton>
      </form>
    </template>
  </UiDrawer>
</template>

<style scoped>
.ui-chat-error {
  margin: 0;
  padding: var(--space-2) var(--space-3);
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-sm);
}
.chat-layout,
.ui-chat {
  display: flex;
  flex-direction: column;
  gap: var(--space-2);
}
.chat-layout {
  height: 100%;
  padding-block: var(--space-3);
}
.ui-chat {
  flex: 1;
  min-height: 0;
}
.log-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: var(--control-sm);
}
#chat-profile {
  max-height: 36vh;
  overflow-y: auto;
}
.ui-chat h3,
.ui-profile-toggle,
.ui-meta,
.ui-reply {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}
.ui-chat h3 {
  margin: 0;
  font: var(--font-semibold) var(--text-lg) / var(--line-lg) var(--font-sans);
  color: var(--color-text);
}
.ui-chat svg,
.ui-disclosure svg {
  margin: var(--space-0);
  width: var(--space-3);
  height: var(--space-3);
  color: var(--color-text-secondary);
}
.ui-messages {
  overflow-y: auto;
  overflow-anchor: none;
  overscroll-behavior: contain;
  outline-color: var(--color-primary);
  align-content: start;
  padding-right: var(--space-2);
  flex: 1;
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--space-3);
}
.ui-message {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: var(--space-1);
  scroll-margin-bottom: var(--space-3);
}
.ui-meta {
  flex-wrap: wrap;
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
  line-height: var(--line-sm);
}
.ui-bubble {
  max-width: 85%;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius-lg);
  border: 1px solid var(--color-border);
  background: var(--color-surface-muted);
  color: var(--color-text);
}
.ui-outgoing {
  align-items: flex-end;
}
.ui-outgoing .ui-bubble {
  background: var(--gray-200);
}
.ui-no-messages {
  text-align: center;
  padding-block: var(--space-5);
  color: var(--color-text-tertiary);
}
.ui-disclosure {
  flex: none;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  background: var(--color-surface-muted);
}
.ui-profile-toggle {
  width: 100%;
  padding: var(--space-2) var(--space-3);
  border-radius: var(--radius-lg);
  color: var(--color-text);
  font: var(--font-semibold) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-profile-toggle:not(:disabled):hover {
  background: var(--color-bg);
}
.ui-profile-toggle:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
.ui-disclosure .ui-chevron {
  margin-left: auto;
}
.ui-profile-toggle[aria-expanded='true'] .ui-chevron {
  transform: rotate(180deg);
}
.ui-reply {
  width: 100%;
}
.ui-reply .ui-input {
  flex: 1;
}
</style>

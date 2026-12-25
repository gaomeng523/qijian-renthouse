<script setup>
import { nextTick, ref } from 'vue';
import { onLoad, onHide, onReady, onShow, onUnload } from '@dcloudio/uni-app';
import { api, me, task, toast } from '../api';
import { formatTime, peer } from '../shared';
let id, timer, lastRead;
const pageSize = 30;
const focused = ref(false);
const keyboard = ref(0);
const anchor = ref('');
const scrollTop = ref(0);
const hasUnreadBelow = ref(false);
let clientHeight = 0, nearBottom = true, reading = false;

function measure() {
  return new Promise((resolve) => {
    const query = uni.createSelectorQuery();
    query.select('.messages').boundingClientRect();
    query.select('.thread').boundingClientRect();
    query.exec(([frame, thread]) => {
      if (frame) clientHeight = frame.height;
      resolve(frame && thread ? { top: frame.top - thread.top, height: thread.height } : null);
    });
  });
}
async function markRead() {
  const last = rows.value[rows.value.length - 1];
  if (!last || lastRead === last.id || reading || !nearBottom) return;
  reading = true;
  try {
    await api('/chat/message/read?sessionId=' + id + '&userId=' + u.userId + '&lastMessageId=' + last.id, {});
    lastRead = last.id;
  } catch (e) {
    toast(e.message);
  } finally {
    reading = false;
  }
}
function onScroll({ detail }) {
  if (!clientHeight) return;
  nearBottom = detail.scrollHeight - detail.scrollTop - clientHeight < 80;
  if (!nearBottom) anchor.value = '';
  else if (hasUnreadBelow.value) {
    hasUnreadBelow.value = false;
    markRead();
  }
}
async function showLatest() {
  nearBottom = true;
  hasUnreadBelow.value = false;
  anchor.value = '';
  await nextTick();
  anchor.value = 'thread-end';
  markRead();
}
async function resizeChat(height) {
  keyboard.value = Math.max(0, height || 0);
  await nextTick();
  await measure();
  if (nearBottom) showLatest();
}
function focusInput(e) {
  focused.value = true;
  resizeChat(e.detail.height);
}
function blurInput() {
  focused.value = false;
  resizeChat(0);
}
// #ifdef H5
function syncViewport() {
  const viewport = window.visualViewport;
  if (focused.value && viewport) resizeChat(window.innerHeight - viewport.height - viewport.offsetTop);
}
onShow(() => window.visualViewport?.addEventListener('resize', syncViewport));
onHide(() => window.visualViewport?.removeEventListener('resize', syncViewport));
onUnload(() => window.visualViewport?.removeEventListener('resize', syncViewport));
// #endif
const s = ref(),
  rows = ref([]),
  text = ref(''),
  u = me(),
  more = ref(false);
const { run: fetchMessages, error, busy: loading } = task(async (older, sent) => {
  if (!s.value)
    s.value = (await api('/chat/session/list?userId=' + u.userId)).find((r) => String(r.id) === id);
  if (!s.value) throw Error('会话不存在');
  let pageNo = older ? Math.floor(rows.value.length / pageSize) + 1 : 1;
  const fetchPage = (n) =>
    api('/chat/message/history?sessionId=' + id + '&pageNo=' + n + '&pageSize=' + pageSize);
  const data = await fetchPage(pageNo);
  const last = data.list[data.list.length - 1];
  const previous = rows.value[rows.value.length - 1];
  const incoming = last && last.id !== previous?.id;
  const messages = new Map(rows.value.map((r) => [String(r.id), r]));
  let batch = data.list;
  for (const r of batch) messages.set(String(r.id), r);
  // 两次轮询之间可能收到超过一页的新消息，补齐中间的记录
  while (!older && previous && batch.length && batch[0].id > previous.id && pageNo < data.totalPages) {
    batch = (await fetchPage(++pageNo)).list;
    for (const r of batch) messages.set(String(r.id), r);
  }
  // 记录插入前的真实偏移，包含“加载更早消息”按钮消失带来的高度变化。
  const before = older ? await measure() : null;
  if (before) {
    anchor.value = '';
    scrollTop.value = before.top;
    await nextTick();
  }
  if (messages.size !== rows.value.length)
    rows.value = Array.from(messages.values()).sort((a, b) => a.id - b.id);
  more.value = data.totals > rows.value.length;
  await nextTick();
  if (older) {
    const after = await measure();
    if (before && after) scrollTop.value = before.top + after.height - before.height;
    return;
  }
  if (!clientHeight) await measure();
  if (sent || (incoming && nearBottom)) await showLatest();
  else if (incoming) hasUnreadBelow.value = true;
  else if (nearBottom) markRead();
});
let currentLoad;
async function load(older = false, sent = false) {
  // 发送成功后的刷新不能被正在进行的轮询跳过。
  if (loading.value) {
    if (!sent) return;
    await currentLoad;
  }
  currentLoad = fetchMessages(older, sent);
  await currentLoad;
}
const { run: send, busy } = task(async () => {
  if (!text.value.trim() || !s.value) return;
  const p = peer(s.value, 'app');
  await api('/chat/message/send', {
    sessionId: id,
    houseId: s.value.houseId,
    senderId: u.userId,
    senderName: u.nickName,
    receiverId: p.id,
    receiverName: p.name,
    msgType: 'TEXT',
    content: text.value.trim(),
  });
  text.value = '';
  await load(false, true);
});
onLoad((o) => (id = o.id));
onReady(measure);
onShow(() => {
  if (rows.value.length && nearBottom) showLatest();
  load();
  timer = setInterval(load, 5000);
});
onHide(() => clearInterval(timer));
onUnload(() => clearInterval(timer));
</script>
<template>
  <view class="chat" :style="{ paddingBottom: keyboard + 'px' }">
    <view v-if="s" class="line context">
      <text class="name fill cut">{{ s.houseTitle }}</text>
      <text class="contact cut">{{ peer(s, 'app').name }}</text>
    </view>
    <scroll-view class="messages" scroll-y :scroll-top="scrollTop" :scroll-into-view="anchor" @scroll="onScroll">
      <view class="thread">
        <view v-if="error" class="empty" @tap="load()">{{ error }}，点击重试</view>
        <view v-else-if="!rows.length" class="empty">{{ loading ? '加载中…' : '向对方咨询房源详情吧' }}</view>
        <button v-if="more" class="earlier" :disabled="loading" @tap="load(true)">加载更早消息</button>
        <view v-for="r in rows" :key="r.id" class="message" :class="{ mine: r.senderFrom === 'app' }">
          <view class="sub">{{ r.senderName }}　{{ formatTime(r.createTime) }}</view>
          <view class="bubble break">{{ r.content }}</view>
        </view>
      </view>
      <view id="thread-end" class="thread-end" />
    </scroll-view>
    <view class="compose" :class="{ 'safe-bottom': !keyboard }">
      <button v-if="hasUnreadBelow" class="new-messages" @tap="showLatest">有新消息 ↓</button>
      <view class="row entry" :class="{ focused }">
        <input class="fill entry-input" v-model="text" maxlength="500" placeholder="输入消息…"
          confirm-type="send" :adjust-position="false" :hold-keyboard="true"
          @focus="focusInput" @blur="blurInput" @keyboardheightchange="resizeChat($event.detail.height)"
          @confirm="send()" />
        <button class="primary entry-button" :disabled="busy || !s || !text.trim()" @tap="send()">发送</button>
      </view>
    </view>
  </view>
</template>
<style scoped>
@import '../message-entry.css';
.chat {
  display: flex;
  flex-direction: column;
  height: calc(100vh - var(--window-top, 0px));
  overflow: hidden;
}
.context {
  padding: 22rpx 30rpx;
  background: #fffefa;
  border-bottom: 1px solid #e5eeeb;
}
.contact {
  max-width: 35%;
  color: var(--color-primary-hover);
}
.messages {
  flex: 1;
  height: 0;
  min-height: 0;
}
.thread {
  overflow-anchor: none;
  padding: 4rpx 30rpx 28rpx;
}
.thread-end {
  height: 1px;
}
.earlier {
  background: transparent;
  color: var(--color-primary-hover);
  font-size: var(--text-sm);
}
.message {
  margin-top: 22rpx;
}
.context, .compose {
  flex: none;
}
.safe-bottom {
  padding-bottom: calc(18rpx + env(safe-area-inset-bottom, 0px));
}
.bubble {
  background: white;
  display: inline-block;
  padding: 18rpx 26rpx;
  border-radius: 6rpx 24rpx 24rpx;
  max-width: 80%;
  text-align: left;
}
.mine {
  text-align: right;
}
.mine .bubble {
  border-radius: 24rpx 6rpx 24rpx 24rpx;
  color: white;
  background: #008572;
}
.compose { position: relative; }
.new-messages {
  position: absolute;
  right: var(--space-4);
  bottom: calc(100% + var(--space-2));
  z-index: 2;
  min-height: 36px;
  padding: var(--space-2) var(--space-3);
  background: var(--color-surface);
  border: 1px solid var(--color-primary-border);
  border-radius: 48rpx;
  color: var(--color-primary);
  font-size: var(--text-md);
}
</style>

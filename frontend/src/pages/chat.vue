<script setup>
import { ref } from 'vue';
import { onLoad, onHide, onShow, onUnload } from '@dcloudio/uni-app';
import { api, me, task } from '../api';
import { peer } from '../shared';
let id, timer, lastRead;
const pageSize = 30;
const s = ref(),
  rows = ref([]),
  text = ref(''),
  u = me(),
  more = ref(false);
const { run: load, error, busy: loading } = task(async (older = false) => {
  if (!s.value)
    s.value = (await api('/chat/session/list?userId=' + u.userId)).find((r) => String(r.id) === id);
  if (!s.value) throw Error('会话不存在');
  let pageNo = older ? Math.floor(rows.value.length / pageSize) + 1 : 1;
  const fetchPage = (n) =>
    api('/chat/message/history?sessionId=' + id + '&pageNo=' + n + '&pageSize=' + pageSize);
  const data = await fetchPage(pageNo);
  const last = data.list[data.list.length - 1];
  const previous = rows.value[rows.value.length - 1];
  const scroll = !older && last && last.id !== previous?.id;
  const messages = new Map(rows.value.map((r) => [String(r.id), r]));
  let batch = data.list;
  for (const r of batch) messages.set(String(r.id), r);
  // 两次轮询之间可能收到超过一页的新消息，补齐中间的记录
  while (!older && previous && batch.length && batch[0].id > previous.id && pageNo < data.totalPages) {
    batch = (await fetchPage(++pageNo)).list;
    for (const r of batch) messages.set(String(r.id), r);
  }
  if (messages.size !== rows.value.length)
    rows.value = Array.from(messages.values()).sort((a, b) => a.id - b.id);
  more.value = data.totals > rows.value.length;
  if (scroll) setTimeout(() => uni.pageScrollTo({ scrollTop: 999999, duration: 0 }), 100);
  if (!older && last && lastRead !== last.id) {
    await api('/chat/message/read?sessionId=' + id + '&userId=' + u.userId + '&lastMessageId=' + last.id, {});
    lastRead = last.id;
  }
});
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
  await load();
});
onLoad((o) => (id = o.id));
onShow(() => {
  load();
  timer = setInterval(load, 5000);
});
onHide(() => clearInterval(timer));
onUnload(() => clearInterval(timer));
</script>
<template>
  <view class="wrap" style="padding-bottom: 180rpx"
    ><view v-if="s" class="card">{{ s.houseTitle }} · {{ peer(s, 'app').name }}</view>
    <view v-if="error">{{ error }}</view
    ><button
      v-if="more"
      :disabled="loading"
      @tap="load(true)"
    >
      加载更早消息
    </button>
    <view v-for="r in rows" :key="r.id" :class="{ mine: r.senderFrom === 'app' }"
      ><view class="sub">{{ r.senderName }}　{{ r.createTime }}</view
      ><view class="bubble break">{{ r.content }}</view></view
    >
    <view class="bottom row"
      ><input
        class="fill"
        v-model="text"
        maxlength="500"
        placeholder="输入消息…"
        @confirm="send()"
      /><button :disabled="busy || !s" class="primary" @tap="send()">发送</button></view
    ></view
  >
</template>
<style scoped>
.bubble {
  background: white;
  display: inline-block;
  padding: 18rpx 26rpx;
  border-radius: 22rpx;
  max-width: 80%;
  text-align: left;
}
.mine {
  text-align: right;
}
.mine .bubble {
  color: white;
  background: #008572;
}
</style>

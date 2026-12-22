<script setup>
import { ref } from 'vue';
import { api, me, go, ask, task, photo } from '../api';
import { labels, peer } from '../shared';
const props = defineProps({ kind: String });
const entries = ref([]),
  user = ref({}),
  unread = ref(0);
const {
  run: load,
  busy,
  error,
} = task(async () => {
  user.value = me();
  entries.value = [];
  if (!user.value.userId) return;
  const id = user.value.userId;
  entries.value = await api(
    {
      favorites: '/order/favorite/list',
      visits: '/order/appointment/list',
      inbox: '/chat/session/list',
      notice: '/order/notification/list',
    }[props.kind] +
      '?userId=' +
      id,
  );
  if (props.kind === 'inbox') unread.value = await api('/order/notification/unread_count?userId=' + id);
});
const { run: act } = task(async (r) => {
  if (props.kind === 'favorites')
    await api('/order/favorite/toggle', { userId: user.value.userId, houseId: r.houseId });
  if (props.kind === 'visits' && (await ask('确定取消本次预约？')))
    await api('/order/appointment/status', { id: r.id, status: 'CANCELLED' });
  if (props.kind === 'notice') await api('/order/notification/read_all?userId=' + user.value.userId, {});
  await load();
});
defineExpose({ load });
</script>
<template>
  <view class="wrap"
    ><view class="line"
      ><view class="title">{{
        { favorites: '我的收藏', visits: '看房预约', inbox: '消息', notice: '通知中心' }[kind]
      }}</view
      ><text v-if="user.userId" class="link" @tap="load()">刷新</text></view
    >
    <button class="primary big" v-if="!user.userId" @tap="go('login')">登录后查看</button>
    <template v-else>
      <view v-if="kind === 'inbox'" class="card line soft" @tap="go('notice')"
        >系统通知 <text>{{ unread }} 条未读 ›</text></view
      >
      <button v-if="kind === 'notice' && entries.length" @tap="act()">全部已读</button>
      <view class="card" v-for="r in entries" :key="r.id">
        <template v-if="kind === 'visits'"
          ><view class="line"
            ><view class="name">{{ r.appointTime }}</view
            ><text class="badge" :class="r.status">{{ labels[r.status] }}</text></view
          ><view class="field" @tap="go('detail?id=' + r.houseId)"
            >{{ r.houseTitle || '房源 ' + r.houseId }} ›</view
          ><view class="sub">{{ r.remark }}</view
          ><view class="end"
            ><button v-if="['CONFIRMED', 'PENDING'].includes(r.status)" @tap="act(r)">取消预约</button
            ><button class="soft" @tap="go('detail?id=' + r.houseId)">查看房源</button></view
          ></template
        >
        <view v-if="kind === 'favorites'" class="row" @tap="go('detail?id=' + r.houseId)"
          ><image :src="photo(r.coverImage)" mode="aspectFill" class="thumb" /><view class="fill"
            >{{ r.houseTitle }}<view class="price">¥{{ r.housePrice }}</view></view
          ><text class="link" @tap.stop="act(r)">移除</text></view
        >
        <view v-if="kind === 'inbox'" @tap="go('chat?id=' + r.id)"
          ><view class="line"
            ><text class="name">{{ peer(r, 'app').name || '在线咨询' }}</text
            ><text class="sub">{{ r.lastTime }}</text></view
          >{{ r.houseTitle }}<view class="sub cut">{{ r.lastMessage || '开始聊天' }}</view
          ><text class="badge" v-if="peer(r, 'app').unread"
            >未读 {{ peer(r, 'app').unread }}</text
          ></view
        >
        <template v-if="kind === 'notice'"
          ><view class="name">{{ r.isRead ? '' : '● ' }}{{ r.title }}</view
          ><view class="sub">{{ r.createTime }}</view
          >{{ r.content }}</template
        ></view
      >
      <view class="empty" v-if="!entries.length">{{
        busy ? '加载中…' : error || '暂无记录'
      }}</view></template
    ></view
  >
</template>

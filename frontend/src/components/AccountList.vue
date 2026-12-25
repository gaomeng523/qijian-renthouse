<script setup>
import { computed, ref } from 'vue';
import { api, me, go, tab, task } from '../api';
import { formatTime, peer } from '../shared';
import HomeCard from './HomeCard.vue';

const props = defineProps({ kind: String });
const paths = {
  favorites: '/order/favorite/list',
  inbox: '/chat/session/list',
  notice: '/order/notification/list',
};
const entries = ref([]);
const user = ref({});
const unread = ref(null);
const isUnread = (r) => Number(r.isRead) === 0;
const count = computed(() => entries.value.filter(isUnread).length);
const { run: load, busy, error } = task(async () => {
  user.value = me();
  entries.value = [];
  unread.value = null;
  const id = user.value.userId;
  if (!id) return;
  const rows = await api(paths[props.kind] + '?userId=' + id);
  if (id !== me().userId) return;
  if (props.kind === 'inbox') {
    entries.value = rows.map((row) => ({ ...row, contact: peer(row, 'app') }));
    // 通知统计失败时仍能打开会话，不把缺失的统计显示为零。
    unread.value = await api('/order/notification/unread_count?userId=' + id).catch(() => null);
  } else {
    entries.value = rows;
  }
});
const { run: act, busy: saving } = task(async (r) => {
  const id = user.value.userId;
  if (props.kind === 'favorites')
    await api('/order/favorite/toggle', { userId: id, houseId: r.houseId });
  if (props.kind === 'notice')
    await api('/order/notification/read_all?userId=' + id, {});
  await load();
});
defineExpose({ load });
</script>
<template>
  <view class="wrap">
    <view v-if="!user.userId && kind !== 'favorites'" class="card empty">
      <view class="name">{{ kind === 'inbox' ? '登录后查看咨询消息' : '登录后查看系统通知' }}</view>
      <button class="primary action" @tap="go('login')">登录后查看</button>
    </view>
    <button class="primary big" v-else-if="!user.userId" @tap="go('login')">登录后查看</button>
    <template v-else>
      <view v-if="kind === 'inbox'" class="card row notices" @tap="go('notice')">
        <view class="bell"><image class="icon" src="/static/mine-notice.svg" /></view>
        <view class="fill headline">系统通知</view>
        <text v-if="unread > 0" class="counter">{{ unread }} 条未读</text>
        <text class="arrow">›</text>
      </view>
      <view class="list-tools">
        <text class="fill headline" v-if="kind === 'inbox'">房源咨询</text>
        <text class="fill" v-else-if="kind === 'notice'">共 {{ entries.length }} 条通知 · {{ count }} 条未读</text>
        <text class="fill" v-else>共 {{ entries.length }} 条记录</text>
        <button class="tool" v-if="kind === 'notice' && count" :disabled="saving" @tap="act()">全部已读</button>
        <button class="tool" :disabled="busy || saving" @tap="load()">刷新</button>
      </view>
      <view v-if="error" class="empty" @tap="load()">{{ error }}，点击重试</view>
      <view v-else-if="!entries.length && busy" class="empty">加载中…</view>
      <view v-else-if="!entries.length && kind === 'inbox'" class="card empty">
        <view class="name">暂无咨询消息</view>
        <view class="sub">在房源详情页联系管家，消息会显示在这里</view>
        <button class="soft action" @tap="tab('home')">去找房</button>
      </view>
      <view v-else-if="!entries.length && kind === 'notice'" class="card empty">
        <view class="name">暂无系统通知</view>
        <view class="sub">预约、租约和报修的进展会显示在这里</view>
      </view>
      <view v-else-if="!entries.length" class="empty">暂无记录</view>
      <template v-for="r in entries" :key="r.id">
        <HomeCard v-if="kind === 'favorites'" favorite :item="r"
          :meta="r.createTime ? '收藏于 ' + formatTime(r.createTime) : ''">
          <button class="remove-favorite" @tap.stop="act(r)">移除</button>
        </HomeCard>
        <view v-else-if="kind === 'inbox'" class="card row session" @tap="go('chat?id=' + r.id)">
          <view class="portrait">
            <view class="head" />
            <view class="shoulders" />
          </view>
          <view class="fill">
            <view class="line">
              <text class="name fill cut">{{ r.contact.name || '在线咨询' }}</text>
              <text class="time">{{ formatTime(r.lastTime) }}</text>
            </view>
            <view v-if="r.houseTitle || r.houseId" class="house break">{{ r.houseTitle || '房源 ' + r.houseId }}</view>
            <view class="row preview">
              <view class="fill cut">{{ r.lastMessage || '开始聊天' }}</view>
              <text v-if="r.contact.unread > 0" class="counter">{{ r.contact.unread }}</text>
            </view>
          </view>
        </view>
        <view v-else class="card notice" :class="{ read: !isUnread(r) }">
          <view class="row subject">
            <view v-if="isUnread(r)" class="dot" />
            <view class="fill headline break">{{ r.title }}</view>
          </view>
          <view class="content break">{{ r.content }}</view>
          <view class="time">{{ formatTime(r.createTime) }}</view>
        </view>
      </template>
    </template>
  </view>
</template>
<style scoped>
.action { display: inline-block; padding: 18rpx 42rpx; border-radius: 48rpx; margin-top: 26rpx; }
.headline { color: #192f2d; font-size: 30rpx; font-weight: 650; }
.notices { padding: 20rpx 24rpx; margin-bottom: 28rpx; }
.bell { display: flex; align-items: center; justify-content: center; width: 68rpx; height: 68rpx; border-radius: 22rpx; background: #fff3df; }
.icon { width: 38rpx; height: 38rpx; }
.arrow { font-size: 38rpx; color: #748580; }
.counter { padding: 4rpx 12rpx; min-width: 40rpx; text-align: center; border-radius: 40rpx; font-size: 22rpx; color: white; background: #ce493b; }
.session { align-items: flex-start; gap: 22rpx; padding: 26rpx 24rpx; }
.portrait {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 5rpx;
  width: 86rpx;
  height: 86rpx;
  border-radius: 50%;
  background: #e1f3ed;
}
.head, .shoulders { background: #478778; }
.head { width: 24rpx; height: 24rpx; border-radius: 50%; }
.shoulders { width: 44rpx; height: 20rpx; border-radius: 24rpx 24rpx 6rpx 6rpx; }
.house { font-size: 27rpx; color: #007563; margin: 6rpx 0; }
.preview { font-size: 26rpx; line-height: 44rpx; color: #637570; }
.time { color: #6a7b77; font-size: 23rpx; font-variant-numeric: tabular-nums; }
.subject { gap: 12rpx; }
.dot { width: 15rpx; height: 15rpx; background: #df5144; border-radius: 50%; }
.content { white-space: pre-wrap; margin: 14rpx 0 20rpx; line-height: 1.7; color: #364f49; }
.read { background: #fbfdfc; }
.read .headline, .read .content { font-weight: 400; color: #657772; }
</style>

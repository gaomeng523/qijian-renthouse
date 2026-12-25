<script setup>
import { computed, ref } from 'vue';
import { onShow, onHide, onUnload } from '@dcloudio/uni-app';
import { api, ask, go, me, tab, task } from '../api';
import { formatTime, labels } from '../shared';
import { listVisits, canCancelVisit } from '../visits';

const filters = {
  all: '全部', PENDING: labels.PENDING, CONFIRMED: labels.CONFIRMED,
  COMPLETED: labels.COMPLETED, CANCELLED: labels.CANCELLED,
};
const status = ref('all');
const userId = ref();
const rows = ref([]);
const now = ref(Date.now());
const visible = computed(() => listVisits(rows.value, status.value, now.value));
const { run: load, busy, error } = task(async () => {
  const id = userId.value;
  if (!id) return;
  const data = await api('/order/appointment/list?userId=' + id);
  if (id !== userId.value) return;
  // 从预约页返回时，避免新记录被上次的筛选条件隐藏。
  if (data.length > rows.value.length) status.value = 'all';
  rows.value = data;
  now.value = Date.now();
});
const { run: cancel, busy: cancelling } = task(async (visit) => {
  if (!canCancelVisit(visit.status) || !(await ask('确定取消本次预约？'))) return;
  await api('/order/appointment/status', { id: visit.id, status: 'CANCELLED' });
  await load();
});
let timer;
function stopClock() {
  clearInterval(timer);
}
onShow(() => {
  const id = me().userId;
  if (id !== userId.value) {
    userId.value = id;
    status.value = 'all';
    rows.value = [];
  }
  stopClock();
  if (!id) return;
  now.value = Date.now();
  load();
  timer = setInterval(() => { now.value = Date.now(); }, 30000);
});
onHide(stopClock);
onUnload(stopClock);
</script>
<template>
  <view class="wrap visits">
    <view v-if="!userId" class="card empty">
      <view class="name">登录后查看看房安排</view>
      <button class="primary action" @tap="go('login')">登录后查看</button>
    </view>
    <template v-else>
      <view class="row filters">
        <button v-for="(label, key) in filters" :key="key" class="filter"
          :class="{ selected: status === key }" @tap="status = key">{{ label }}</button>
      </view>
      <view class="line tools">
        <text>共 {{ visible.length }} 条预约</text>
        <button class="refresh" :disabled="busy || cancelling" @tap="load()">刷新</button>
      </view>
      <view v-if="error" class="card empty" @tap="load()">{{ error }}，点击重试</view>
      <view v-else-if="busy && !rows.length" class="empty">加载中…</view>
      <view v-else-if="!visible.length" class="card empty">
        <view class="name">{{ status === 'all' ? '暂无看房预约' : '暂无' + filters[status] + '的预约' }}</view>
        <button v-if="rows.length" class="soft action" @tap="status = 'all'">查看全部预约</button>
        <button v-else class="primary action" @tap="tab('home')">去找房</button>
      </view>
      <template v-else>
        <view v-for="(r, i) in visible" :key="r.id" class="card visit" :class="{ next: !i && r.upcoming }">
          <view class="line">
            <view class="date fill">
              <view v-if="!i && r.upcoming" class="next-label">最近一次看房</view>
              {{ formatTime(r.appointTime) }}
            </view>
            <text class="badge state" :class="r.status">{{ labels[r.status] || r.status }}</text>
          </view>
          <view v-if="r.expired" class="elapsed">已过预约时间</view>
          <view class="property break" @tap="go('detail?id=' + r.houseId)">{{ r.houseTitle || '房源 ' + r.houseId }}</view>
          <view v-if="r.remark" class="remark break">备注　{{ r.remark }}</view>
          <view class="end actions">
            <button v-if="r.cancellable" class="cancel" :disabled="busy || cancelling" @tap="cancel(r)">取消预约</button>
            <button class="detail" :class="r.upcoming ? 'primary' : 'soft'" @tap="go('detail?id=' + r.houseId)">查看房源</button>
          </view>
        </view>
      </template>
    </template>
  </view>
</template>
<style scoped>
.filters { gap: 10rpx; }
.filter {
  flex: 1;
  padding: 0;
  line-height: 76rpx;
  background: white;
  color: var(--color-text-secondary);
  font-size: 26rpx;
  border-radius: 40rpx;
}
.selected { color: white; font-weight: 600; background: var(--g); }
.tools { font-size: 24rpx; color: var(--color-text-secondary); margin: 6rpx 0; }
.refresh { min-width: 36px; background: transparent; color: var(--g); padding: 14rpx 0 14rpx 24rpx; font-size: 26rpx; }
.action { display: inline-block; padding: 18rpx 42rpx; border-radius: 48rpx; margin-top: 28rpx; }
.next { background: linear-gradient(155deg, #ecfaf5, white 60%); border-color: #b3e2d6; }
.next-label { color: var(--color-primary-hover); font-weight: 500; font-size: 24rpx; margin-bottom: 4rpx; }
.date { font-size: 34rpx; font-weight: 650; font-variant-numeric: tabular-nums; }
.next .date { color: #075b50; font-size: 38rpx; }
.state { padding: 6rpx 18rpx; flex: none; }
.COMPLETED { background: var(--color-info-bg); color: var(--color-info-fg); }
.elapsed { color: var(--color-warning-fg); font-size: 24rpx; }
.property { display: flex; align-items: center; min-height: 32px; margin-top: 8rpx; font-weight: 600; font-size: 30rpx; }
.remark { color: #657972; font-size: 26rpx; margin-top: 8rpx; }
.actions { margin-top: 22rpx; padding-top: 18rpx; border-top: 1px solid #edf2ef; }
.cancel, .detail { font-size: 26rpx; padding: 16rpx 30rpx; border-radius: 40rpx; }
.cancel { background: transparent; color: #62736f; }
</style>

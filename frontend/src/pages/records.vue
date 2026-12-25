<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import { task, api, me, ask, go, dateKey } from '../api';
import { formatTime, labels } from '../shared';
import HomeCard from '../components/HomeCard.vue';
import RentBills from '../components/RentBills.vue';
import RepairList from '../components/RepairList.vue';
const today = ref(dateKey());
const houses = ref({});
const kind = ref(''),
  rows = ref([]),
  loggedIn = ref(false),
  titles = { rental: '我的租约', bill: '租金账单', repair: '报修与反馈', history: '浏览历史' };
const busy = ref(false);
const error = ref('');
let revision = 0;
let owner;
async function load() {
  // 操作成功后的刷新必须发出，较早返回的旧请求不能覆盖新结果。
  const ticket = ++revision;
  const k = kind.value, id = me().userId;
  if (id !== owner) {
    rows.value = [];
    houses.value = {};
    owner = id;
  }
  loggedIn.value = !!id;
  busy.value = true;
  error.value = '';
  try {
    if (!id) throw Error('请先登录');
    if (k === 'bill') today.value = dateKey();
    const key = ['bill', 'rental'].includes(k) ? 'tenantId' : 'userId';
    const data = await api('/order/' + k + '/list?' + key + '=' + id);
    if (ticket === revision) rows.value = data;
  } catch (e) {
    if (ticket === revision) error.value = e.message || '加载失败';
  } finally {
    if (ticket === revision) busy.value = false;
  }
}
const { run: act } = task(async (action, id) => {
  if (
    !(await ask(
      {
        pay: '确认模拟支付？不会实际扣款，会更新业务状态。',
        terminate: '确认退租？剩余未支付账单将取消，房源将重新上架。',
        cancel: '确认取消订单？',
        clear: '确认清空全部浏览历史？',
      }[action],
    ))
  )
    return;
  if (action === 'clear') await api('/order/history/clear?userId=' + me().userId, undefined, 'DELETE');
  else
    await api(
      '/order/' +
        kind.value +
        '/' +
        action +
        '?' +
        (kind.value === 'bill' ? 'billId' : 'orderId') +
        '=' +
        id,
      {},
    );
  await load();
});
onLoad((o) => {
  kind.value = o.kind;
  uni.setNavigationBarTitle({ title: titles[o.kind] });
});
onShow(() => {
  load();
  const id = me().userId;
  if (kind.value !== 'bill' || !id) return;
  // 账单标题可能只有期数。房源名称单独补充，不阻塞账单查询和支付。
  api('/order/rental/list?tenantId=' + id)
    .then((orders) => {
      const names = {};
      for (const order of orders) names[order.id] = order.houseTitle;
      houses.value = names;
    })
    .catch(() => (houses.value = {}));
});
</script>
<template>
  <view class="wrap">
    <view v-if="error && rows.length" class="row reload">
      <text class="fill break">数据未更新 · {{ error }}</text>
      <button @tap="load()">重试</button>
    </view>
    <view v-if="loggedIn && kind === 'history'" class="list-tools">
      <text class="fill">最近 {{ rows.length }} 条浏览</text>
      <button v-if="rows.length" @tap="act('clear')">清空</button>
    </view>
    <RepairList v-if="kind === 'repair' && loggedIn" :rows="rows" :busy="busy" :error="rows.length ? '' : error" @retry="load()" />
    <view v-else-if="!rows.length && (busy || error || kind !== 'bill')" class="empty" @tap="load()">
      {{ busy ? '加载中…' : error ? error + '，点击重试' : '暂无记录' }}
    </view>
    <template v-else-if="kind === 'history'">
      <HomeCard
        v-for="r in rows"
        :key="r.id"
        :item="r"
        :meta="r.browseTime ? '浏览于 ' + formatTime(r.browseTime) : formatTime(r.createTime)"
      />
    </template>
    <RentBills v-else-if="kind === 'bill'" :bills="rows" :houses="houses" :today="today" @pay="act('pay', $event)" />
    <template v-else>
      <view v-for="r in rows" :key="r.id" class="card">
        <view class="line">
          <view class="name fill">{{ r.houseTitle || r.title }}</view>
          <view class="badge" :class="r.status" v-if="r.status">
            {{ r.status === 'PENDING' ? '待处理' : labels[r.status] }}
          </view>
        </view>
        <view class="sub">{{ r.orderNo || formatTime(r.createTime || r.browseTime) }}</view>
        <template v-if="kind === 'rental'">
          <view>{{ r.startDate }} 至 {{ r.endDate }}</view>
          <view>{{ r.houseAddress }}</view>
          <view class="sub">
            月租 ¥{{ r.monthlyRent }} · 押金 ¥{{ r.deposit }} · 首期 ¥{{ r.totalAmount }}
          </view>
          {{ r.contractRemark }}
          <view class="end" v-if="r.status === 'ACTIVE'">
            <button class="terminate" @tap="act('terminate', r.id)">办理退租</button>
            <button class="primary repair" @tap="go('repair?id=' + r.id + '&house=' + r.houseId)">报修</button>
          </view>
        </template>
        <view class="end" v-if="['PENDING_PAY', 'UNPAID'].includes(r.status)">
          <button v-if="kind === 'rental'" @tap="act('cancel', r.id)">取消订单</button>
          <button class="primary" @tap="act('pay', r.id)">模拟支付</button>
        </view>
      </view>
    </template>
  </view>
</template>
<style scoped>
.terminate {
  color: var(--color-text-tertiary);
  background: transparent;
  font-size: 26rpx;
  padding: 20rpx 16rpx;
}
.repair {
  min-width: 176rpx;
  border-radius: 48rpx;
}
.reload {
  margin-bottom: var(--space-3);
  padding: var(--space-2);
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
  border-radius: var(--radius-sm);
}
.reload button {
  color: var(--color-primary);
  background: var(--color-surface);
}
</style>

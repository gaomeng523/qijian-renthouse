<script setup>
import { ref } from 'vue';
import { onLoad, onShow } from '@dcloudio/uni-app';
import { task, api, me, ask, go } from '../api';
import { labels } from '../shared';
const kind = ref(''),
  rows = ref([]),
  titles = { rental: '我的租约', bill: '租金账单', repair: '报修与反馈', history: '浏览历史' };
const {
  run: load,
  error,
  busy,
} = task(async () => {
  const k = kind.value,
    id = me().userId;
  if (!id) throw Error('请先登录');
  rows.value = await api(
    '/order/' + k + '/list?' + (['bill', 'rental'].includes(k) ? 'tenantId' : 'userId') + '=' + id,
  );
});
const { run: act } = task(async (action, id) => {
  if (
    !(await ask(
      {
        pay: '确认模拟支付？不会实际扣款，会更新业务状态。',
        terminate: '确认退租？剩余未支付账单将取消，房源将重新上架。',
        cancel: '确认取消订单？',
        clear: '确认清空浏览历史？',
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
onShow(() => load());
</script>
<template>
  <view class="wrap"
    ><view class="line"
      ><view class="title">{{ titles[kind] }}</view
      ><text v-if="kind === 'history'" @tap="act('clear')">清空</text
      ><text v-if="kind === 'repair'" class="link" @tap="go('repair')">提交工单</text></view
    >
    <view v-for="r in rows" :key="r.id" class="card"
      ><view class="line"
        ><view class="name fill">{{ r.houseTitle || r.billTitle || r.title }}</view
        ><view class="badge" :class="r.status" v-if="r.status">{{
          r.status === 'PENDING' ? '待处理' : labels[r.status]
        }}</view></view
      >
      <view class="sub">{{ r.orderNo || r.createTime || r.browseTime }}</view>
      <template v-if="kind === 'rental'"
        ><view>{{ r.startDate }} 至 {{ r.endDate }}</view
        ><view>{{ r.houseAddress }}</view
        ><view class="sub"
          >月租 ¥{{ r.monthlyRent }} · 押金 ¥{{ r.deposit }} · 首期 ¥{{ r.totalAmount }}</view
        >{{ r.contractRemark
        }}<view class="end" v-if="r.status === 'ACTIVE'"
          ><button @tap="act('terminate', r.id)">办理退租</button
          ><button class="soft" @tap="go('repair?id=' + r.id + '&house=' + r.houseId)">
            报修
          </button></view
        ></template
      >
      <view v-if="kind === 'bill'">第 {{ r.periodNo }} 期 · ¥{{ r.amount }} · {{ r.dueDate }} 到期</view>
      <view v-if="kind === 'repair'" class="break"
        >{{ r.content
        }}<view class="sub" v-if="r.handleRemark">处理意见　{{ r.handleRemark }}</view></view
      >
      <view v-if="kind === 'history'" class="link" @tap="go('detail?id=' + r.houseId)"
        >¥{{ r.housePrice }} / 月　查看房源 ›</view
      >
      <view class="end" v-if="['PENDING_PAY', 'UNPAID'].includes(r.status)"
        ><button v-if="kind === 'rental'" @tap="act('cancel', r.id)">取消订单</button
        ><button class="primary" @tap="act('pay', r.id)">模拟支付</button></view
      > </view
    ><view v-if="!rows.length" class="empty" @tap="load()">{{
      busy ? '加载中…' : error || '暂无记录'
    }}</view></view
  >
</template>

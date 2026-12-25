<script setup>
import { ref, reactive, computed } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { api, task, me, dateKey, contact, validate, ask } from '../api';
import { depositOf, display, leaseEndDate } from '../shared';
import HomeCard from '../components/HomeCard.vue';
import HouseNotice from '../components/HouseNotice.vue';
const houseId = ref();
const h = ref(),
  months = ref(12),
  start = ref(dateKey(1)),
  c = reactive(contact());
const summary = computed(() => h.value && display(h.value));
const validTerm = computed(() => Number.isInteger(+months.value) && months.value >= 1 && months.value <= 120);
const end = computed(() => validTerm.value ? leaseEndDate(start.value, months.value) : '请填写有效租期');
const total = computed(() => Number(h.value.price) + Number(depositOf(h.value)));
const { run: load, error } = task(async (id) => (h.value = await api('/house/nologin/detail?id=' + id)));
onLoad((o) => {
  houseId.value = o.id;
  load(o.id);
});
const { run: submit, busy } = task(async () => {
  if (h.value?.status !== 'UP') return;
  validate(c);
  if (!validTerm.value)
    throw Error('请填写 1 到 120 个月');
  if (!(await ask('确认提交租赁订单？首期包含一个月押金和一个月租金。'))) return;
  await api('/order/rental/create', {
    tenantId: me().userId,
    houseId: h.value.id,
    tenantName: c.name,
    tenantPhone: c.phone,
    startDate: start.value,
    leaseMonths: +months.value,
    contractRemark: c.remark,
  });
  uni.redirectTo({ url: '/pages/records?kind=rental' });
});
</script>
<template>
  <HouseNotice v-if="error" :message="error" @retry="load(houseId)" />
  <HouseNotice v-else-if="h && h.status !== 'UP'" message="该房源当前不可签约" :house-id="h.id" />
  <view v-else-if="h" class="wrap checkout">
    <HomeCard :item="summary" :clickable="false" />
    <view class="card fees">
      <view class="name">租期与首期费用</view>
      <view class="line">月租金<text>¥{{ h.price }}/月</text></view>
      <view class="line">押金（押一付一）<text>¥{{ depositOf(h) }}</text></view>
      <view class="line">预计租期<text class="term">{{ start }} 至 {{ end }}</text></view>
      <view class="line total">首期应付合计<text class="price">¥{{ total }}</text></view>
    </view>
    <view class="card signer">
      <view class="name">签约人信息</view>
      <view class="field">姓名<input v-model="c.name" maxlength="20" placeholder="请输入姓名" :cursor-spacing="88" /></view>
      <view class="field">联系电话<input type="number" v-model="c.phone" maxlength="11" placeholder="请输入手机号" :cursor-spacing="88" /></view>
      <picker mode="date" :start="dateKey()" :value="start" @change="start = $event.detail.value">
        <view class="field line">起租日期 <text class="link">{{ start }} ›</text></view>
      </picker>
      <view class="field">租期（月）<input type="number" v-model="months" maxlength="3" placeholder="1 至 120" :cursor-spacing="88" /></view>
      <view class="field note">合同备注<input v-model="c.remark" placeholder="选填" :cursor-spacing="88" /></view>
    </view>
    <view class="bottom">
      <button class="primary" :disabled="busy" @tap="submit()">提交租赁订单</button>
    </view>
  </view>
  <view v-else class="empty">加载中…</view>
</template>
<style scoped>
.checkout {
  color: var(--color-text);
  padding-bottom: calc(172rpx + env(safe-area-inset-bottom, 0px));
}
.card {
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  padding: var(--space-3);
  background: var(--color-surface);
}
.fees .line {
  margin-top: var(--space-2);
  color: var(--color-text-secondary);
  font-variant-numeric: tabular-nums;
}
.fees text { color: var(--color-price); }
.fees .term { color: var(--color-text); font-size: var(--text-sm); }
.fees .total {
  border-top: 1px dashed var(--color-border-strong);
  padding-top: var(--space-2);
  color: var(--color-text);
  font-weight: 600;
}
.signer { padding-bottom: var(--space-1); }
.field {
  min-height: max(40px, 88rpx);
  padding: 0;
  border-color: var(--color-border);
  color: var(--color-text-secondary);
}
.field input { min-width: 0; height: max(40px, 88rpx); color: var(--color-text); }
.note { border: none; }
.bottom {
  background: var(--color-surface);
  padding: var(--space-2) var(--space-4) calc(var(--space-2) + env(safe-area-inset-bottom, 0px));
}
.bottom button {
  height: max(40px, 88rpx);
  padding: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  border-radius: var(--radius-lg);
  font-size: var(--text-lg);
}
</style>

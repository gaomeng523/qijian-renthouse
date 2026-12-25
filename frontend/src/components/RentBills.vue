<script setup>
import { computed, ref } from 'vue';
import { labels, splitBills } from '../shared';

const props = defineProps({
  bills: { type: Array, required: true },
  houses: { type: Object, required: true },
  today: { type: String, required: true },
});
defineEmits(['pay']);
const expanded = ref(false);
const groups = computed(() => splitBills(props.bills, props.today));
const otherOverdueCount = computed(() => groups.value.others.filter((bill) => bill.overdue).length);
const sections = computed(() => [
  { key: 'next', bills: groups.value.next },
  { key: 'others', bills: expanded.value ? groups.value.others : [] },
]);
function statusText(bill) {
  if (bill.overdue) return '已逾期';
  if (bill.status !== 'UNPAID') return labels[bill.status] || bill.status;
  return bill.dueDate === props.today ? '今日到期' : '待支付';
}
function periodTitle(bill) {
  const house = props.houses[bill.orderId] || bill.houseTitle;
  if (house && bill.billTitle && !bill.billTitle.startsWith(house)) return bill.billTitle;
  return '第 ' + bill.periodNo + ' 期';
}
</script>
<template>
  <view class="bills">
    <view v-if="groups.next.length" class="line heading">
      <text class="title">下一笔应付</text>
      <text v-if="groups.next.length > 1" class="sub">{{ groups.next.length }} 份租约 · 每份显示最近一期</text>
    </view>
    <view v-else class="card settled">
      <view class="name">暂无待付账单</view>
      <view v-if="groups.others.length" class="sub">已支付和已取消的账单可在下方查看</view>
    </view>
    <view v-for="section in sections" :key="section.key" :class="section.key">
      <button v-if="section.key === 'others' && groups.others.length" class="line toggle"
        :aria-expanded="expanded" @tap="expanded = !expanded">
        <text>其他账单（{{ groups.others.length }}）</text>
        <text v-if="!expanded && otherOverdueCount" class="overdue-count">含 {{ otherOverdueCount }} 笔已逾期</text>
        <text class="link">{{ expanded ? '收起 ▴' : '展开 ▾' }}</text>
      </button>
      <view v-for="bill in section.bills" :key="bill.id" class="card bill" :class="{ late: bill.overdue }">
        <view class="line">
          <text class="name fill break">{{ houses[bill.orderId] || bill.houseTitle || bill.billTitle }}</text>
          <text class="badge" :class="bill.status">{{ statusText(bill) }}</text>
        </view>
        <view class="sub">租约 {{ bill.orderNo }}</view>
        <view class="due">
          {{ periodTitle(bill) }} · {{ bill.dueDate }} 到期
        </view>
        <view class="line balance">
          <text class="amount">¥{{ bill.amount }}</text>
          <button v-if="bill.status === 'UNPAID'" class="primary pay" @tap="$emit('pay', bill.id)">模拟支付</button>
        </view>
      </view>
    </view>
  </view>
</template>
<style scoped>
.heading {
  margin: 0 0 22rpx;
}
.heading .title {
  margin: 0;
}
.settled {
  text-align: center;
  padding: 60rpx 20rpx;
  color: var(--color-primary-hover);
}
.overdue-count {
  background: var(--color-warning-bg);
  color: var(--color-warning-fg);
  font-size: var(--text-sm);
  border-radius: var(--radius-sm);
  padding: 4rpx var(--space-1);
}
.toggle {
  flex-wrap: wrap;
  gap: var(--space-1);
  padding: 24rpx 28rpx;
  margin-bottom: 20rpx;
  background: white;
  border: 1px solid #e5eeeb;
  border-radius: var(--radius-lg);
  font-weight: 600;
}
.bill .badge {
  flex: none;
  padding: 7rpx 18rpx;
}
.next .bill {
  background: linear-gradient(120deg, #effbf7, white 64%);
  border-color: #c4e7dd;
}
.next .late {
  background: linear-gradient(120deg, #fff3ee, white 64%);
  border-color: var(--color-danger-border);
}
.late .badge {
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
}
.due {
  color: var(--color-text-secondary);
  font-size: 26rpx;
}
.balance {
  margin-top: 18rpx;
}
.amount {
  color: var(--color-price);
  font-size: 34rpx;
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.next .amount {
  font-size: 52rpx;
}
.late .due {
  color: var(--color-danger-fg);
}
.pay {
  border-radius: 48rpx;
  padding: 16rpx 34rpx;
}
.others .pay {
  color: var(--color-primary-hover);
  background: var(--color-primary-subtle);
}
</style>

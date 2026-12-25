<script setup>
import { ref } from 'vue';
import { onShow } from '@dcloudio/uni-app';
import { go, auth, me, setMe, api, ask, dateKey } from '../api';
import { billSummary } from '../shared';

const user = ref({});
const avatarFailed = ref(false);
const summary = ref({});
const links = [
  { label: '浏览历史', route: 'records?kind=history', icon: '/static/mine-history.svg' },
  { label: '系统通知', route: 'notice', icon: '/static/mine-notice.svg' },
  { label: '资料设置', route: 'profile', icon: '/static/mine-profile.svg' },
];

function open(route) {
  if (auth()) go(route);
}

onShow(() => {
  // 先展示刚保存的资料，统计请求分别刷新，不让慢请求覆盖其他账号的数据。
  const current = me();
  if (current.avatar !== user.value.avatar) avatarFailed.value = false;
  user.value = current;
  const id = current.userId;
  summary.value = {};
  if (!id) return;
  const data = summary.value;
  function update(key, path, read) {
    api(path)
      .then((items) => { data[key] = read(items); })
      .catch(() => {
        if (summary.value === data && !me().userId) {
          user.value = {};
          summary.value = {};
        }
      });
  }
  update('leases', '/order/rental/list?tenantId=' + id,
    (rows) => rows.filter((r) => r.status === 'ACTIVE').length);
  update('bills', '/order/bill/list?tenantId=' + id, (rows) => billSummary(rows, dateKey()));
  update('tickets', '/order/repair/list?userId=' + id,
    (rows) => rows.filter((r) => ['PENDING', 'PROCESSING'].includes(r.status)).length);
  update('unread', '/order/notification/unread_count?userId=' + id, Number);
});

async function logout() {
  if (!(await ask('确认退出登录？'))) return;
  await api('/portal/user/logout', undefined, 'DELETE').catch(() => {});
  setMe(null);
  user.value = {};
  summary.value = {};
}
</script>
<template>
  <view class="wrap mine">
    <view class="row identity" @tap="open('profile')">
      <image v-if="user.avatar && !avatarFailed" class="avatar" mode="aspectFill"
        :src="user.avatar" @error="avatarFailed = true" />
      <view v-else class="avatar fallback">栖</view>
      <view class="fill">
        <view class="nickname cut">{{ user.userId ? user.nickName || user.userName || '栖间租客' : '登录 / 注册' }}</view>
        <view v-if="!user.userId" class="sub">登录后查看租约和账单</view>
      </view>
      <text v-if="user.userId" class="edit">编辑资料</text>
      <text class="arrow">›</text>
    </view>

    <view class="card services">
      <view class="name">租住服务</view>
      <view class="row shortcuts">
        <view class="service" @tap="open('records?kind=rental')">
          <view class="icon lease"><image class="symbol" src="/static/mine-lease.svg" /></view>
          <view>我的租约</view>
          <text v-if="summary.leases != null" class="stat">{{ summary.leases ? summary.leases + ' 份租赁中' : '暂无在租' }}</text>
        </view>
        <view class="service" @tap="open('records?kind=bill')">
          <view class="icon bill"><image class="symbol" src="/static/mine-bill.svg" /></view>
          <view>租金账单</view>
          <text v-if="summary.bills" class="stat" :class="{ unpaid: summary.bills.unpaid }">
            {{ summary.bills.unpaid ? summary.bills.unpaid + ' 笔待付' : '暂无待付' }}
          </text>
        </view>
        <view class="service" @tap="open('records?kind=repair')">
          <view class="icon repair"><image class="symbol" src="/static/mine-repair.svg" /></view>
          <view>报修与反馈</view>
          <text v-if="summary.tickets != null" class="stat">{{ summary.tickets ? summary.tickets + ' 单跟进中' : '暂无未结工单' }}</text>
        </view>
      </view>
      <view v-if="summary.bills && summary.bills.overdue" class="line overdue" @tap="open('records?kind=bill')">
        <text>待付账单中有 {{ summary.bills.overdue }} 笔已逾期</text>
        <text>查看账单 ›</text>
      </view>
    </view>
    <view class="card menu">
      <view v-for="item in links" :key="item.route" class="row item" @tap="open(item.route)">
        <image class="small-icon" :src="item.icon" />
        <text class="fill">{{ item.label }}</text>
        <text v-if="item.route === 'notice' && summary.unread" class="unread">{{ summary.unread }} 条未读</text>
        <text class="arrow">›</text>
      </view>
    </view>
    <button v-if="user.userId" class="logout" @tap="logout">退出登录</button>
  </view>
</template>
<style scoped>
.mine {
  background: linear-gradient(160deg, #def4ec, transparent 420rpx);
}
.identity {
  padding: 28rpx 8rpx 44rpx;
  gap: 12rpx;
}
.avatar {
  flex: none;
  width: 116rpx;
  height: 116rpx;
  margin-right: 10rpx;
  border: 5rpx solid white;
  box-shadow: 0 6rpx 18rpx #00635414;
}
.fallback {
  line-height: 106rpx;
  background: linear-gradient(145deg, #1cb49a, #006d5d);
  color: white;
  font-size: 52rpx;
}
.nickname {
  font-size: 40rpx;
  font-weight: 700;
}
.edit, .stat {
  font-size: 24rpx;
  color: var(--color-text-secondary);
}
.arrow {
  color: #74918b;
  font-size: 38rpx;
  line-height: 1;
}
.shortcuts {
  align-items: flex-start;
  gap: 0;
  margin: 28rpx -16rpx 4rpx;
}
.service {
  flex: 1;
  font-weight: 600;
  text-align: center;
}
.icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 92rpx;
  height: 92rpx;
  border-radius: 30rpx;
  margin: 0 auto 14rpx;
}
.lease { background: #e0f6ee; }
.bill { background: #fff1e0; }
.repair { background: #e9f2ff; }
.symbol {
  width: 48rpx;
  height: 48rpx;
}
.stat {
  display: block;
  margin-top: 6rpx;
  font-weight: 400;
}
.unpaid {
  color: var(--color-warning-fg);
  font-weight: 600;
}
.overdue {
  min-height: 34px;
  margin-top: 28rpx;
  padding: 18rpx 22rpx;
  font-size: 26rpx;
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
  border-radius: var(--radius-sm);
}
.menu {
  padding: 0 30rpx;
}
.item {
  min-height: 112rpx;
  font-size: 30rpx;
  gap: 20rpx;
}
.item + .item {
  border-top: 1px solid #edf1ef;
}
.small-icon {
  width: 38rpx;
  height: 38rpx;
}
.unread {
  font-size: 24rpx;
  background: var(--color-primary-subtle);
  color: var(--color-primary-hover);
  border-radius: 40rpx;
  padding: 4rpx 16rpx;
}
.logout {
  color: var(--color-text-tertiary);
  background: transparent;
  margin-top: 24rpx;
}
</style>

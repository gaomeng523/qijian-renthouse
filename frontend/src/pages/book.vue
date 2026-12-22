<script setup>
import { reactive, ref } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { me, task, api, tab, dateKey, contact, validate, photo, toast } from '../api';
const h = ref(),
  c = reactive(contact()),
  day = ref(0),
  slot = ref(1);
const days = Array.from({ length: 7 }, (_, i) => dateKey(i + 1)),
  times = ['09:00', '10:00', '11:00', '14:00', '15:00', '16:00'];
const { run: load, error } = task(async (id) => (h.value = await api('/house/nologin/detail?id=' + id)));
onLoad((o) => load(o.id));
const { run: submit, busy } = task(async () => {
  validate(c);
  const userId = me().userId,
    appointTime = days[day.value] + ' ' + times[slot.value] + ':00';
  if (!userId) throw Error('请先登录');
  const visits = await api('/order/appointment/list?userId=' + userId);
  if (
    visits.some(
      (v) =>
        ['PENDING', 'CONFIRMED'].includes(v.status) && v.appointTime.replace('T', ' ') === appointTime,
    )
  )
    return toast('您在这个时间已有预约');
  await api('/order/appointment/create', {
    userId,
    houseId: h.value.id,
    userName: c.name,
    userPhone: c.phone,
    remark: c.remark,
    appointTime,
  });
  tab('visits');
});
</script>
<template>
  <view v-if="h" class="paper wrap"
    ><view class="row"
      ><image class="thumb" :src="photo(h.coverImage)" mode="aspectFill" /><view class="fill"
        ><view class="name">{{ h.title }}</view
        ><view class="sub">{{ h.area }}㎡　¥{{ h.price }}/月</view></view
      ></view
    >
    <view class="title">看房日期</view
    ><scroll-view scroll-x style="white-space: nowrap"
      ><view
        class="chip date"
        v-for="(d, i) in days"
        :key="d"
        :class="{ active: i === day }"
        @tap="day = i"
        >{{ d.slice(5) }}</view
      ></scroll-view
    >
    <view class="title">到访时间</view
    ><view class="chips"
      ><view
        class="chip slot"
        v-for="(t, i) in times"
        :key="t"
        :class="{ active: i === slot }"
        @tap="slot = i"
        >{{ t }}</view
      ></view
    >
    <view class="title">联系信息</view
    ><view class="field">姓名<input v-model="c.name" maxlength="20" placeholder="联系人" /></view
    ><view class="field"
      >手机号<input type="number" maxlength="11" v-model="c.phone" placeholder="请输入手机号" /></view
    ><view class="field"
      >备注<input v-model="c.remark" maxlength="100" placeholder="选填，如希望了解车位情况"
    /></view>
    <view class="sub">提交后请等待管家确认时间。</view
    ><button :disabled="busy" class="primary big" @tap="submit()">提交预约</button></view
  ><view v-else class="empty">{{ error || '加载中…' }}</view>
</template>
<style scoped>
.date {
  margin-right: 14rpx;
  padding: 24rpx;
}
.slot {
  width: 31%;
  text-align: center;
  padding: 22rpx;
}
.active {
  box-shadow: inset 0 0 0 1px #008572;
}
</style>

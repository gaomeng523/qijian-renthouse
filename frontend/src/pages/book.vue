<script setup>
import { computed, reactive, ref } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { me, task, api, tab, dateKey, contact, validate, toast } from '../api';
import { display } from '../shared';
import { canCancelVisit, visitTime } from '../visits';
import HomeCard from '../components/HomeCard.vue';
import HouseNotice from '../components/HouseNotice.vue';
const houseId = ref();
const h = ref(),
  summary = computed(() => h.value && display(h.value)),
  c = reactive(contact()),
  day = ref(0),
  slot = ref(1);
const editing = ref(false);
const days = Array.from({ length: 7 }, (_, i) => {
  const key = dateKey(i + 1);
  const weekday = '周' + '日一二三四五六'[new Date(key + 'T00:00:00').getDay()];
  return { key, label: ['明天', '后天'][i] || weekday, date: key.slice(5).replace('-', '/') };
}),
  times = ['09:00', '10:00', '11:00', '14:00', '15:00', '16:00'];
const { run: load, error } = task(async (id) => (h.value = await api('/house/nologin/detail?id=' + id)));
onLoad((o) => {
  houseId.value = o.id;
  load(o.id);
});
const { run: submit, busy } = task(async () => {
  if (h.value?.status !== 'UP') return;
  validate(c);
  const userId = me().userId,
    appointTime = days[day.value].key + ' ' + times[slot.value] + ':00';
  if (!userId) throw Error('请先登录');
  const visits = await api('/order/appointment/list?userId=' + userId);
  if (
    visits.some(
      (v) =>
        canCancelVisit(v.status) && visitTime(v.appointTime) === visitTime(appointTime),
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
  <HouseNotice v-if="error" :message="error" @retry="load(houseId)" />
  <HouseNotice v-else-if="h && h.status !== 'UP'" message="该房源当前暂不可预约" :house-id="h.id" />
  <view v-else-if="h" class="wrap booking">
    <HomeCard :item="summary" :clickable="false" />
    <view class="card schedule">
      <view class="name">看房日期</view>
      <scroll-view class="dates" scroll-x :show-scrollbar="false">
        <view v-for="(d, i) in days" :key="d.key" class="day choice"
          :class="{ chosen: day === i }" @tap="day = i">
          <view class="weekday">{{ d.label }}</view>
          <view>{{ d.date }}</view>
        </view>
      </scroll-view>
      <view class="name">到访时间</view>
      <view class="slots">
        <button v-for="(t, i) in times" :key="t" class="slot choice"
          :class="{ chosen: slot === i }" @tap="slot = i">{{ t }}</button>
      </view>
    </view>
    <view class="card contact">
      <view class="name">联系信息</view>
      <view class="row entry">
        <text class="label">姓名<text class="required"> *</text></text>
        <input class="editor" v-model="c.name" maxlength="20" placeholder="请输入姓名"
          :cursor-spacing="24" @focus="editing = true" @blur="editing = false" />
      </view>
      <view class="row entry">
        <text class="label">手机号<text class="required"> *</text></text>
        <input class="editor" type="number" maxlength="11" v-model="c.phone" placeholder="请输入手机号"
          :cursor-spacing="24" @focus="editing = true" @blur="editing = false" />
      </view>
      <view class="row entry note">
        <text class="label">备注</text>
        <input class="editor" v-model="c.remark" maxlength="100" placeholder="选填，如希望了解车位情况"
          confirm-type="done" :cursor-spacing="32" :adjust-position="true"
          @focus="editing = true" @blur="editing = false" />
      </view>
    </view>
    <view class="sub hint">提交后请等待管家确认看房时间。</view>
    <!-- 始终预留操作栏高度。输入时让微信原生键盘调整页面，避免固定层覆盖光标。 -->
    <view class="bottom row submit-bar" :class="{ editing }">
      <view class="fill">
        <view class="when">{{ days[day].date }}　{{ times[slot] }}</view>
        <view class="caption">预约看房时间</view>
      </view>
      <button :disabled="busy" class="primary submit" @tap="submit()">提交预约</button>
    </view>
  </view>
  <view v-else class="empty">加载中…</view>
</template>
<style scoped>
.booking {
  position: relative;
  min-height: calc(100vh - var(--window-top, 0px));
  padding-bottom: calc(166rpx + env(safe-area-inset-bottom, 0px));
}
.schedule { margin-top: 22rpx; }
.dates { white-space: nowrap; margin: 18rpx 0 26rpx; width: 100%; }
.choice {
  background: #f4f7f6;
  color: #354f49;
  font-size: 28rpx;
  font-weight: 600;
  border-radius: 18rpx;
  font-variant-numeric: tabular-nums;
}
.day { display: inline-block; text-align: center; width: 110rpx; padding: 14rpx 0; margin-right: 12rpx; }
.weekday { font-size: 23rpx; margin-bottom: 4rpx; font-weight: 400; }
.slots { display: grid; grid-template-columns: repeat(3, 1fr); gap: 14rpx; margin-top: 18rpx; }
.slot { padding: 16rpx 0; width: 100%; }
.chosen { background: var(--color-primary-subtle); color: #006b5c; box-shadow: inset 0 0 0 1px var(--g); }
.contact { padding-bottom: 8rpx; }
.entry { min-height: 94rpx; border-bottom: 1px solid #edf0ed; }
.note { border: none; }
.required { color: var(--color-danger-fg); }
.label { width: 124rpx; font-size: 27rpx; color: #47605a; }
.editor { flex: 1; min-width: 0; text-align: right; height: 72rpx; font-size: 27rpx; }
.hint { margin: 0 8rpx; }
.when { font-size: 32rpx; font-weight: 650; }
.caption { font-size: 23rpx; color: #617670; }
.submit-bar .submit { flex: none; width: 48%; }
/* #ifdef MP-WEIXIN */
.submit-bar.editing { visibility: hidden; }
/* #endif */
/* #ifdef H5 */
.submit-bar.editing { position: absolute; }
/* #endif */
</style>

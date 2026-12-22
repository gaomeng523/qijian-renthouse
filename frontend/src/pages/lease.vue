<script setup>
import { ref, reactive } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { api, task, me, dateKey, contact, validate, ask } from '../api';
const h = ref(),
  months = ref(12),
  start = ref(dateKey(1)),
  c = reactive(contact());
const { run: load, error } = task(async (id) => (h.value = await api('/house/nologin/detail?id=' + id)));
onLoad((o) => load(o.id));
const { run: submit, busy } = task(async () => {
  validate(c);
  if (!Number.isInteger(+months.value) || months.value < 1 || months.value > 120)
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
  <view v-if="h" class="wrap"
    ><view class="card"
      ><view class="name">{{ h.title }}</view
      ><view class="sub">每月 ¥{{ h.price }}　押金 ¥{{ h.price }}</view
      ><view class="price">首期 ¥{{ h.price * 2 }}</view></view
    >
    <view class="card"
      ><view class="field">姓名<input v-model="c.name" /></view
      ><view class="field">联系电话<input type="number" v-model="c.phone" maxlength="11" /></view
      ><picker mode="date" :start="dateKey()" :value="start" @change="start = $event.detail.value"
        ><view class="field line"
          >起租日期 <text>{{ start }} ›</text></view
        ></picker
      ><view class="field">租期（月）<input type="number" v-model="months" /></view
      ><view class="field">备注<input v-model="c.remark" /></view></view
    ><button class="primary" :disabled="busy" @tap="submit()">提交租赁订单</button></view
  ><view v-else class="empty">{{ error || '加载中…' }}</view>
</template>

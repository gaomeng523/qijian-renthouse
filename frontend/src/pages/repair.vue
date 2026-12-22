<script setup>
import { ref } from 'vue';
import { onLoad } from '@dcloudio/uni-app';
import { api, me, task } from '../api';
const title = ref(''),
  content = ref(''),
  kind = ref(0),
  types = ['报修', '投诉', '建议'];
let ids = {};
onLoad((o) => {
  ids = { orderId: o.id, houseId: o.house };
});
const { run: submit, busy } = task(async () => {
  if (!title.value.trim() || !content.value.trim()) throw Error('请填写标题和描述');
  await api('/order/repair/submit', {
    ...ids,
    userId: me().userId,
    userName: me().nickName,
    title: title.value,
    content: content.value,
    type: ['REPAIR', 'COMPLAINT', 'SUGGEST'][kind.value],
  });
  uni.navigateBack();
});
</script>
<template>
  <view class="wrap"
    ><view class="card"
      ><view class="chips"
        ><text
          v-for="(t, i) in types"
          :key="t"
          class="chip"
          :class="{ active: i === kind }"
          @tap="kind = i"
          >{{ t }}</text
        ></view
      ><view class="field"><input placeholder="请输入工单标题" v-model="title" maxlength="80" /></view
      ><view class="field">
        <textarea
          v-model="content"
          placeholder="请描述房源、问题和方便联系的时间"
          maxlength="500"
        /></view></view
    ><button class="primary" :disabled="busy" @tap="submit()">提交工单</button></view
  >
</template>

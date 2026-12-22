<script setup>
import { ref } from 'vue';
import { me, setMe, api, task } from '../api';
const u = me(),
  name = ref(u.nickName),
  image = ref(u.avatar || '');
const { run: save, busy } = task(async () => {
  if (!name.value.trim()) throw Error('请填写昵称');
  await api('/portal/user/edit', { userId: u.userId, nickName: name.value.trim(), avtar: image.value });
  setMe({ ...u, nickName: name.value.trim(), avatar: image.value });
  uni.navigateBack();
});
</script>
<template>
  <view class="wrap"
    ><view class="card"
      ><view class="field">昵称<input v-model="name" maxlength="24" /></view
      ><view class="field">头像地址<input v-model="image" placeholder="https://" /></view></view
    ><button class="primary" :disabled="busy" @tap="save()">保存</button></view
  >
</template>

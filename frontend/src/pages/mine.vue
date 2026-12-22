<script setup>
import { ref } from 'vue';
import { onShow } from '@dcloudio/uni-app';
import { go, auth, me, setMe, api, ask } from '../api';
const u = ref({});
onShow(() => (u.value = me()));
async function logout() {
  if (await ask('确认退出登录？')) {
    await api('/portal/user/logout', undefined, 'DELETE').catch(() => {});
    setMe(null);
    u.value = {};
  }
}
const links = [
  ['我的租约', 'records?kind=rental'],
  ['租金账单', 'records?kind=bill'],
  ['报修与反馈', 'records?kind=repair'],
  ['浏览历史', 'records?kind=history'],
  ['系统通知', 'notice'],
  ['资料设置', 'profile'],
];
</script>
<template>
  <view class="wrap"
    ><view class="card row" @tap="go(u.userId ? 'profile' : 'login')"
      ><image v-if="u.avatar" class="avatar" :src="u.avatar" /><view v-else class="avatar">栖</view
      ><view class="name">{{ u.userId ? u.nickName || u.userName : '登录 / 注册' }}</view></view
    >
    <view class="card"
      ><view class="field line" v-for="item in links" :key="item[1]" @tap="auth() && go(item[1])"
        >{{ item[0] }} <text>›</text></view
      ></view
    ><button v-if="u.userId" @tap="logout">退出登录</button></view
  >
</template>

<script setup>
import { ref, nextTick, onMounted } from 'vue';
import { onShow } from '@dcloudio/uni-app';
import AccountList from '../components/AccountList.vue';
const panel = ref();
onMounted(() => panel.value.load());
onShow(() => panel.value?.load());
</script>
<template><AccountList ref="panel" kind="favorites" /></template>

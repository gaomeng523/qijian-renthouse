<script setup>
import { reactive, ref } from 'vue';
import { dict } from '../src/shared';
import { api } from './api';
const props = defineProps(['house']),
  emit = defineEmits(['saved']);
const h = reactive({
  title: '',
  address: '',
  status: 'DOWN',
  rentType: 'whole',
  roomNum: 'one',
  position: 'south',
  rentTime: 'one_year',
  ...props.house,
  tags: props.house.tags || [],
  devices: props.house.devices || [],
});
const photos = ref((h.images || []).join('\n')),
  error = ref(''),
  busy = ref(false);
const fields = {
  cityName: '城市',
  cityId: '城市 ID',
  regionName: '区县',
  regionId: '区县 ID',
  price: '月租（元）',
  area: '面积（㎡）',
  floor: '所在楼层',
  totalFloor: '总层数',
  longitude: '经度',
  latitude: '纬度',
  landlordId: '接待账号 ID',
  landlordName: '接待人',
  landlordPhone: '联系电话',
  communityName: '小区',
};
const numeric = [
  'cityId',
  'regionId',
  'price',
  'area',
  'floor',
  'totalFloor',
  'longitude',
  'latitude',
  'landlordId',
];
async function upload(e) {
  const file = e.target.files[0];
  if (!file) return;
  busy.value = true;
  error.value = '';
  try {
    const data = new FormData();
    data.append('file', file);
    const { url } = await api('/file/upload', data);
    if (!h.coverImage) h.coverImage = url;
    photos.value += '\n' + url;
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function save() {
  busy.value = true;
  error.value = '';
  try {
    const data = {
      ...h,
      images: photos.value
        .split('\n')
        .map((v) => v.trim())
        .filter(Boolean),
    };
    for (const k of numeric) if (data[k] === '') data[k] = null;
    if (data.price <= 0 || !h.title.trim() || !h.address.trim())
      throw Error('请填写标题、地址和有效租金');
    await api('/house/add_or_edit', data);
    emit('saved');
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <form @submit.prevent="save">
    <h2>{{ h.id ? '编辑' : '新增' }}房源</h2>
    <label>房源标题<input required maxlength="100" v-model="h.title" /></label
    ><label>详细地址<input required v-model="h.address" /></label>
    <div class="fields">
      <label v-for="(label, k) in fields" :key="k"
        >{{ label
        }}<input
          :type="numeric.includes(k) ? 'number' : 'text'"
          :step="['longitude', 'latitude', 'price', 'area'].includes(k) ? 'any' : 1"
          :required="['price', 'landlordId'].includes(k)"
          v-model="h[k]"
      /></label>
      <label
        v-for="(label, k) in { rentType: '类型', roomNum: '居室', position: '朝向', rentTime: '租期' }"
        :key="k"
        >{{ label
        }}<select v-model="h[k]">
          <option v-for="(v, key) in dict[k]" :key="key" :value="key">{{ v }}</option>
        </select></label
      >
    </div>
    <div v-for="k in ['tags', 'devices']" :key="k">
      <label class="check" v-for="(v, key) in dict[k]" :key="key"
        ><input type="checkbox" v-model="h[k]" :value="key" />{{ v }}</label
      >
    </div>
    <label>封面地址<input v-model="h.coverImage" placeholder="https://" /></label
    ><label>相册地址（每行一张）<textarea v-model="photos" /></label
    ><input type="file" accept="image/*" @change="upload" />
    <label>房源介绍<textarea v-model="h.description" /></label>
    <p v-if="error" class="error">{{ error }}</p>
    <button class="solid" :disabled="busy">{{ h.id ? '保存修改' : '保存为下架房源' }}</button>
  </form>
</template>

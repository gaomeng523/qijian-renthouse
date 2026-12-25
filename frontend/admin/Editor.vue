<script setup>
import { reactive, ref } from 'vue';
import { MapPin, House, Tags, Images, UserRound } from 'lucide-vue-next';
import { dict, labels } from '../src/shared';
import { api } from './api';
import UiDrawer from './ui/UiDrawer.vue';
import UiStatusTag from './ui/UiStatusTag.vue';
import UiDescGroup from './ui/UiDescGroup.vue';
import UiButton from './ui/UiButton.vue';
import UiInput from './ui/UiInput.vue';
import UiSelect from './ui/UiSelect.vue';
import UiCheckbox from './ui/UiCheckbox.vue';
import UiFileInput from './ui/UiFileInput.vue';
import UiTextarea from './ui/UiTextarea.vue';
import { statusTone } from './ui/status';

const props = defineProps(['house']),
  emit = defineEmits(['saved', 'close']);
const h = reactive({
  title: '',
  address: '',
  status: 'DOWN',
  rentType: 'whole',
  roomNum: 'one',
  position: 'south',
  rentTime: 'one_year',
  ...props.house,
  tags: [...(props.house.tags || [])],
  devices: [...(props.house.devices || [])],
});
const photos = ref((h.images || []).join('\n')),
  error = ref(''),
  busy = ref(false);

const groups = [
  {
    title: '基础与位置',
    icon: MapPin,
    fields: {
      title: '房源标题',
      address: '详细地址',
      communityName: '小区',
      cityName: '城市',
      cityId: '城市 ID',
      regionName: '区县',
      regionId: '区县 ID',
      longitude: '经度',
      latitude: '纬度',
    },
  },
  {
    title: '户型与租金',
    icon: House,
    fields: {
      price: '月租（元）',
      area: '面积（㎡）',
      rentType: '类型',
      roomNum: '居室',
      position: '朝向',
      rentTime: '租期',
      floor: '所在楼层',
      totalFloor: '总层数',
    },
  },
  {
    title: '标签与配套',
    icon: Tags,
    fields: { tags: '房源标签', devices: '配套设施' },
  },
  {
    title: '图片与介绍',
    icon: Images,
    fields: {
      coverImage: '封面地址',
      upload: '上传图片',
      photos: '相册地址（每行一张）',
      description: '房源介绍',
    },
  },
  {
    title: '接待信息',
    icon: UserRound,
    fields: { landlordName: '接待人', landlordId: '接待账号 ID', landlordPhone: '联系电话' },
  },
];
const required = ['title', 'address', 'price', 'landlordId'];
const selects = ['rentType', 'roomNum', 'position', 'rentTime'];
const wide = ['title', 'address', 'communityName', 'coverImage', 'upload', 'photos', 'description'];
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

function numberStep(key) {
  if (!numeric.includes(key)) return;
  return ['longitude', 'latitude', 'price', 'area'].includes(key) ? 'any' : 1;
}

async function upload(file) {
  if (!file) return;
  busy.value = true;
  error.value = '';
  try {
    const data = new FormData();
    data.append('file', file);
    const { url } = await api('/file/upload', data);
    if (!h.coverImage) h.coverImage = url;
    photos.value = [photos.value.trimEnd(), url].filter(Boolean).join('\n');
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
  <UiDrawer
    open
    :width="640"
    :busy="busy"
    :title="h.id ? '编辑房源' : '新增房源'"
    :subtitle="h.id ? props.house.title || h.title : undefined"
    :mono-subtitle="false"
    @close="emit('close')"
  >
    <template #header-extra>
      <UiStatusTag v-if="h.id && h.status" :tone="statusTone(h.status)" dot>
        {{ labels[h.status] || h.status }}
      </UiStatusTag>
    </template>

    <form id="house-editor-form" @submit.prevent="save">
      <UiDescGroup v-for="group in groups" :key="group.title" :title="group.title">
        <template #icon><component :is="group.icon" aria-hidden="true" /></template>
        <div class="editor-grid">
          <template v-for="(label, key) in group.fields" :key="key">
            <fieldset v-if="key === 'tags' || key === 'devices'" class="editor-options">
              <legend>{{ label }}</legend>
              <div class="editor-choices">
                <UiCheckbox
                  v-for="(option, value) in dict[key]"
                  :key="value"
                  v-model="h[key]"
                  :value="value"
                >
                  {{ option }}
                </UiCheckbox>
              </div>
            </fieldset>
            <div
              v-else
              class="editor-field"
              :class="{ 'editor-wide': wide.includes(key), 'editor-upload': key === 'upload' }"
            >
              <label :for="'house-' + key">
                {{ label }}<span v-if="required.includes(key)" aria-hidden="true">*</span>
              </label>
              <UiSelect v-if="selects.includes(key)" :id="'house-' + key" v-model="h[key]">
                <option v-for="(option, value) in dict[key]" :key="value" :value="value">
                  {{ option }}
                </option>
              </UiSelect>
              <UiFileInput
                v-else-if="key === 'upload'"
                id="house-upload"
                accept="image/*"
                :disabled="busy"
                @change="upload"
              />
              <UiTextarea
                v-else-if="key === 'photos'"
                id="house-photos"
                v-model="photos"
                rows="3"
              />
              <UiTextarea
                v-else-if="key === 'description'"
                id="house-description"
                v-model="h.description"
                rows="4"
              />
              <UiInput
                v-else
                :id="'house-' + key"
                v-model="h[key]"
                :type="numeric.includes(key) ? 'number' : 'text'"
                :step="numberStep(key)"
                :required="required.includes(key)"
                :maxlength="key === 'title' ? 100 : undefined"
                :placeholder="key === 'coverImage' ? 'https://' : undefined"
                :disabled="busy"
              />
            </div>
          </template>
        </div>
      </UiDescGroup>
    </form>

    <template #footer>
      <div v-if="error" class="editor-error" role="alert">{{ error }}</div>
      <UiButton variant="secondary" type="button" :disabled="busy" @click="emit('close')"
        >取消</UiButton
      >
      <UiButton type="submit" form="house-editor-form" :loading="busy" :disabled="busy">
        {{ h.id ? '保存修改' : '保存为下架房源' }}
      </UiButton>
    </template>
  </UiDrawer>
</template>

<style scoped>
.editor-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: var(--space-2) var(--space-3);
  padding-top: var(--space-2);
}
.editor-field {
  display: grid;
  min-width: 0;
  gap: var(--space-1);
}
.editor-wide,
.editor-options {
  grid-column: 1 / -1;
}
.editor-field label,
.editor-options legend {
  padding: var(--space-0);
  margin: var(--space-0);
  color: var(--color-text-secondary);
  font: var(--font-medium) var(--text-sm) / var(--line-sm) var(--font-sans);
}
.editor-field label span {
  color: var(--color-danger-fg);
  margin-left: var(--space-1);
}
.editor-options {
  border: none;
  margin: var(--space-0);
  padding: var(--space-0);
  min-width: 0;
}
.editor-choices {
  display: flex;
  flex-wrap: wrap;
  gap: var(--space-2) var(--space-3);
  margin-top: var(--space-2);
}
.editor-upload {
  display: flex;
  align-items: center;
  gap: var(--space-3);
}
.editor-upload label {
  flex: none;
}
.editor-error {
  min-width: 0;
  margin-right: auto;
  padding: var(--space-2);
  background: var(--color-danger-bg);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-sm);
  color: var(--color-danger-fg);
}
</style>

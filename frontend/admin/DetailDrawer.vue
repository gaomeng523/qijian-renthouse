<script setup>
import { computed } from 'vue';
import {
  CalendarDays,
  FileText,
  House,
  List,
  Receipt,
  Settings,
  StickyNote,
  UserRound,
  Wallet,
  Wrench,
} from 'lucide-vue-next';
import { labels } from '../src/shared';
import { displayLabel, formatAmount } from './format';
import AiProfile from './AiProfile.vue';
import UiButton from './ui/UiButton.vue';
import UiDescGroup from './ui/UiDescGroup.vue';
import UiDrawer from './ui/UiDrawer.vue';
import UiStatusTag from './ui/UiStatusTag.vue';
import UiTextarea from './ui/UiTextarea.vue';
import { statusTone } from './ui/status';

const props = defineProps({
  kind: { type: String, required: true },
  title: { type: String, required: true },
  record: { type: Object, required: true },
  fields: { type: Object, required: true },
  statusText: String,
  busy: Boolean,
  error: String,
});
const note = defineModel('note', { type: String, required: true });
defineEmits(['close', 'update-status']);

const layouts = {
  argument: {
    subtitle: ['name', 'configKey'],
    sections: [
      ['参数信息', Settings, ['name', 'configKey', 'value', 'configValue', 'remark', 'createTime']],
    ],
  },
  appointment: {
    subtitle: ['houseTitle'],
    sections: [
      ['预约信息', CalendarDays, ['appointTime', 'createTime', 'remark']],
      ['预约人', UserRound, ['userName', 'userPhone']],
      ['房源', House, ['houseTitle', 'houseId']],
    ],
  },
  tenant: {
    subtitle: ['nickName', 'userId'],
    sections: [['基本信息', UserRound, ['nickName', 'phoneNumber', 'userId']]],
  },
  rental: {
    subtitle: ['orderNo'],
    sections: [
      ['订单信息', FileText, ['createTime']],
      ['租客信息', UserRound, ['tenantName', 'tenantPhone']],
      ['房源信息', House, ['houseTitle', 'houseId', 'houseAddress']],
      [
        '租期与费用',
        CalendarDays,
        ['startDate', 'endDate', 'leaseMonths', 'monthlyRent', 'deposit', 'totalAmount', 'payTime'],
      ],
      ['备注', StickyNote, ['contractRemark', 'remark']],
    ],
  },
  bill: {
    subtitle: ['billTitle', 'orderNo'],
    sections: [
      ['账单信息', Receipt, ['billTitle', 'periodNo', 'orderNo', 'createTime']],
      ['金额与支付', Wallet, ['amount', 'dueDate', 'payTime']],
    ],
  },
  repair: {
    subtitle: ['title'],
    sections: [
      ['工单信息', FileText, ['type', 'userName', 'createTime', 'content']],
      ['处理', Wrench, ['handleRemark']],
    ],
  },
};
const repairActions = [
  ['REJECTED', 'danger-outline'],
  ['PROCESSING', 'secondary'],
  ['RESOLVED', 'primary'],
];
const layout = computed(() => layouts[props.kind]);
const subtitleKey = computed(() =>
  layout.value.subtitle.find((key) => props.record[key] != null && props.record[key] !== ''),
);
const detailLabels = {
  userId: '用户编号',
  tenantId: '租客编号',
  handleRemark: '已有处理意见',
  value: '参数值',
  configValue: '配置值',
};

function describe(key) {
  let value = props.record[key];
  const numeric = ['monthlyRent', 'deposit', 'totalAmount', 'amount'].includes(key);
  if (value != null && value !== '') {
    if (key === 'type') value = labels[value] ?? value;
    if (numeric) value = formatAmount(value);
  }
  return {
    key,
    value,
    numeric,
    mono: key === 'orderNo' || key === 'configKey' || key.endsWith('Id'),
    label: displayLabel(detailLabels[key] ?? props.fields[key] ?? key),
  };
}

const groups = computed(() => {
  const { sections } = layout.value;
  const known = new Set([
    'status',
    subtitleKey.value,
    'id',
    'orderId',
    ...sections.flatMap(([, , keys]) => keys),
  ]);
  const extra = Object.keys(props.record).filter((key) => !known.has(key));
  return [...sections, ['其他', List, extra]].map(([title, icon, keys]) => ({
    title,
    icon,
    items: keys.filter((key) => key !== subtitleKey.value).map(describe),
    editNote: props.kind === 'repair' && keys.includes('handleRemark'),
  }));
});
</script>

<template>
  <UiDrawer
    open
    :title="title"
    :subtitle="subtitleKey && record[subtitleKey]"
    :mono-subtitle="['orderNo', 'userId', 'configKey'].includes(subtitleKey)"
    :busy="busy"
    @close="$emit('close')"
  >
    <template #header-extra>
      <UiStatusTag v-if="record.status" :tone="statusTone(record.status)" dot>
        {{ statusText }}
      </UiStatusTag>
    </template>
    <div v-if="error" class="ui-detail-error" role="alert">{{ error }}</div>
    <UiDescGroup
      v-for="group in groups"
      :key="group.title"
      :title="group.title"
      :items="group.items"
    >
      <template #icon><component :is="group.icon" aria-hidden="true" /></template>
      <template v-if="group.editNote" #default>
        <label class="ui-note-label" for="repair-note">处理意见</label>
        <UiTextarea id="repair-note" v-model="note" :disabled="busy" placeholder="填写处理意见" />
      </template>
    </UiDescGroup>
    <AiProfile v-if="kind === 'tenant'" class="ui-tenant-profile" :user-id="record.userId" />
    <template #footer>
      <template v-if="kind === 'appointment' && ['PENDING', 'CONFIRMED'].includes(record.status)">
        <UiButton variant="secondary" :disabled="busy" @click="$emit('update-status', 'CANCELLED')"
          >取消预约</UiButton
        >
        <UiButton
          :disabled="busy"
          @click="$emit('update-status', record.status === 'PENDING' ? 'CONFIRMED' : 'COMPLETED')"
        >
          {{ record.status === 'PENDING' ? '确认预约' : '完成看房' }}
        </UiButton>
      </template>
      <template v-else-if="kind === 'repair'">
        <UiButton
          v-for="[status, variant] in repairActions"
          :key="status"
          :variant="variant"
          :disabled="busy"
          @click="$emit('update-status', status)"
          >{{ labels[status] }}</UiButton
        >
      </template>
      <UiButton v-else variant="secondary" :disabled="busy" @click="$emit('close')">关闭</UiButton>
    </template>
  </UiDrawer>
</template>

<style scoped>
.ui-tenant-profile {
  margin-bottom: var(--space-3);
}
.ui-detail-error {
  margin-top: var(--space-3);
  padding: var(--space-2) var(--space-3);
  color: var(--color-danger-fg);
  background: var(--color-danger-bg);
  border: 1px solid var(--color-danger-border);
  border-radius: var(--radius-sm);
}
.ui-note-label {
  display: block;
  margin: var(--space-0) var(--space-0) var(--space-2);
  color: var(--color-text-secondary);
}
.ui-group :deep(dl + .ui-note-label) {
  margin-top: var(--space-3);
}
</style>

<script setup>
import { ref, computed } from 'vue';
import { PanelRightOpen, Plus, FileText } from 'lucide-vue-next';
import { labels } from '../../src/shared';
import { statusTone } from './status';
import UiButton from './UiButton.vue';
import UiStatusTag from './UiStatusTag.vue';
import UiTabs from './UiTabs.vue';
import UiTable from './UiTable.vue';
import UiDrawer from './UiDrawer.vue';
import UiDescGroup from './UiDescGroup.vue';
import UiCheckbox from './UiCheckbox.vue';
import UiSelect from './UiSelect.vue';
import UiFileInput from './UiFileInput.vue';

const buttons = [
  ['primary', '新增'],
  ['secondary', '取消'],
  ['ghost', '重置'],
  ['link', '查看详情'],
  ['danger', '删除'],
];
const statuses = ['ACTIVE', 'PENDING_PAY', 'REJECTED', 'COMPLETED', 'CANCELLED'];
const columns = [
  { key: 'id', label: '订单编号', width: '18%' },
  { key: 'house', label: '房源' },
  { key: 'rent', label: '月租', align: 'right', width: 144 },
  { key: 'status', label: '当前状态', align: 'center', width: 168 },
];
const rows = [
  { id: 'RH202601', house: '桂花里 · 朝南一居室', rent: '¥3,600', status: 'ACTIVE' },
  { id: 'RH202602', house: '湖滨公寓 · 两室一厅', rent: '¥5,200', status: 'PENDING_PAY' },
  { id: 'RH202603', house: '云栖花园 · 精装单间', rent: '¥2,800', status: 'ACTIVE' },
];
const tabs = ['', 'ACTIVE', 'PENDING_PAY', 'CANCELLED'].map((value) => ({
  label: labels[value] || '全部',
  value,
  count: rows.filter((row) => !value || row.status === value).length,
}));
const tab = ref('');
const filtered = computed(() => rows.filter((row) => !tab.value || row.status === tab.value));
const selected = ref(null);
const loading = ref(false);
const choices = ref(['rent']);
const city = ref('杭州');
</script>

<template>
  <div class="ui-preview">
    <div class="ui-page">
      <div class="ui-row ui-heading">
        <div>
          <div class="ui-caption">栖间 · 运营中心</div>
          <h1>组件预览</h1>
        </div>
        <UiButton @click="selected = rows[0]"
          ><template #icon><PanelRightOpen /></template>打开示例抽屉</UiButton
        >
      </div>
      <section>
        <h2>按钮</h2>
        <div class="ui-scroll">
          <div class="ui-matrix">
            <div></div>
            <span v-for="[variant, label] in buttons" :key="variant">{{ variant }}</span>
            <template v-for="size in ['md', 'sm']" :key="size">
              <template v-for="state in ['默认', '禁用', '加载']" :key="state">
                <span>{{ size === 'md' ? '中' : '小' }} · {{ state }}</span>
                <UiButton
                  v-for="[variant, label] in buttons"
                  :key="variant"
                  :size="size"
                  :variant="variant"
                  :disabled="state === '禁用'"
                  :loading="state === '加载'"
                >
                  <template v-if="variant === 'primary'" #icon><Plus /></template>{{ label }}
                </UiButton>
              </template>
            </template>
          </div>
        </div>
      </section>
      <section>
        <h2>状态标签</h2>
        <div class="ui-row ui-tones">
          <div v-for="status in statuses" :key="status" class="ui-row">
            <UiStatusTag :tone="statusTone(status)" dot>{{ labels[status] }}</UiStatusTag>
            <span class="ui-caption">{{ statusTone(status) }}</span>
          </div>
        </div>
      </section>
      <section>
        <div class="ui-row ui-heading">
          <h2>标签页与表格</h2>
          <UiCheckbox v-model="loading">模拟加载</UiCheckbox>
        </div>
        <UiTabs v-model="tab" :items="tabs" aria-label="订单筛选" />
        <UiTable :columns="columns" :rows="filtered" :loading="loading" empty-text="暂无匹配订单">
          <template #cell-status="{ value }"
            ><UiStatusTag :tone="statusTone(value)">{{ labels[value] }}</UiStatusTag></template
          >
          <template #actions="{ row }"
            ><UiButton variant="link" size="sm" @click="selected = row">详情</UiButton></template
          >
        </UiTable>
      </section>
      <section>
        <div class="ui-row ui-heading">
          <h2>表单控件</h2>
          <span class="ui-caption">按 Tab 键查看焦点样式</span>
        </div>
        <div class="ui-controls">
          <div class="ui-stack">
            <h3>复选框</h3>
            <div class="ui-row">
              <UiCheckbox v-model="choices" value="rent">月租</UiCheckbox>
              <UiCheckbox v-model="choices" value="deposit">押金</UiCheckbox>
            </div>
            <div class="ui-row">
              <UiCheckbox disabled :model-value="true">月租</UiCheckbox>
              <UiCheckbox disabled>押金</UiCheckbox>
            </div>
          </div>
          <div class="ui-stack">
            <h3>城市</h3>
            <UiSelect v-model="city" aria-label="城市"
              ><option>杭州</option>
              <option>上海</option></UiSelect
            >
            <UiSelect disabled model-value="" aria-label="城市（禁用）">
              <option value="">请选择城市</option>
            </UiSelect>
          </div>
          <div class="ui-stack">
            <h3>附件</h3>
            <UiFileInput accept=".pdf" hint="支持 PDF 文件" />
            <UiFileInput disabled />
          </div>
        </div>
      </section>
    </div>
    <UiDrawer :open="!!selected" title="订单示例" :subtitle="selected?.id" @close="selected = null">
      <template #header-extra
        ><UiStatusTag :tone="statusTone(selected.status)" dot>{{
          labels[selected.status]
        }}</UiStatusTag></template
      >
      <UiDescGroup
        title="订单信息"
        :items="[
          { label: '订单编号', value: selected.id, mono: true },
          { label: '房源', value: selected.house },
          { label: '月租', value: selected.rent, numeric: true },
        ]"
        ><template #icon><FileText /></template
      ></UiDescGroup>
      <template #footer
        ><UiButton variant="secondary" @click="selected = null">关闭</UiButton></template
      >
    </UiDrawer>
  </div>
</template>

<style scoped>
.ui-preview {
  min-height: 100vh;
  background: var(--color-bg);
  color: var(--color-text);
  padding: var(--space-6) var(--space-4);
  font: var(--font-regular) var(--text-md) / var(--line-md) var(--font-sans);
}
.ui-page {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--space-3);
  max-width: 1040px;
  margin: var(--space-0) auto;
}
.ui-row {
  display: flex;
  gap: var(--space-3);
  align-items: center;
  flex-wrap: wrap;
}
.ui-heading,
.ui-tones {
  justify-content: space-between;
}
.ui-heading,
.ui-tones .ui-row {
  gap: var(--space-2);
}
.ui-page h1,
.ui-page h2,
.ui-page h3 {
  margin: var(--space-0);
  letter-spacing: normal;
  font: var(--font-semibold) var(--heading-lg) / var(--line-heading-lg) var(--font-sans);
}
.ui-page h2 {
  font-size: var(--heading-sm);
  line-height: var(--line-heading-sm);
}
.ui-page h3 {
  font: inherit;
  color: var(--color-text-secondary);
}
.ui-page section {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: var(--space-3);
  padding: var(--space-4) var(--space-5);
  background: var(--color-surface);
  border-radius: var(--radius-lg);
  border: 1px solid var(--color-border);
}
.ui-caption,
.ui-matrix > span {
  color: var(--color-text-tertiary);
  font-size: var(--text-sm);
}
.ui-scroll {
  overflow: auto;
  padding: var(--space-1);
}
.ui-matrix {
  display: grid;
  grid-template-columns: auto repeat(5, minmax(120px, 1fr));
  gap: var(--space-2) var(--space-3);
  place-items: center;
  white-space: nowrap;
}
.ui-controls {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(208px, 1fr));
  gap: var(--space-5);
}
.ui-stack {
  display: grid;
  grid-template-rows: auto var(--control-md) var(--control-md);
  align-items: center;
  gap: var(--space-3);
}
</style>

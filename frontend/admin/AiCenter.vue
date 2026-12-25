<script setup>
import { ref, computed, onMounted } from 'vue';
import { RefreshCw, Plus, Search, Database } from 'lucide-vue-next';
import UiButton from './ui/UiButton.vue';
import UiDescGroup from './ui/UiDescGroup.vue';
import UiDrawer from './ui/UiDrawer.vue';
import UiInput from './ui/UiInput.vue';
import UiSelect from './ui/UiSelect.vue';
import UiStatusTag from './ui/UiStatusTag.vue';
import UiTable from './ui/UiTable.vue';
import UiTabs from './ui/UiTabs.vue';
import UiTextarea from './ui/UiTextarea.vue';
import AiMonitor from './AiMonitor.vue';
import { api } from './api';
import { query } from '../src/shared';
const tabs = ['监控看板', '知识库与索引', 'RAG 召回调试'].map((label, value) => ({ label, value }));
const tones = { SUCCESS: 'success', FALLBACK: 'warning', ERROR: 'danger' };
const logColumns = [
  { key: 'createTime', label: '调用时间', width: 120 },
  { key: 'userId', label: '用户 ID' },
  { key: 'scene', label: '场景', width: 104 },
  { key: 'ttftMs', label: '首字 / 总耗时 ms', align: 'right' },
  { key: 'totalTokens', label: 'Tokens', align: 'right' },
  { key: 'toolsCalled', label: '工具' },
  { key: 'ragHitCount', label: '命中', align: 'right' },
  { key: 'status', label: '状态' },
];
const docColumns = [
  { key: 'title', label: '标题' },
  { key: 'category', label: '分类', width: 112 },
  { key: 'chunkCount', label: '切片数', align: 'right', width: 96 },
  { key: 'status', label: '状态', width: 96 },
  { key: 'updateTime', label: '更新时间', width: 192 },
];
const hitColumns = [
  { key: 'finalRank', label: '最终名次' },
  { key: 'docTitle', label: '文档与切片', width: '36%' },
  { key: 'vectorScore', label: '向量得分 / 名次' },
  { key: 'keywordScore', label: '关键词 / 名次' },
  { key: 'rrfScore', label: 'RRF / 名次' },
  { key: 'rerankScore', label: 'Rerank 得分' },
  { key: 'rankChange', label: '变化' },
];
const scenes = {
  CHAT_GUIDE: '找房导购',
  CONTRACT_RAG: '合同问答',
  PROFILE_EXTRACT: '画像抽取',
  RAG_DEBUG: '召回调试',
};
const codes = { SUCCESS: '成功', FALLBACK: '降级', ERROR: '失败' };
const categories = {
  RULE: '租务规则',
  DEPOSIT: '押金退租',
  REPAIR: '维修权责',
  BILL: '账单费用',
  CONTRACT: '合同风险',
};
const details = {
  traceId: '追踪号',
  sessionId: '会话编号',
  userId: '用户编号',
  scene: '调用场景',
  modelName: '模型',
  status: '状态',
  createTime: '调用时间',
  ttftMs: '首字耗时 ms',
  totalLatencyMs: '总耗时 ms',
  promptTokens: '输入 Tokens',
  completionTokens: '输出 Tokens',
  totalTokens: '合计 Tokens',
  estimatedCost: '预估费用 ¥',
  toolsCalled: '工具调用',
  ragHitCount: '召回切片数',
  errorMsg: '异常摘要',
};
function fieldValue(key, value) {
  if (value == null || value === '') return '—';
  if (key === 'estimatedCost') return Number(value).toFixed(6);
  if (key === 'scene') return scenes[value] || value;
  if (key === 'status') return codes[value] || value;
  return value;
}
const groups = {
  链路与身份: ['traceId', 'sessionId', 'userId', 'scene', 'modelName', 'status', 'createTime'],
  '耗时与 Token 账单': [
    'ttftMs',
    'totalLatencyMs',
    'promptTokens',
    'completionTokens',
    'totalTokens',
    'estimatedCost',
  ],
  工具与检索状态: ['toolsCalled', 'ragHitCount', 'errorMsg'],
};
const examples = {
  提前退租违约金: '提前退租需要支付多少违约金，押金能退吗？',
  中介代签留痕: '中介代签租房合同，需要核对哪些授权材料并留痕？',
  空调自然老化维修: '空调自然老化导致故障，维修费用由谁承担？',
  中途换电表计费: '租期中途更换电表，新旧电表读数如何计费？',
};
const tab = ref(0),
  stats = ref(),
  index = ref(),
  result = ref(),
  selected = ref(),
  draft = ref(),
  rows = ref([]),
  page = ref(1),
  count = ref(0);
const filter = ref({ scene: '', status: '', userId: '', keyword: '' }),
  applied = ref({}),
  question = ref('住了一半不想租了，押金怎么退？'),
  topK = ref(4);
const busy = ref(false),
  error = ref(''),
  notice = ref('');
const syncRate = computed(() => {
  const { upCount, pointCount } = index.value;
  if (pointCount == null || !upCount) return null;
  return Math.round((pointCount / upCount) * 1000) / 10;
});
const pages = computed(() => Math.max(1, Math.ceil(count.value / 10)));
const score = (n) => (n == null ? '—' : Number(n).toFixed(4));
const call = (path, data, method) => api('/ai/admin/' + path, data, method);
async function run(fn) {
  if (busy.value) return;
  busy.value = true;
  error.value = notice.value = '';
  try {
    await fn();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function load(n = 1) {
  if (tab.value === 2) return;
  const monitor = tab.value === 0;
  const [info, data] = await Promise.all([
    call(monitor ? 'monitor/overview' : 'house-index/status'),
    call(
      (monitor ? 'monitor/logs?' : 'knowledge/list?') +
        query({ pageNo: n, pageSize: 10, ...(monitor ? applied.value : {}) }),
    ),
  ]);
  if (!data.list.length && n > 1) return load(n - 1);
  if (monitor) stats.value = info;
  else index.value = info;
  rows.value = data.list;
  count.value = data.totals;
  page.value = n;
}
function change(i) {
  if (busy.value) return;
  tab.value = i;
  rows.value = [];
  count.value = 0;
  page.value = 1;
  run(() => load());
}
function search() {
  applied.value = { ...filter.value };
  run(() => load());
}
function write(path, label, data = {}, method = 'POST') {
  if (method === 'DELETE' && !confirm('删除此文档及其切片？')) return;
  if (path.includes('rebuild') && !confirm('确认重新同步全部上架房源？')) return;
  run(async () => {
    const value = await call(path, method === 'DELETE' ? undefined : data, method);
    draft.value = null;
    notice.value =
      label +
      (path.endsWith('rebuild')
        ? '，写入 ' + value + ' 套'
        : path.endsWith('init')
          ? '，新增 ' + value + ' 篇'
          : '');
    await load(page.value);
  });
}
function edit(row = {}) {
  const { id, title = '', markdownContent = '', category = 'RULE', status = 1 } = row;
  draft.value = { id, title, markdownContent, category, status: Number(status) };
  error.value = notice.value = '';
}
function closeDraft() {
  draft.value = null;
  error.value = '';
}
function traceItems(fields) {
  return fields.map((key) => ({
    key,
    label: details[key],
    value: fieldValue(key, selected.value[key]),
    mono: key === 'traceId',
  }));
}
function fillExample(value) {
  question.value = value;
  result.value = null;
}
function test() {
  run(async () => {
    result.value = null;
    result.value = await call('knowledge/debug-retrieve', {
      query: question.value.trim(),
      topK: topK.value,
    });
  });
}
onMounted(() => change(0));
</script>
<template>
  <section class="center">
    <div class="toolbar">
      <UiTabs
        :model-value="tab"
        :items="tabs"
        panel-id="ai-panel"
        aria-label="AI 中心"
        :disabled="busy"
        @activate="change"
      />
      <UiButton
        v-if="tab !== 2"
        variant="secondary"
        :disabled="busy"
        @click="run(() => load(page))"
      >
        <template #icon><RefreshCw /></template>刷新
      </UiButton>
    </div>
    <div id="ai-panel" role="tabpanel" :aria-labelledby="'ai-panel-tab-' + tab" tabindex="0">
      <p v-if="busy">正在处理…</p>
      <p v-if="error && !draft && (tab === 2 || rows.length)" class="error" role="alert">
        {{ error }}
      </p>
      <p v-if="notice" class="success">{{ notice }}</p>
      <AiMonitor v-if="!tab && stats" :stats="stats" :scenes="scenes" />
      <div class="panel index line" v-if="tab === 1 && index">
        <div>
          <div class="inline">
            <Database /><b>房源向量索引</b>
            <UiStatusTag dot :tone="index.qdrantOnline ? 'success' : 'danger'"
              >Qdrant {{ index.qdrantOnline ? '在线' : '离线' }}</UiStatusTag
            >
          </div>
          <p>最近同步　{{ index.lastSyncTime || '暂无' }}</p>
        </div>
        <div>
          上架房源<strong>{{ index.upCount }}</strong>
        </div>
        <div>
          向量点数<strong>{{ index.pointCount }}</strong>
        </div>
        <div class="sync">
          <div class="line">
            点数 / 上架房源<b>{{ syncRate == null ? '—' : syncRate + '%' }}</b>
          </div>
          <div class="meter"><div :style="{ width: Math.min(100, syncRate || 0) + '%' }" /></div>
          <small v-if="index.pointCount !== index.upCount">数量不一致，请核对索引</small>
        </div>
        <UiButton
          variant="secondary"
          :disabled="busy"
          @click="write('house-index/rebuild', '重建完成')"
        >
          <template #icon><RefreshCw /></template>一键全量重建房源向量
        </UiButton>
      </div>
      <div class="panel" v-if="tab !== 2">
        <div v-if="tab === 0" class="toolbar">
          <h3>调用流水</h3>
          <form class="filters" @submit.prevent="search">
            <UiSelect aria-label="场景" v-model="filter.scene">
              <option value="">全部场景</option>
              <option v-for="(v, k) in scenes" :key="k" :value="k">{{ v }}</option>
            </UiSelect>
            <UiSelect aria-label="状态" v-model="filter.status">
              <option value="">全部状态</option>
              <option v-for="(v, k) in codes" :key="k" :value="k">{{ v }}</option>
            </UiSelect>
            <UiInput
              aria-label="用户 ID"
              placeholder="用户 ID"
              pattern="[0-9]+"
              v-model.trim="filter.userId"
            />
            <UiInput
              aria-label="追踪号、工具或模型"
              placeholder="追踪号、工具或模型"
              maxlength="100"
              v-model="filter.keyword"
            />
            <UiButton type="submit" :disabled="busy"
              ><template #icon><Search /></template>查询</UiButton
            >
          </form>
        </div>
        <div v-else class="toolbar">
          <h3>租务知识库</h3>
          <div class="inline">
            <UiButton
              variant="secondary"
              :disabled="busy"
              @click="write('knowledge/init', '初始化完成')"
              >一键初始化默认知识库</UiButton
            >
            <UiButton @click="edit()" :disabled="busy"
              ><template #icon><Plus /></template>新增文档</UiButton
            >
          </div>
        </div>
        <UiTable
          :columns="tab === 0 ? logColumns : docColumns"
          :rows="rows"
          :class="{ logs: tab === 0 }"
          :loading="busy && !rows.length"
          :error="error"
          empty-text="暂无记录"
          @row-click="tab === 0 && (selected = $event)"
          @retry="run(() => load(page))"
        >
          <template #cell-userId="{ value }">{{ value || '访客' }}</template>
          <template #cell-scene="{ value }">{{ scenes[value] || value }}</template>
          <template #cell-ttftMs="{ row }"
            >{{ row.ttftMs ?? '—' }} / {{ row.totalLatencyMs }}</template
          >
          <template #cell-toolsCalled="{ value }">{{ value || '—' }}</template>
          <template #cell-category="{ value }">{{ categories[value] || value }}</template>
          <template #cell-status="{ value }">
            <UiStatusTag v-if="tab === 0" :tone="tones[value]" dot>{{
              codes[value] || value
            }}</UiStatusTag>
            <UiStatusTag v-else :tone="Number(value) ? 'success' : 'neutral'">{{
              Number(value) ? '启用' : '停用'
            }}</UiStatusTag>
          </template>
          <template #actions="{ row }">
            <UiButton v-if="tab === 0" variant="link" size="sm" @click="selected = row"
              >详情</UiButton
            >
            <div v-else class="inline row-actions">
              <UiButton variant="link" size="sm" @click="edit(row)" :disabled="busy">编辑</UiButton>
              <UiButton
                variant="danger-outline"
                size="sm"
                :disabled="busy"
                @click="write('knowledge/' + row.id, '文档已删除', undefined, 'DELETE')"
                >删除</UiButton
              >
            </div>
          </template>
        </UiTable>
        <div class="line pager" v-if="rows.length || (!error && !busy)">
          共 {{ count }} 条记录
          <div class="inline">
            <UiButton
              variant="secondary"
              size="sm"
              :disabled="busy || page <= 1"
              @click="run(() => load(page - 1))"
              >上一页</UiButton
            >
            {{ page }} / {{ pages }}
            <UiButton
              variant="secondary"
              size="sm"
              :disabled="busy || page >= pages"
              @click="run(() => load(page + 1))"
              >下一页</UiButton
            >
          </div>
        </div>
      </div>
      <template v-else>
        <div class="panel tester">
          <form class="line" @submit.prevent="test">
            <label class="grow"
              >测试问题<UiInput
                required
                maxlength="512"
                v-model="question"
                :disabled="busy"
                @input="result = null"
                placeholder="输入租务问题"
            /></label>
            <label
              >Top-K<UiInput
                type="number"
                required
                min="1"
                max="20"
                v-model.number="topK"
                :disabled="busy"
                @input="result = null"
            /></label>
            <UiButton type="submit" :disabled="busy || !question.trim()"
              ><template #icon><Search /></template>测试检索</UiButton
            >
          </form>
          <div class="examples inline">
            <small>试试这些问题</small>
            <UiButton
              v-for="(value, label) in examples"
              :key="label"
              variant="secondary"
              size="sm"
              :disabled="busy"
              @click="fillExample(value)"
            >
              {{ label }}
            </UiButton>
          </div>
        </div>
        <div class="panel matches" v-if="result">
          <div class="toolbar">
            <h3>命中 {{ result.hits.length }} / {{ result.candidateCount }} 个候选切片</h3>
            <div class="inline">
              检索总耗时 <b>{{ result.elapsedMs }} ms</b>
              <template v-if="result.rerankElapsedMs != null"
                >重排 <b>{{ result.rerankElapsedMs }} ms</b></template
              >
              <UiStatusTag :tone="result.denseAvailable ? 'info' : 'neutral'"
                >稠密向量{{ result.denseAvailable ? '启用' : '未启用' }}</UiStatusTag
              >
              <UiStatusTag :tone="result.reranked ? 'success' : 'neutral'">{{
                result.reranked ? '已完成 Rerank' : '未重排'
              }}</UiStatusTag>
            </div>
          </div>
          <UiTable
            :columns="hitColumns"
            :rows="result.hits"
            row-key="chunkId"
            empty-text="未召回切片，请检查知识库与文档状态"
          >
            <template #cell-finalRank="{ value }"
              ><b>#{{ value }}</b></template
            >
            <template #cell-docTitle="{ row }">
              <div class="chunk">
                <b>{{ row.docTitle }}</b>
                <p>{{ row.sectionPath }}</p>
                {{ row.content }}
              </div>
            </template>
            <template #cell-vectorScore="{ row }"
              >{{ score(row.vectorScore) }} / {{ row.vectorRank ?? '—' }}</template
            >
            <template #cell-keywordScore="{ row }"
              >{{ score(row.keywordScore) }} / {{ row.keywordRank ?? '—' }}</template
            >
            <template #cell-rrfScore="{ row }"
              >{{ score(row.rrfScore) }} / {{ row.rrfRank ?? '—' }}</template
            >
            <template #cell-rerankScore="{ value }">
              <b>{{ score(value) }}</b>
              <div v-if="value != null" class="meter">
                <div :style="{ width: Math.max(0, Math.min(100, value * 100)) + '%' }" />
              </div>
            </template>
            <template #cell-rankChange="{ value }">
              <UiStatusTag :tone="value > 0 ? 'success' : value < 0 ? 'danger' : 'neutral'">{{
                value ? (value > 0 ? '↑ +' : '↓ ') + value : '持平'
              }}</UiStatusTag>
            </template>
          </UiTable>
        </div>
      </template>
    </div>
    <UiDrawer v-if="selected" open title="调用详情" @close="selected = null">
      <template #header-extra
        ><UiStatusTag :tone="tones[selected.status]">{{
          codes[selected.status]
        }}</UiStatusTag></template
      >
      <UiDescGroup
        v-for="(fields, name) in groups"
        :key="name"
        :title="name"
        :items="traceItems(fields)"
      />
      <template #footer
        ><UiButton variant="secondary" @click="selected = null">关闭</UiButton></template
      >
    </UiDrawer>
    <UiDrawer
      v-if="draft"
      open
      :busy="busy"
      :title="draft.id ? '编辑文档' : '新增文档'"
      @close="closeDraft"
    >
      <form
        id="knowledge-form"
        @submit.prevent="write('knowledge/save', '文档已保存并重新切片', draft)"
      >
        <UiDescGroup title="文档信息">
          <label>标题<UiInput v-model.trim="draft.title" required maxlength="120" /></label>
          <div class="fields">
            <label
              >分类<UiSelect v-model="draft.category">
                <option v-for="(v, k) in categories" :key="k" :value="k">{{ v }}</option>
              </UiSelect></label
            >
            <label
              >状态<UiSelect v-model="draft.status">
                <option :value="1">启用</option>
                <option :value="0">停用</option>
              </UiSelect></label
            >
          </div>
        </UiDescGroup>
        <UiDescGroup title="Markdown 正文">
          <UiTextarea
            v-model="draft.markdownContent"
            aria-label="Markdown 正文"
            required
            rows="18"
            placeholder="## 章节标题"
          />
        </UiDescGroup>
      </form>
      <template #footer>
        <span v-if="error" class="error" role="alert">{{ error }}</span>
        <UiButton variant="secondary" :disabled="busy" @click="closeDraft">取消</UiButton>
        <UiButton
          form="knowledge-form"
          type="submit"
          :loading="busy"
          :disabled="!draft.markdownContent.trim()"
          >保存并重新切片</UiButton
        >
      </template>
    </UiDrawer>
  </section>
</template>
<style scoped>
.toolbar,
.line,
.inline {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--space-3);
  flex-wrap: wrap;
}
.toolbar {
  margin-bottom: var(--space-3);
}
.inline {
  gap: var(--space-2);
  justify-content: flex-start;
}
.inline svg {
  width: var(--space-3);
  height: var(--space-3);
}
h3 {
  margin: 0;
  font-size: var(--text-lg);
}
.panel {
  padding: var(--space-4);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: var(--radius-lg);
  margin-bottom: var(--space-3);
}
.index p,
.chunk p {
  color: var(--color-text-secondary);
  margin: var(--space-1) 0;
}
.index strong {
  display: block;
  font-size: var(--heading-lg);
  line-height: var(--line-heading-lg);
}
.sync {
  min-width: 160px;
  flex: 1;
  max-width: 280px;
}
.sync small {
  color: var(--color-warning-fg);
}
.meter {
  height: var(--space-2);
  border-radius: var(--radius-sm);
  overflow: hidden;
  margin-top: var(--space-2);
  background: var(--gray-100);
}
.meter div {
  height: 100%;
  background: var(--color-info-fg);
}
.filters {
  display: grid;
  grid-template-columns: 136px 120px 104px minmax(176px, 1fr) auto;
  gap: var(--space-2);
}

.panel .inline.row-actions {
  flex-wrap: nowrap;
}
.logs :deep(tbody tr) {
  cursor: pointer;
}
.pager,
.examples,
.fields {
  margin-top: var(--space-3);
}
.pager {
  color: var(--color-text-secondary);
}
.error {
  color: var(--color-danger-fg);
}
.success {
  color: var(--color-success-fg);
}
.tester form {
  align-items: end;
}
.grow {
  flex: 1;
}
.grow + label {
  width: 112px;
}
label {
  display: grid;
  gap: var(--space-2);
}
.chunk {
  white-space: pre-line;
}
.matches {
  --table-min-width: 1040px;
}
.fields {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: var(--space-3);
}
@media (max-width: 1160px) {
  .panel {
    padding: var(--space-3);
  }
}
</style>

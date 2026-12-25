<script setup>
import { computed } from 'vue';
import { Activity, Timer, Coins, Wrench, Wallet, ChartColumn, ChartPie } from 'lucide-vue-next';
const props = defineProps({ stats: Object, scenes: Object });
const num = (n) => (n == null ? '—' : Number(n).toLocaleString('zh-CN'));
const charts = computed(() =>
  [
    ['requests', '调用量', '次'],
    ['totalTokens', 'Token 用量', 'Tokens'],
  ].map(([key, title, unit]) => ({
    key,
    title,
    unit,
    max: Math.max(1, ...props.stats.trends.map((d) => d[key])),
  })),
);
const palette = [
  'var(--color-info-fg)',
  'var(--color-warning-fg)',
  'var(--color-success-fg)',
  'var(--gray-600)',
];
const distribution = computed(() => {
  const counts = props.stats.scenes;
  const total = Object.values(counts).reduce((sum, v) => sum + Number(v), 0);
  return Object.keys({ ...props.scenes, ...counts }).map((key, i) => {
    const count = Number(counts[key] || 0);
    return {
      key,
      name: props.scenes[key] || key,
      count,
      color: palette[i] || 'var(--gray-400)',
      share: total ? (100 * count) / total : 0,
    };
  });
});
</script>
<template>
  <div class="metrics">
    <article>
      <Activity />今日请求<strong>{{ num(stats.todayRequests) }}</strong
      ><small>累计 {{ num(stats.totalRequests) }} 次</small>
    </article>
    <article>
      <Coins />累计 Tokens<strong>{{ num(stats.totalTokens) }}</strong
      ><small>输入 {{ num(stats.promptTokens) }} · 输出 {{ num(stats.completionTokens) }}</small>
    </article>
    <article>
      <Timer />平均 TTFT<strong>{{ num(stats.avgTtftMs) }} <small>ms</small></strong
      ><small>平均总耗时 {{ num(stats.avgLatencyMs) }} ms</small>
    </article>
    <article>
      <Wrench />工具成功率<strong>{{
        stats.toolSuccessRate == null ? '—' : num(stats.toolSuccessRate) + '%'
      }}</strong
      ><small>调用 {{ num(stats.toolCount) }} 次 · 失败 {{ num(stats.failedTools) }} 次</small>
    </article>
  </div>
  <div class="distribution">
    <div class="panel split">
      <div class="line">
        <b><ChartPie />场景调用分布</b><small>累计 {{ num(stats.totalRequests) }} 次</small>
      </div>
      <div class="track">
        <div
          v-for="d in distribution"
          :key="d.key"
          :style="{ width: d.share + '%', background: d.color }"
          :title="d.name + ' ' + d.share.toFixed(1) + '%'"
        />
      </div>
      <div class="legend">
        <div v-for="d in distribution" :key="d.key">
          <i :style="{ background: d.color }" />{{ d.name }} <b>{{ num(d.count) }}</b>
          <small>{{ d.share.toFixed(1) }}%</small>
        </div>
      </div>
    </div>
    <div class="panel cost">
      <Wallet />累计预估费用<strong>¥ {{ Number(stats.estimatedCost || 0).toFixed(4) }}</strong>
    </div>
  </div>
  <div class="charts">
    <div class="panel" v-for="chart in charts" :key="chart.key">
      <div class="line">
        <b><ChartColumn />近 7 日{{ chart.title }}</b
        ><small>{{ chart.unit }}</small>
      </div>
      <div class="bars">
        <div
          v-for="day in stats.trends"
          :key="day.day"
          class="bar"
          :data-tip="day.day + ' · ' + num(day[chart.key]) + ' ' + chart.unit"
          tabindex="0"
        >
          {{ num(day[chart.key]) }}
          <div
            :style="{ height: 'calc(' + day[chart.key] / chart.max + ' * 2 * var(--space-6))' }"
          ></div>
          <small>{{
            day.day === stats.trends[stats.trends.length - 1].day ? '今日' : day.day.slice(5)
          }}</small>
        </div>
      </div>
    </div>
  </div>
</template>
<style scoped>
.metrics,
.distribution,
.charts {
  display: grid;
  gap: var(--space-3);
  margin-bottom: var(--space-3);
}
.metrics,
.distribution {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.split {
  grid-column: span 3;
}
.charts {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}
article,
.panel {
  border-radius: var(--radius-lg);
  padding: var(--space-3);
  border: 1px solid var(--color-border);
  background: var(--color-surface);
}
article,
.cost {
  color: var(--color-text-secondary);
  overflow-wrap: anywhere;
}
article > svg,
.cost > svg {
  float: right;
  width: var(--space-6);
  height: var(--space-6);
  padding: var(--space-2);
  border-radius: var(--radius-lg);
  color: var(--color-info-fg);
  background: var(--color-info-bg);
}
article:nth-child(2) > svg,
.cost > svg {
  color: var(--color-neutral-fg);
  background: var(--color-neutral-bg);
}
article:nth-child(3) > svg {
  color: var(--color-warning-fg);
  background: var(--color-warning-bg);
}
article:nth-child(4) > svg {
  color: var(--color-success-fg);
  background: var(--color-success-bg);
}
strong {
  display: block;
  margin: var(--space-1) 0;
  color: var(--color-text);
  font: var(--font-semibold) var(--heading-lg) / var(--line-heading-lg) var(--font-sans);
}
.cost strong {
  clear: both;
  margin-top: var(--space-4);
}
small {
  font-weight: var(--font-regular);
  line-height: var(--line-sm);
}
.line,
.track,
.legend,
.line b,
.legend div {
  display: flex;
  align-items: center;
}
.line,
.legend {
  justify-content: space-between;
  gap: var(--space-2);
  flex-wrap: wrap;
}
.line b {
  gap: var(--space-2);
  font-size: var(--text-lg);
}
.line svg {
  width: var(--space-3);
  height: var(--space-3);
  color: var(--color-text-secondary);
}
.track {
  background: var(--gray-100);
  border-radius: var(--radius-sm);
  overflow: hidden;
  margin: var(--space-3) 0;
  height: var(--space-2);
}
.track div {
  height: 100%;
  box-shadow: inset -2px 0 var(--color-surface);
}
.legend div {
  gap: var(--space-1);
  color: var(--color-text-secondary);
}
.legend b {
  color: var(--color-text);
}
i {
  width: var(--space-2);
  height: var(--space-2);
  border-radius: var(--radius-sm);
}
.bars {
  display: flex;
  align-items: end;
  height: 136px;
  background: repeating-linear-gradient(
    0deg,
    transparent 0 calc(var(--space-5) - 1px),
    var(--color-border) var(--space-5)
  );
  font-size: var(--text-sm);
  color: var(--color-text-secondary);
}
.bar {
  text-align: center;
  flex: 1;
  min-width: 0;
  position: relative;
  --series: var(--color-info-fg);
}
.bar:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
.bar div {
  background: color-mix(in srgb, var(--series) 55%, var(--color-surface));
  border-radius: var(--radius-sm) var(--radius-sm) 0 0;
  width: 44%;
  margin: var(--space-1) auto;
}
.panel:last-child .bar {
  --series: var(--color-warning-fg);
}
.bar:last-child div,
.bar:hover div,
.bar:focus div {
  background: var(--series);
}
.bar:last-child,
.bar:last-child small {
  color: var(--series);
  font-weight: var(--font-semibold);
}
.bar:hover:before,
.bar:focus:before {
  content: attr(data-tip);
  position: absolute;
  white-space: nowrap;
  color: var(--color-surface);
  background: var(--color-text);
  padding: var(--space-1) var(--space-2);
  bottom: 100%;
  left: 50%;
  transform: translateX(-50%);
  border-radius: var(--radius-sm);
  z-index: 1;
  font-weight: var(--font-regular);
}
.bar:first-child:before {
  left: 0;
  transform: none;
}
.bar:last-child:before {
  left: auto;
  right: 0;
  transform: none;
}
@media (max-width: 1160px) {
  .metrics strong {
    font-size: var(--heading-md);
  }
  .legend {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }
}
</style>

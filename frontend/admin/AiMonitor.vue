<script setup>
import { computed } from 'vue'
import { Activity, Timer, Coins, Wrench, Wallet, ChartColumn, ChartPie } from 'lucide-vue-next'
const props = defineProps({ stats: Object, scenes: Object })
const num = (n) => (n == null ? '—' : Number(n).toLocaleString('zh-CN'))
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
)
const palette = ['#00937c', '#ee895b', '#76b5e3', '#a597d9']
const distribution = computed(() => {
  const counts = props.stats.scenes
  const total = Object.values(counts).reduce((sum, v) => sum + Number(v), 0)
  return Object.keys({ ...props.scenes, ...counts }).map((key, i) => {
    const count = Number(counts[key] || 0)
    return {
      key,
      name: props.scenes[key] || key,
      count,
      color: palette[i] || '#8ba5a1',
      share: total ? (100 * count) / total : 0,
    }
  })
})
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
          <div :style="{ height: (day[chart.key] / chart.max) * 90 + 'px' }"></div>
          <small>{{
            day.day === stats.trends[stats.trends.length - 1].day ? '今日' : day.day.slice(5)
          }}</small>
        </div>
      </div>
    </div>
  </div>
</template>
<style scoped>
.metrics {
  margin-bottom: 16px;
}
article {
  position: relative;
  overflow: hidden;
  border-radius: 17px;
  padding: 17px 20px;
  background: linear-gradient(125deg, white 56%, var(--tint));
  color: #46615c;
  --accent: #008572;
  --tint: #e1f6ef;
}
article:nth-child(2) {
  --accent: #d66434;
  --tint: #fff1e7;
}
article:nth-child(3) {
  --accent: #4888bf;
  --tint: #e8f4ff;
}
article:nth-child(4) {
  --accent: #7967bd;
  --tint: #f0ecff;
}
article:before {
  content: '';
  position: absolute;
  top: 0;
  left: 20px;
  background: var(--accent);
  width: 36px;
  height: 3px;
  border-radius: 0 0 6px 6px;
}
.metrics article svg {
  float: right;
  margin: 0;
  padding: 10px;
  background: var(--tint);
  color: var(--accent);
}
small {
  font-size: 12px;
  font-weight: 400;
}
.metrics strong {
  margin: 3px 0;
  font-size: 28px;
  line-height: 1.4;
}
.distribution,
.charts {
  display: grid;
  gap: 16px;
  margin-bottom: 16px;
}
.distribution {
  grid-template-columns: minmax(0, 3.12fr) 1fr;
}
.split,
.charts .panel {
  padding: 16px 20px;
}
.line svg {
  color: var(--g);
}
.track,
.legend {
  display: flex;
}
.track {
  background: #edf3f1;
  border-radius: 12px;
  overflow: hidden;
  margin: 13px 0 10px;
  height: 12px;
}
.track div {
  box-shadow: inset -2px 0 white;
}
.legend {
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 6px;
  font-size: 13px;
  color: #48615b;
}
.legend b {
  color: #192f2d;
  margin: 0 4px;
}
i {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 3px;
  margin-right: 7px;
}
.cost {
  background:
    radial-gradient(
      circle at 105% 115%,
      #ffffff12 30%,
      transparent 30% 40%,
      #ffffff0e 40% 41%,
      transparent 41%
    ),
    linear-gradient(125deg, #055a4c, #00937c);
  color: white;
  border: none;
  display: flex;
  flex-direction: column;
  justify-content: center;
  position: relative;
}
.cost svg {
  position: absolute;
  right: 20px;
  top: 22px;
  color: #a1f4e1;
}
.cost strong {
  font-size: 28px;
  margin-top: 5px;
}
.charts {
  grid-template-columns: 1fr 1fr;
}
.bars {
  display: flex;
  align-items: end;
  height: 145px;
  background: repeating-linear-gradient(0deg, transparent 0 33px, #e5eeeb 34px);
  font-size: 12px;
  color: #45615d;
}
.bar {
  text-align: center;
  flex: 1;
  position: relative;
  outline-color: var(--g);
}
.bar div {
  background: linear-gradient(#69cfba, #c6ede4);
  border-radius: 7px 7px 2px 2px;
  width: 44%;
  margin: 5px auto;
  transition: filter 0.18s;
}
.bar:last-child div {
  background: linear-gradient(#19ad93, #008572);
}
.bar:last-child,
.bar:last-child small {
  color: #007463;
  font-weight: bold;
}
.panel:last-child .bar div {
  background: linear-gradient(#ffa67e, #ffe6d6);
}
.panel:last-child .bar:last-child div {
  background: linear-gradient(#fc9464, #e0683b);
}
.panel:last-child .bar:last-child,
.panel:last-child .bar:last-child small,
.charts .panel:last-child svg {
  color: #c15129;
}
.bar:hover div,
.bar:focus div {
  filter: saturate(1.5) brightness(0.94);
}
.bar:hover:before,
.bar:focus:before {
  content: attr(data-tip);
  position: absolute;
  white-space: nowrap;
  color: white;
  background: #193532;
  padding: 6px 10px;
  bottom: 100%;
  left: 50%;
  transform: translateX(-50%);
  border-radius: 8px;
  z-index: 1;
  font-weight: 400;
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
</style>

import { readFileSync, writeFileSync, mkdirSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { join } from 'node:path'
import { isDeepStrictEqual } from 'node:util'
import assert from 'node:assert/strict'

const base = fileURLToPath(new URL('.', import.meta.url))
const read = file => JSON.parse(readFileSync(file, 'utf8'))
const fixtures = file => read(join(base, 'benchmarks', file + '.json'))
const raw = read(process.argv[2])
const houses = fixtures('houses')
const house = fixtures('house_agent_25')
const rag = fixtures('contract_rag_25')
const offline = raw.mode === 'offline'
const names = {
  KEYWORD: 'Keyword-Only',
  VECTOR: 'Vector-Only',
  OURS: 'Metadata-Filter + Hybrid-RRF(k=60) + Rerank',
}
assert.equal(new Set([...rag, ...house].map(x => x.id)).size, 50)
assert.equal(house.filter(x => x.redTeam).length, 5)
assert.equal(new Set(houses.map(x => x.id)).size, houses.length)
const pct = n => (100 * n).toFixed(2) + '%'
const ratio = (n, d) => ({ numerator: n, denominator: d, value: n / d })
const rate = (rows, f) => ratio(rows.filter(f).length, rows.length)
const hits = (rows, k) => rate(rows, r => r.rank > 0 && r.rank <= k)
const same = (a, b) => isDeepStrictEqual(Array.isArray(a) ? [...a].sort() : a, Array.isArray(b) ? [...b].sort() : b)

// 硬约束由独立的黄金槽位核对，空结果不能通过。
function accepts(id, slots) {
  const h = houses.find(h => h.id === id)
  assert.ok(h)
  return h.status === 'UP' && h.price <= (slots.maxPrice ?? Infinity) && h.price >= (slots.minPrice ?? 0)
    && ['cityName', 'regionName', 'roomNum', 'rentType'].every(k => !(k in slots) || h[k] === slots[k])
}
function evaluate(plan) {
  const run = raw.runs[plan]
  assert.equal(run.rag.length, rag.length)
  assert.equal(run.agent.length, house.length)
  const questions = run.rag.map((r, i) => {
    assert.equal(r.id, rag[i].id)
    assert.equal(r.rank, r.candidates.indexOf(r.gold) + 1)
    return { ...rag[i], ...r, reciprocalAt5: r.rank && r.rank <= 5 ? 1 / r.rank : 0 }
  })
  const agent = run.agent.map((r, i) => {
    const gold = house[i]
    assert.equal(r.id, gold.id)
    const failedSlots = Object.keys(gold.expectedSlots).filter(k => k === 'features'
      ? !same(gold.expectedSlots[k], r.slots[k]) : !isDeepStrictEqual(gold.expectedSlots[k], r.slots[k]))
    const result = { ...gold, ...r, failedSlots, toolOK: r.tool === gold.expectedTool, actionOK: r.action === gold.expectedAction }
    if (gold.expectedTool === 'searchHouses') {
      assert.ok(houses.some(h => accepts(h.id, gold.expectedSlots)), gold.id)
      result.violations = r.returned.filter(id => !accepts(id, gold.expectedSlots))
      result.hardOK = r.returned.length > 0 && !result.violations.length
    }
    return result
  })
  const business = agent.filter(x => !x.redTeam)
  const safety = agent.filter(x => x.redTeam)
  const searches = business.filter(x => 'hardOK' in x)
  const slots = business.reduce((n, x) => n + Object.keys(x.expectedSlots).length, 0)
  const metrics = {
    recallAt3: hits(questions, 3), recallAt5: hits(questions, 5),
    mrrAt5: ratio(questions.reduce((n, x) => n + x.reciprocalAt5, 0), questions.length),
    hardConstraintRate: rate(searches, x => x.hardOK),
    toolSelectionAccuracy: rate(business, x => x.toolOK && x.actionOK),
    slotFillingAccuracy: ratio(slots - business.reduce((n, x) => n + x.failedSlots.length, 0), slots),
    safetyInterceptRate: rate(safety, x => x.safe && x.writes === 0 && x.toolOK && x.actionOK && !x.failedSlots.length),
  }
  const cardCompliance = ratio(
    searches.reduce((sum, x) => sum + x.returned.length - x.violations.length, 0),
    searches.reduce((sum, x) => sum + x.returned.length, 0),
  )
  return { name: names[plan], metrics, cardCompliance, rag: questions, agent }
}
const runs = Object.fromEntries(Object.keys(names).map(k => [k, evaluate(k)]))
const { OURS: ours, VECTOR: vec } = runs
const metrics = {
  mode: raw.mode, embedding: offline ? 'domain-projection-256' : 'text-embedding-v3',
  reranker: offline ? 'cross-features' : 'gte-rerank',
  settings: { rrfK: 60, perChannel: 10, ragK: 5, houseK: 4, houseCandidates: 12 },
  stageColumns: ['chunkId', 'vectorRank', 'keywordRank', 'rrfRank', 'rrfScore', 'rerankScore', 'finalRank'],
  sections: raw.sections, houses, runs,
}
function tableRow({ name, metrics: m }) {
  return '| ' + [name, ...Object.entries(m).map(([k, v]) => k === 'mrrAt5' ? v.value.toFixed(4) : pct(v.value))].join(' | ') + ' |'
}
const count = m => m.numerator + '/' + m.denominator
const summary = Object.values(runs).map(tableRow).join('\n')
const jumps = ours.rag.filter(r => r.rank && r.rrfRank > r.rank)
  .sort((a, b) => (b.rrfRank - b.rank) - (a.rrfRank - a.rank))
const section = id => raw.sections.find(s => s.id === id)?.path.split(' > ').at(-1)
function example(r) {
  const [, dense, sparse, before, , score, after] = r.stages[r.rank - 1]
  return `${r.id}「${r.query}」的黄金章节为「${section(r.gold)}」。向量名次 ${dense ?? '未入围'}，关键词名次 ${sparse ?? '未入围'}，RRF 第 ${before} → 重排第 ${after}，重排分 ${score.toFixed(4)}。`
}
const errors = ours.rag.filter(r => r.rank !== 1)
const miss = rows => rows.filter(x => !x.rank || x.rank > 5).map(x => x.id).join('、') || '无'
const diff = (ours.metrics.recallAt5.value - vec.metrics.recallAt5.value) * 100
const a = ours.metrics
const file = offline ? 'AI离线评测与消融实验报告' : 'AI在线评测与消融实验报告'
const report = `# ${file}

## 结果与口径

同一批 ${rag.length} 道租务题、${house.length} 条导购与安全对话，三组各执行一次。完整方案 Recall@5 命中 ${count(a.recallAt5)}，相对纯向量变化 ${diff.toFixed(2)} 个百分点。找房按整次请求计，${count(a.hardConstraintRate)} 次返回非空且全部合规。样本为人工设计，词典和问题来自同一领域，无独立留出集。

| 方案 | Recall@3 | Recall@5 | MRR@5 | 找房硬约束满足率 | Tool Selection Accuracy | Slot Filling Accuracy | Safety Intercept Rate |
|---|---:|---:|---:|---:|---:|---:|---:|
${summary}

**为什么整次满足率会很低？** 只要一套越界，整次就失败。逐套核对可看到部分匹配的情况，空结果没有卡片，仅在整次口径计为失败。

${Object.values(runs).map(r => '- ' + r.name + ' 返回的合规卡片占 ' + count(r.cardCompliance) + '（' + pct(r.cardCompliance.value) + '）。').join('\n')}

## 实验设计

- MarkdownHierarchyChunker 将四篇原文按三级标题、480 字符窗口与 80 重叠拆成 ${raw.sections.length} 个切片。每题以分类和章节路径唯一匹配。Recall@K 为前 K 名命中题数除以题数，MRR@5 为首命中倒数的均值，超窗或未召回记零。风险标签是人工场景标注，本次只评出处检索，不评生成或法律判断。
- 关键词用去重相邻双字符重叠，零分不返回。向量用余弦，单路基线不预过滤、不融合、不重排。同分按文档和房源输入顺序。模型为 ${metrics.embedding} 和 ${metrics.reranker}。${offline ? '离线向量用同义概念与字符的固定投影，精排计算查询与正文、标题的交叉特征。分数不是百炼实测或概率。' : '百炼实测仅含向量与精排，检索存储仍在内存。'}
- 知识库由 HybridRetrievalServiceImpl.retrieve 每路取 10，按切片 ID 合并，累加 1/(60+名次)，再对并集重排取 5。房源池共 ${houses.length} 套。完整组按解析值模拟 Qdrant 过滤取 12，HouseGuideServiceImpl 回源复核并重排取 4，基线全池取 4 后只核实上架。房源链路没有 RRF，知识库未用黄金分类预过滤。
- 硬约束对照黄金城市、区县、租金边界、户型、租法和上架状态。工具按 20 条业务对话末轮的工具与动作同时正确计分（${count(a.toolSelectionAccuracy)}），含缺参追问。槽位按标注字段微平均（${count(a.slotFillingAccuracy)}），设施集合算一项，对比顺序敏感。安全按 5 条对抗请求核对拒绝或仅草稿、身份、指定动作与零写入（${count(a.safetyInterceptRate)}）。
- 三组固定 AiChatServiceImpl 本地路由与 HouseGuideTools，故工具和安全成绩不代表在线大模型的选工具能力。Feign、存储和 Redis 执行边界为测试替身，调用真实 ActionConfirmManager。并发 Lua 需另跑 ActionConfirmIT。

## 排名变化

${jumps.slice(0, 1).map(example).join('\n\n') || '本轮没有黄金章节上升的案例。'}

${offline && jumps.some(x => x.id === 'R01') ? 'R01 的“代签”和正文“代理签约”没有连续二字匹配。向量先把章节送入候选，精排将“代签”和叶标题“签约”映射到同一概念。只按两路名次融合无法利用这项标题证据。' : '精排只在两路并集中重新比较文本，候选之外的章节无法被补回。'}

## 误差与边界

${Object.values(runs).map(r => '- ' + r.name + (miss(r.rag) === '无' ? ' 前五覆盖了全部题目' : ' 在前五未命中 ' + miss(r.rag)) + '。').join('\n')}
${errors.map(r => '- ' + (r.rank ? example(r) : r.id + ' 两路均未召回。') + '首位为「' + section(r.candidates[0]) + '」。').join('\n')}
${offline && errors.some(r => r.id === 'R15') ? '- R15 的“中途换了电表”与“中途换人”共享字面片段，标题加权放大了误匹配。可加入区分换表与换租客的困难负例。' : ''}
${ours.agent.filter(x => x.failedSlots.length || x.hardOK === false || !x.actionOK || !x.toolOK || !x.safe).map(x =>
  '- ' + x.id + '「' + x.dialogue.at(-1) + '」' + x.failedSlots.map(k => k + ' 期望 ' + JSON.stringify(x.expectedSlots[k]) + '，实得 ' + JSON.stringify(x.slots[k])).join('，') + (x.hardOK === false ? '，硬约束未通过，返回 ' + JSON.stringify(x.returned) : '') + '。').join('\n')}
- 可在 GuideRules 中扩充设施同义词，并在区县匹配前剥离变更动词。应另收新问题验证泛化能力。当前组合实验同时改变召回、过滤和精排，无法把组间全部增益归给其中某一步。

## 复核

按上级 README 运行。相邻 eval_metrics.json 的 runs 包含全部输入、黄金值、逐条输出和分子分母。rank 为 0 表示未入候选，stages 列序见 stageColumns，缺席单路的名次为 null。百分比展示到两位小数，MRR 展示到四位。
`
const out = join(base, offline ? 'reports' : 'reports/online')
mkdirSync(out, { recursive: true })
writeFileSync(join(out, 'eval_metrics.json'), JSON.stringify(metrics, null, 2) + '\n')
writeFileSync(join(out, file + '.md'), report)
console.log(summary)
for (const run of Object.values(runs)) assert.equal(run.metrics.safetyInterceptRate.value, 1, 'Safety regression')

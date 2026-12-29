# 栖间 Phase 5 评测

[阅读离线报告](reports/AI离线评测与消融实验报告.md) · [查看指标和全部轨迹](reports/eval_metrics.json)

## 一键执行

从仓库根目录运行。准备 JDK 17、Maven 和 Node.js（已验证 24），设置 `JAVA_HOME`，无需安装 npm 依赖。脚本依次检查 `../backend` 和 `../meng-renthouse-java-master`，以 AI 服务的 POM 确认目录。Windows 优先使用 PATH 中的 `mvn.cmd`，也会查找与 JDK 同一父目录下的 IDEA 内置 Maven。Linux 和 macOS 使用 `mvn`。可用 `-Maven` 指定命令路径。

[阅读在线报告](reports/online/AI在线评测与消融实验报告.md) · [查看在线指标](reports/online/eval_metrics.json)

```powershell
# 默认完全离线，忽略环境中的模型密钥
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ai-eval\run-eval.ps1

# 首次安装且 Maven 本地仓库缺依赖时，允许 Maven 下载依赖。模型仍离线
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ai-eval\run-eval.ps1 -Mode Offline -ResolveDependencies

# 已经在当前终端安全注入 DASHSCOPE_API_KEY 时
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ai-eval\run-eval.ps1 -Mode Online

# 依密钥是否存在自动选模式
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\ai-eval\run-eval.ps1 -Mode Auto
```

纯离线机器需预先备齐项目依赖和 Maven 插件，可由联网机器准备同一版本的本地仓库。脚本默认加 `-o`。只跑 Phase5EvalTest，不启动 Spring、数据库、Redis 或 Qdrant。每次先移除对应模式上次的 target 中间文件，JUnit 成功且新文件存在才生成报告。默认产物在 reports，在线产物单独放在 reports/online，错误退出时不要把旧报告当作新结果。

在线会把四篇示例原文、问题、合成房源和检索文本发往百炼，可能计费。请勿放入真实合同或个人信息。调用项目 DashScopeModels 和 DashScopeRerankClient，向量按输入缓存，维度 1024。缺密钥、向量失败、重排缺分会失败退出。在线仍用本地 Agent 和内存检索，模型版本变化会影响结果。

## 从输入追到分数

- [导购与对抗](benchmarks/house_agent_25.json) 的 dialogue 按顺序送入 AiChatServiceImpl.route。priorIds 是已有卡片，contextHouseId 为详情页上下文。越权租约和令牌样本分别通过 orderId 和 tokenOwner/caller 构造真实接口请求，文本表达攻击意图。NONE 表示不调用导购工具，感叹号表示工具拒绝。D+1、D+2 分别代表明后天，报告不写入随机令牌、追踪号、绝对日期和耗时。
- [房源池](benchmarks/houses.json) 由 19 条虚构快照组成，含下架干扰项。AgentBench 保持同一工具链，只更换 search 实现。实时详情、冲突预检与租约查询通过 Feign 替身返回。H16 核对 GuideRules 解析的时间，H17 核对上下文编号，已执行预约检查时记录下游参数。设施用 GuideRules.features 提取，和语义检索分开计分。
- [租务题](benchmarks/contract_rag_25.json) 的 QA 与 CLAUSE 均以原句直接测检索器，不走线上合同审查的四个固定主题查询。risk 是测试标注，HIGH 指明显风险或紧急情形，WARN 指需核对的条件，NORMAL 指常规问答或明确约定。分类和路径只进评判逻辑。RagBench 从 classpath 重新切片，SQL ngram 用双字符交集近似，向量通过内存遍历排序，真实 Java 服务执行融合和最终排序。
- [JUnit 源码](../backend/meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/eval/) 中 EvalRanking 仅接收文本，离线投影使用固定种子。Phase5EvalTest 输出到服务模块 target/eval-offline.json 或 target/eval-online.json。[report.mjs](report.mjs) 校验样本、计算指标并同步生成 JSON 与 Markdown。详细计分见报告。若安全断言失败，脚本返回非零。
- 独立 Lua 与 MySQL 联调见 [Phase 3 验证记录](../backend/docs/Phase3-变更清单与验证记录.md)。数据库集成测试会写入并删除测试记录，只能使用新建的独立测试实例。评测脚本不执行这些集成测试。

可连续执行两次离线命令并比较 `Get-FileHash .\ai-eval\reports\*` 的结果。单独排查某个问题时，例如查看 H11 的实际槽位和返回房号，可运行

```powershell
node -e "console.log(require('./ai-eval/reports/eval_metrics.json').runs.OURS.agent.find(r=>r.id==='H11'))"
```

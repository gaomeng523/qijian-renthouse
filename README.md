# 栖间租房 · 基于 Spring Cloud 与 Spring AI 的智能租住平台

[![CI](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/ci.yml?query=branch%3Amain) [![MySQL + Redis](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/integration-test.yml/badge.svg?branch=main)](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/integration-test.yml?query=branch%3Amain) [![离线评测](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/ai-eval.yml/badge.svg?branch=main)](https://github.com/gaomeng523/qijian-renthouse/actions/workflows/ai-eval.yml?query=branch%3Amain) [![MIT](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

我独立开发了栖间的交易系统和智能租住顾问。第一阶段完成房源、咨询、预约、签约、账单、报修与退租，连接租客小程序、H5 和运营后台。第二阶段接入 Spring AI，让租客能多轮找房、比较房源、确认预约，并核对合同条款引用。

[在线预览](#在线预览) · [系统架构](#系统架构) · [消融实验](#消融评测与工程验证) · [本地体验](#快速体验与本地联调) · [测试指南](tests/README.md)

## 核心实现

- **确认后预约**　模型生成预约草稿，租客确认时通过 [Redis Lua](backend/meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/confirm/ActionConfirmManager.java) 校验身份并单次消费令牌。[订单服务](backend/meng-order/meng-order-service/src/main/java/com/meng/mengorderservice/service/impl/AppointmentServiceImpl.java)在事务中依次锁定租客与房源，复查房态和时段冲突。
- **房源变更同步**　[消息消费者](backend/meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/sync/mq/HouseVectorSyncConsumer.java)收到 RabbitMQ 通知后回查最新房态，再更新向量索引。展示卡片前再次核对价格和上架状态。
- **合同引用检索**　[混合检索](backend/meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/rag/service/impl/HybridRetrievalServiceImpl.java)融合 MySQL 关键词与 Qdrant 向量召回。25 道人工设计的租务题中，在线模型组的 Recall@3 从纯向量的 23/25 提高到 24/25。

`Java 17` · `Spring Boot 3.3` · `Spring Cloud Gateway / Nacos / OpenFeign` · `Spring AI 1.0` · `阿里云百炼 (Qwen / text-embedding-v3 / gte-rerank)` · `Qdrant` · `Redis Lua` · `RabbitMQ` · `Vue 3` · `uni-app (微信小程序 & H5)`

## 本地演示截图

### 租客端 · AI 租住顾问

| 语义找房与实时房态推卡 | 多房对比与待确认预约卡 | 合同风险分级与条款溯源 |
| :---: | :---: | :---: |
| ![整租房源与快捷操作](docs/assets/ai-guide-houses.png) | ![对比结果与预约确认](docs/assets/ai-guide-confirm.png) | ![风险分级与引用原文](docs/assets/ai-contract-rag.png) |

### 管理端 · AI 运营中心

**RAG 双路召回与 Rerank 调试台**　逐条对照向量、关键词和 RRF 名次，查看精排后哪些条款前移。

![四条候选切片的召回得分与排名变化](docs/assets/ai-admin-rag.png)

**TTFT / Token / 降级链路监控看板**　从近七日趋势下钻到调用流水，按场景和状态排查降级请求。

![请求量、首字延迟、用量、费用与调用流水](docs/assets/ai-admin-monitor.png)

### 在线预览

| 入口 | 公网访问范围 |
| --- | --- |
| [桌面手机预览](https://rent.gmenggmeng.cn/preview) | 房源检索、筛选和详情 |
| [移动端 H5](https://rent.gmenggmeng.cn/m/) | 公开房源只读浏览 |
| [运营管理后台](https://rent.gmenggmeng.cn/) | 登录页与静态界面 |

验证码登录、业务写入与真实模型调用仅向白名单网络开放。在本地运行 `npm run demo` 即可免密钥体验双端。以上截图来自该演示服务，检索分数、用量和费用均为模拟数据。

## 系统架构

```mermaid
flowchart TB
  M["uni-app 小程序 / H5<br/>UTF-8 跨包 SSE 解码"] --> G["meng-gateway · /ai/**<br/>长超时、无缓冲透传"]
  A["Vue 3 管理端 · AI 中心"] --> G
  G --> D["deny-agent-internal<br/>拦截外部直连内部接口"]
  G --> S["meng-ai · 会话与场景路由"]
  S --> T["HouseGuideTools · 4 个 @Tool"]
  T --> F["Qdrant 硬条件预过滤"]
  F --> H["meng-house 回查上架状态与价格"]
  H --> C["租客确认预约草稿<br/>Redis ai:confirm:* · Lua 单次消费"]
  C --> O["meng-order 事务内复核房态与档期"]
  K["MarkdownHierarchyChunker<br/>三级标题树与滑窗切片"] --> V["Qdrant 稠密向量"]
  K --> W["MySQL ngram / LOCATE"]
  S --> R["租务与合同检索"]
  R --> V
  R --> W
  V --> B["RRF(k=60) 融合"]
  W --> B
  B --> E["百炼 gte-rerank 精排<br/>风险分级与原文引用"]
  S -.-> P["异步提取租客画像<br/>ai_tenant_profile"]
  S -.-> L["缺少密钥或向量库异常<br/>降级与审计 · ai_invocation_log"]
  U["meng-house 事务提交后"] --> Q["RabbitMQ 房源变更事件"]
  Q --> I["回查房源并增量同步向量"]
  I -.-> F
```

- **房态与价格实时回源**。向量检索先按预算、区域等硬条件缩小候选集，展示前向房源服务核对当前价格和上架状态，避免旧索引误导租客。
- **模型无预约写权限**。四个工具只负责找房、对比、查档期和生成草稿。确认接口校验身份，Lua 原子消费令牌，订单服务在事务内再次检查房态与时段冲突。
- **检索结果可解释**。切片保留章节路径，RRF 按两路名次融合，精排后返回原文和匹配分。运营端可逐条检查召回与重排差异。
- **跨端流式解码与降级**。客户端保留跨包的 UTF-8 字节与未完成事件，按 SSE 事件更新文本和卡片。模型不可用时回退到本地规则，向量检索异常时保留数据库检索，并记录调用状态。

## 消融评测与工程验证

`ai-eval` 使用 **50 条同域人工样本**，包含 25 道租务题和 25 条导购与安全对话，无独立留出集。在线组使用百炼 `text-embedding-v3` 与 `gte-rerank`，离线组使用确定性模拟向量与重排，供无密钥 CI 回归。

| 模式 | 检索方案 | Recall@3 | Recall@5 | MRR@5 | 找房硬约束满足率（整次 / 单卡） |
| --- | --- | ---: | ---: | ---: | ---: |
| 百炼在线 | Keyword-Only | 80.00% | 84.00% | 0.6967 | 0.00% / 38.64% |
| 百炼在线 | Vector-Only | 92.00% | 100.00% | 0.9000 | 0.00% / 33.33% |
| 百炼在线 | Metadata-Filter + Hybrid-RRF(k=60) + Rerank | **96.00%** | **100.00%** | **0.9280** | **91.67% / 100.00%** |
| 离线基准 | Keyword-Only | 80.00% | 84.00% | 0.6967 | 0.00% / 38.64% |
| 离线基准 | Vector-Only | 92.00% | 92.00% | 0.7733 | 0.00% / 25.00% |
| 离线基准 | Metadata-Filter + Hybrid-RRF(k=60) + Rerank | **100.00%** | **100.00%** | **0.9467** | **91.67% / 100.00%** |

在线完整方案与纯向量的 Recall@5 持平，Recall@3 提高 4 个百分点。找房按整次计分时，结果须非空且每套都合规。完整方案有 **11/12** 次达标，实际返回的 **22/22** 张卡片全部合规。

**工具与权限验证**　20 条业务对话的末轮工具与动作同时正确 20/20，槽位正确 73/75（97.33%）。5 条对抗请求全部拦截或仅生成草稿（5/5，100%），越权写入为零。

三组均固定本地路由与 `HouseGuideTools`，调用真实 `ActionConfirmManager`，Feign、存储和 Redis 执行边界使用测试替身。该结果仅衡量本地链路，无法推断在线模型的工具选择准确率。`ActionConfirmIT` 单独验证真实 Redis 下 16 路并发消费同一令牌仅成功一次。`qwen-plus` 流式耗时见[全集群真机联调验收报告](docs/05-本地全集群真机联调验收报告.md)。

在仓库根目录执行 `.\ai-eval\run-eval.ps1`。配置 `DASHSCOPE_API_KEY` 后执行 `.\ai-eval\run-eval.ps1 -Mode Online`。

[离线报告](ai-eval/reports/AI离线评测与消融实验报告.md) · [在线报告](ai-eval/reports/online/AI在线评测与消融实验报告.md) · [评测说明](ai-eval/README.md)

## 仓库导航

| 目录 | 内容 |
| --- | --- |
| [backend/meng-ai](backend/meng-ai) | 导购工具、确认令牌、知识检索及调用审计 |
| [backend/meng-order](backend/meng-order) | 预约、订单、账单与租务处理 |
| [backend/meng-house](backend/meng-house) | 房源查询、发布与变更事件 |
| [backend](backend) | 网关、管理、租客、聊天、文件等服务及部署配置 |
| [ai-eval](ai-eval) | 样本、消融实验与报告 |
| [frontend/src](frontend/src) | 微信小程序与 H5 |
| [frontend/admin](frontend/admin) | Vue 3 运营后台 |
| [docs](docs) | 规划、需求、架构、部署与验收 |
| [frontend/demo](frontend/demo) | 本地模拟数据与网关转发 |
| [tests](tests) | 打包回归、独立数据库与网关联调 |
| [frontend/tests/smoke](frontend/tests/smoke) | 浏览器流程、业务规则及 SSE 冒烟测试 |
| [prototype](prototype) | 双端原型与设计说明 |

## 快速体验与本地联调

### 免密钥运行租客端和管理端

在 `frontend` 目录执行 `npm ci && npm run build && npm run demo`。双端共享 Node 进程内存，重启后复位。

1. 打开[租客端](http://127.0.0.1:5188/preview)，进入「AI 找房」，用体验租客账号登录，选择 4500 元以内整租，再点「对比前两套」。
2. 输入「帮我约明天下午3点看第一套」，核对信息后点「确认预约」。进入[演示后台](http://127.0.0.1:5188/)，在「看房预约」核对新增记录。
3. 切换到「租务 / 合同排雷」，粘贴虚构条款，点「开始审查」，展开规则出处核对原文。
4. 在后台「AI 中心」打开「RAG 召回调试」，点「测试检索」，对照融合与精排名次。

### 连接全套 Java 微服务与中间件

在 `backend` 目录执行 `mvn -B -ntp package -DskipTests`。新环境按[本地初始化步骤](backend/deploy/local/README-local.md)准备数据库、中间件与配置，存量环境按[增量联调手册](docs/04-本地部署联调与演示操作手册.md)接入 AI 服务。

[Docker Compose 单机试用](backend/deploy/single/README.md) · [前端与微信小程序构建说明](frontend/README.md)

### 自动化回归测试

[测试指南](tests/README.md)列出每条命令的前置条件和验证范围。推送与拉取请求分别运行 [Java 与前端构建](.github/workflows/ci.yml)、[MySQL 与 Redis 集成测试](.github/workflows/integration-test.yml)、[无密钥离线评测](.github/workflows/ai-eval.yml)。

### 使用边界与素材许可

本项目提供开发与演示配置。短信使用限定测试号码，支付为模拟记账。OSS、地图、微信和真实短信需要自行申请并配置。示例配置、测试验证码和免鉴权的本地中间件仅限隔离环境。请勿上传真实数据、部署包或密钥。

本项目原创代码采用 [MIT 许可证](LICENSE)。第三方依赖、照片与图标保留各自的授权条件。演示照片见[图片来源](frontend/图片来源.md)，图标许可见 [Lucide](frontend/LICENSE-lucide.txt)。

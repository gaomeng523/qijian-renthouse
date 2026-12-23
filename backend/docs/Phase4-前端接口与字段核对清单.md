# 栖间 AI · Phase 4 前端接口与字段核对清单

## 一、联调约定

- 以下地址均为 Gateway 路径，本地入口为 `http://127.0.0.1:18080`。直连 AI 服务 18088 时去掉开头的 `/ai`。
- 普通接口返回 `R<T>`，读取 `code / msg / data`。成功业务码为 `200000`。分页对象含 `totals / totalPages / list`。
- 登录调用透传现有 `Authorization` 请求头。租客使用 app 账号，后台使用 sys 账号。导购工具、确认与转人工均不传 userId。后台画像路径和日志查询可指定查询对象。
- 时间按北京时间处理，业务时间格式为 `yyyy-MM-dd HH:mm:ss`。金额单位为人民币元，面积为平方米。ID 按长整型传输，前端注意精度。
- 两条流均以 POST 发送 JSON，请求声明 `Content-Type: application/json` 和 `Accept: text/event-stream, application/json`。按响应类型区分前置校验错误 JSON 与已建立的事件流。响应包含 `Cache-Control: no-cache` 和 `X-Accel-Buffering: no`。
- H5 用 fetch 的 ReadableStream，小程序使用支持分块接收的请求。保留跨数据包的 UTF-8 解码状态和未完成行，按空行拆帧，拼接同帧 data 行并解析 JSON。代理层直接透传数据块。不要将一块网络数据当成一帧。
- 同一会话建议等待 done 或 error 后再发下一轮。切页时取消订阅。流断开、确认超时均不要自动重放写请求。

## 二、租客接口

| 方法与路径 | 身份和入参 | 成功内容 |
| --- | --- | --- |
| POST /ai/nologin/chat/stream | 可选登录。message 必填，1～1000 字。scene 可选 GUIDE（默认）或 CONTRACT。sessionId、contextHouseId 可选正整数 | SSE。首次省略 sessionId，使用 meta 中的编号续聊。场景改变时新开会话 |
| POST /ai/contract/review/stream | app。contractText 最多 3000 字，orderId 为本人租约正整数，二选一。均省略时优先取最新 ACTIVE，其次最新 PENDING_PAY。可带 CONTRACT 的 sessionId | SSE。红黄绿分级文本和引用。无可用本人租约时发送 error |
| GET /ai/session/list | app，无参数 | 会话数组，最近活跃优先 |
| GET /ai/session/{sessionId}/messages | app，本人未删除会话 | 消息数组，按消息编号升序 |
| DELETE /ai/session/{sessionId} | app，本人会话 | true，逻辑删除并清理记忆 |
| POST /ai/agent/confirm-action | app。confirmToken 必填。userPhone 可选，传入时为 11 位手机号。remark 可选，最长 255 字 | appointmentId、status=SUBMITTED、appointmentStatus=PENDING |
| POST /ai/chat/handoff | app。sessionId 必填，houseId、targetId 可选，均为正整数。仅支持 GUIDE | chatSessionId、targetId、houseId（可空）、summary（不超过 120 字） |

访客仅可无会话找房和咨询规则，meta 的 sessionId 与 messageId 为空。预约、查个人租约需要登录。每个租客或访客来源地址滚动 60 秒最多 15 次流式请求。超过限制返回 HTTP 429，业务码 429004。

### 会话与历史回显

| 对象 | 字段 |
| --- | --- |
| 会话 | id、userId、title、scene、contextHouseId、handoffSessionId、createTime、updateTime |
| 消息 | id、sessionId、role（USER 或 ASSISTANT）、content、cardsJson、traceId、createTime |
| cardsJson | 可空的 JSON 字符串，解析一次得到以事件名为键的对象。可包含 house_cards、comparison_card、action_confirm、citations，数据与流中对应事件相同。不要把卡片凭据和联系方式写入埋点 |

外部合同原文用于本轮处理，历史用户消息以审查请求说明代替原始合同。转人工后按返回的 chatSessionId 跳到原有聊天页，接待目标为 targetId，服务端已发送带“【AI 导购摘要】”前缀的消息，前端无需再发。

## 三、事件流协议

成功流以 meta 开始，可出现多次 tool_status、业务卡片、citations 和 delta，以 done 结束。失败流以 error 结束。跳过未识别事件。以实际事件名渲染，不能从模型输出中推断已提交状态。

| 事件 | data 字段 | 前端处理 |
| --- | --- | --- |
| meta | sessionId、messageId、traceId、scene | 创建本轮助手消息，保留追踪编号 |
| tool_status | step、label | 展示进度。step 为 searchHouses、compareHouses、checkAppointmentSlots、proposeAppointment 或 retrieve |
| house_cards | 房源卡数组，最多 4 个 | 空数组显示未匹配，点卡片使用 id 跳转详情 |
| comparison_card | 2～3 个房源卡组成的数组 | 按输入顺序横向对比，展示不同设备 |
| action_confirm | actionType、confirmToken、status、houseId、houseTitle、appointTime、userName、userPhone、remark、expiresInSeconds、expiresAt | 仅在 WAIT_CONFIRM 且未到期时允许点击确认 |
| citations | 引用数组，每项含 index、docId、chunkId、docTitle、sectionPath、snippet、rerankScore | index 从 1 开始，对应正文 [1] 等引用。无重排时分数为空，未召回时数组为空 |
| delta | content | 追加文本，按纯文本或经过安全处理的 Markdown 渲染 |
| done | promptTokens、completionTokens、totalTokens、ttftMs、totalLatencyMs、status | 结束加载。耗时单位毫秒。FALLBACK 表示使用了本地规则或部分降级 |
| error | traceId、message | 停止加载，保留已接收内容并展示提示，不等待 done |

房源卡字段如下。

| 字段 | 说明 |
| --- | --- |
| id、title、cityName、regionName、communityName、coverImage | 房源编号、标题、城市、区县、小区、封面。缺失时使用占位展示 |
| price、area、unitPrice | 月租、面积、元/㎡/月。unitPrice 按月租除以面积保留两位，面积无效时为空 |
| rentTypeText、roomNumText、positionText | 租房类型、居室、朝向中文名称 |
| floor、totalFloor | 所在楼层与总楼层，未知时为空 |
| tags、devices、differentDevices | 中文标签、设备、该套拥有且非所有对比房源共有的设备。推荐卡可只显示前三个标签 |

### 确认卡状态机

- actionType 为 CREATE_APPOINTMENT。expiresAt 是毫秒时间戳，expiresInSeconds 初始为 600。登录租客核对卡片后才提交，提交中禁用按钮。修改时间或房源需要重新生成草稿。
- 成功后显示 SUBMITTED 和 appointmentId，实际预约状态 PENDING 表示待管家确认。历史已提交卡会移除 confirmToken。
- 过期时显示 EXPIRED。令牌失效、重复提交或不属本人返回 HTTP 409，先刷新历史和我的预约。服务端一经本人消费即删除令牌，订单接口失败也不能重放原令牌。
- 取消按钮可在前端放弃卡片并停止倒计时。本阶段没有独立撤销草稿接口，未使用凭据到期自动失效。
- 401 提示租客登录，403 提示账号或会话不匹配，400 提示检查输入。未拿到明确提交结果时先查已有预约。

### 可直接用于联调的请求体

```json
{"scene":"GUIDE","message":"深圳市南山区，两居整租，预算3500元以内，近地铁"}
```

下列编号仅为示例，续聊必须换成上轮 meta 返回的值。无 Key 模式也可以按顺序测试对比和预约。

```json
{"sessionId":80000001,"scene":"GUIDE","message":"对比前两套"}
```
```json
{"sessionId":80000001,"scene":"GUIDE","message":"帮我约明天下午3点看第一套"}
```
```json
{"confirmToken":"使用实际卡片中的凭据","remark":"请提前联系"}
```
```json
{"scene":"CONTRACT","message":"提前退租时押金怎么退？"}
```
```json
{"contractText":"提前退租押金不退，电费按表计费。"}
```

## 四、管理端及基础接口

| 方法与路径 | 请求 | data |
| --- | --- | --- |
| GET /ai/admin/profile/{userId} | 指定租客编号 | 未生成时为空，异步任务完成后刷新 |
| GET /ai/admin/monitor/overview | 无参数 | 总览与近七天趋势 |
| GET /ai/admin/monitor/logs | pageNo 默认 1，pageSize 默认 10，最大 100。scene、status、userId、keyword 可选。keyword 最多 100 字，匹配追踪号、模型、工具或错误 | totals、totalPages、list，按编号倒序 |
| GET /ai/nologin/health | 可匿名 | status、apiKeyConfigured、qdrantOnline |
| GET /ai/admin/house-index/status | 无参数 | upCount、pointCount、qdrantOnline、lastSyncTime |
| POST /ai/admin/house-index/rebuild | 无参数 | 写入数。引入城市名称过滤后建议重建一次 |
| GET /ai/admin/knowledge/list | pageNo、pageSize | 分页项含 id、title、category、markdownContent、chunkCount、status、updateTime |
| POST /ai/admin/knowledge/init | 无参数 | 空库新增篇数，非空仅修复向量 |
| POST /ai/admin/knowledge/save | id 可选，title、markdownContent 必填，category 为 RULE、DEPOSIT、REPAIR、BILL、CONTRACT，status 为 1 启用或 0 停用 | 文档编号 |
| DELETE /ai/admin/knowledge/{docId} | 文档编号 | true |
| POST /ai/admin/knowledge/debug-retrieve | query 最多 512 字，topK 默认 4，范围 1～20 | hits、candidates、candidateCount、denseAvailable、reranked、elapsedMs、embeddingTokens、rerankTokens |

除 health 外，本表接口均要求 sys 登录态。召回调试 hits 和 candidates 的字段为 docId、chunkId、pointUuid、docTitle、category、sectionPath、content、vectorScore、vectorRank、keywordScore、keywordRank、keywordHit、rrfScore、rrfRank、rerankScore、finalRank、rankChange。未命中的分数和名次可为空，rankChange 为正表示上升。

### 租客画像

- userId、budgetMin、budgetMax、preferredRegions、preferredRoomNum、rentType、featureTags、intentLevel、aiSummary、updateTime。
- 预算为元/月，空表示未知。区域和标签为逗号分隔字符串。居室取 one、two、three、four、more。类型取 whole、shared 等字典键。意向等级为 HIGH、MEDIUM、LOW。

### 监控总览

- todayRequests、totalRequests、scenes。场景键为 CHAT_GUIDE、CONTRACT_RAG、PROFILE_EXTRACT、RAG_DEBUG，含降级与失败请求。
- promptTokens、completionTokens、totalTokens、estimatedCost（人民币元）。依据模型报告用量及 ai.billing 配置估算，未报告的用量不虚构。估算不包含优惠和免费额度抵扣。
- avgTtftMs、avgLatencyMs。非流式调用没有首字样本。toolCount、failedTools、toolSuccessRate，成功率为百分数，无调用时为空。统计的是工具执行是否成功，档期冲突等正常业务结果不计作异常。
- trends 为含今天在内的七天升序数组，元素含 day（yyyy-MM-dd）、requests、totalTokens。无数据的日期补零。

### 审计列表

每条流水含 id、traceId、sessionId、userId、scene、modelName、promptTokens、completionTokens、totalTokens、estimatedCost、ttftMs、totalLatencyMs、toolsCalled、ragHitCount、status、errorMsg、createTime。访客 userId 为 0。toolsCalled 按逗号拆分，前缀 ! 表示该次工具执行失败。status 为 SUCCESS、FALLBACK 或 ERROR。errorMsg 为脱敏摘要。不要向页面输出原始异常栈。

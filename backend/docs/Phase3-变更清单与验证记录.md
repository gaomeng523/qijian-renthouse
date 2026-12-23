# Phase 3 变更清单与验证记录

所有路径相对于 `backend/`。不计入 Maven 的 target 和临时数据。前端接口详见 [Phase 4 对接清单](./Phase4-前端接口与字段核对清单.md)。

## 验证范围

- 聚合工程 34 项构建成功，最终 package 共执行 43 项测试，失败、异常、跳过均为 0。包括 Phase 3 新增 22 项，以及前两阶段 21 项回归用例。
- AI 服务 38 项，聊天服务 2 项，订单服务 3 项。按测试类显式选择范围，未运行其他历史用例。
- ActionConfirmIT 使用独立 Redis，覆盖 16 路并发、跨租客拒绝、TTL 和过期。AgentFlowIT 使用 MockMvc、独立 MySQL 与 Redis，覆盖 SSE、会话、预约、合同、转接、限流、画像、本地降级及审计。
- HouseGuideToolsTest 包含真实 Spring AI 客户端访问回环模拟端点并完成工具回调。上游百炼、Qdrant、RabbitMQ 和 Feign 服务在测试中采用本地模拟或 Mock。尚未验证线上模型效果、实际代理首字延迟、生产队列与跨实例行为。
- 新增配置位于 04 的网关路由及 AI 配置条目。存量环境增量发布相应配置，不运行会重置命名空间的全量脚本。表结构沿用 09。新增 cityName 过滤字段，既有向量可经管理端重建。

## 实际 Maven 命令

在聚合工程根目录执行。下列两个端口属于本次专用临时实例，复测前应使用全新的隔离实例。MySQL 测试库使用 renthousejava_dev，含 09 建表、07 订单表、05 的 house 表和测试用 app_user 主键表。Redis 仅监听回环地址。测试通过系统属性显式启用，勿指向日常业务库。

```powershell
# 预先设置 JAVA_HOME 指向 JDK 17，将 Maven 加入 PATH
$env:MAVEN_OPTS = '-Dfile.encoding=UTF-8'
$mvn = 'mvn.cmd'
& $mvn -B -ntp compile
& $mvn -B -ntp package `
    "-Dtest=com.meng.mengaiservice.**.*Test,AgentFlowIT,ActionConfirmIT,KnowledgeMysqlIT,OrderAgentMysqlIT,ChatHandoffControllerTest" `
    "-Dsurefire.failIfNoSpecifiedTests=false" `
    "-Dai.test.mysql.port=39487" "-Dai.test.redis.port=39587" `
    "-Dspring.data.redis.port=39587" `
    "-Dspring.cloud.nacos.config.enabled=false" "-Dspring.cloud.nacos.discovery.enabled=false"
```

## 新增文件（52）

- `docs/Phase3-变更清单与验证记录.md`
- `docs/Phase4-前端接口与字段核对清单.md`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/confirm/ActionConfirmManager.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/controller/AiChatController.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/ChatTurn.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/TenantContext.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/AppointmentDraftDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/ChatStreamDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/ConfirmActionDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/HandoffDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/HouseCriteriaDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/dto/ReviewDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/vo/HouseCardVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/vo/MessageVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/domain/vo/SessionVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/mapper/AiSessionMapper.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/ChatRateLimiter.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/ContractAssistant.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/GuideRules.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/IAiChatService.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/IAiSessionService.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/IHouseGuideService.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/LocalGuide.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/impl/AiChatServiceImpl.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/impl/AiSessionServiceImpl.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/service/impl/HouseGuideServiceImpl.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/agent/tools/HouseGuideTools.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/config/AiExecutorConfig.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/controller/AiMonitorAdminController.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/domain/dto/LogQueryDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/domain/entity/InvocationLog.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/domain/vo/DailyUsageVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/domain/vo/MonitorOverviewVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/mapper/InvocationLogMapper.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/service/IMonitorService.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/service/InvocationTrace.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/monitor/service/impl/MonitorServiceImpl.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/controller/AiProfileAdminController.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/domain/dto/ProfileTaskDTO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/domain/vo/TenantProfileVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/mapper/TenantProfileMapper.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/service/IProfileService.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/profile/service/impl/ProfileServiceImpl.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/agent/AgentFlowIT.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/agent/confirm/ActionConfirmIT.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/agent/tools/HouseGuideToolsTest.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/monitor/service/impl/MonitorServiceImplTest.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/profile/service/impl/ProfileServiceImplTest.java`
- `meng-chat/meng-chat-api/src/main/java/com/meng/mengchatapi/domain/dto/ChatHandoffDTO.java`
- `meng-chat/meng-chat-api/src/main/java/com/meng/mengchatapi/feign/ChatHandoffFeignClient.java`
- `meng-chat/meng-chat-service/src/main/java/com/meng/mengchatservice/chat/controller/ChatHandoffController.java`
- `meng-chat/meng-chat-service/src/test/java/com/meng/mengchatservice/chat/controller/ChatHandoffControllerTest.java`

## 修改文件（16）

- `deploy/local/sql/04-nacos-config-data.sql`
- `meng-ai/meng-ai-api/src/main/java/com/meng/mengaiapi/constants/AiMqConstants.java`
- `meng-ai/meng-ai-service/pom.xml`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/MengAiServiceApplication.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/config/DashScopeModels.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/config/QdrantStore.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/rag/controller/AiKnowledgeAdminController.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/rag/domain/vo/RetrievalResultVO.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/rag/rerank/DashScopeRerankClient.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/rag/service/impl/HybridRetrievalServiceImpl.java`
- `meng-ai/meng-ai-service/src/main/java/com/meng/mengaiservice/sync/service/impl/HouseVectorIndexServiceImpl.java`
- `meng-ai/meng-ai-service/src/test/java/com/meng/mengaiservice/sync/service/impl/HouseVectorIndexServiceImplTest.java`
- `meng-chat/meng-chat-service/src/main/java/com/meng/mengchatservice/chat/mapper/ChatSessionMapper.java`
- `meng-common/meng-common-domain/src/main/java/com/meng/mengcommondomain/domain/ResultCode.java`
- `meng-house/meng-house-api/src/main/java/com/meng/menghouseapi/domain/dto/HouseSearchReqDTO.java`
- `meng-house/meng-house-service/src/main/java/com/meng/menghouseservice/house/service/impl/HouseServiceImpl.java`

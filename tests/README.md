# 栖间回归测试

[返回首页](../README.md) · [前端说明](../frontend/README.md) · [评测说明](../ai-eval/README.md)

## 快速回归

准备 JDK 17、Maven、Node.js 24、Python 3.10 或更高版本。从仓库根目录开始，依次执行下列命令。

```sh
cd backend
mvn -B -ntp package -DskipTests
cd ..
python -B tests/run.py
cd frontend
npm ci
npm run test:smoke
npm run build
cd ..
python -B frontend/tests/smoke/smoke_ai.py
```

- `tests/run.py` 解包本地构建的服务 JAR，优先从 `JAVA_HOME` 查找 Java，其次使用 PATH。可选参数 `--mysql` 需要 PyMySQL 和本机 MySQL 8 的 `mysqld`，脚本会建立独立临时数据目录。
- `npm run test:smoke` 覆盖账单、房源、通知、预约及跨包 SSE 解析。最后一步需要 Python Playwright 和 Chrome，使用本地内存演示服务。
- 全套微服务联调使用 `python -B tests/integration.py`，需另行准备 Nacos、Erlang、RabbitMQ、MySQL、Redis、PyMySQL、websockets 和浏览器。将 `MIDDLEWARE_HOME` 指向含 nacos、erlang、rabbitmq_server-3.13.7 的目录。可单独设置 `ERLANG_HOME`、`RABBITMQ_HOME`、`MYSQL_TEST_HOME`、`REDIS_TEST_EXE`。参阅[环境准备](../backend/deploy/local/README-local.md)。

## 持续集成覆盖范围

| 工作流 | 验证范围 |
| --- | --- |
| [CI](../.github/workflows/ci.yml) | 用选定的独立测试构建全部 Java 模块，核对 JAR 业务行为，构建三端并运行 Node 冒烟测试。依赖完整外部配置的旧控制器测试未纳入此任务。 |
| [Integration](../.github/workflows/integration-test.yml) | 启动临时 MySQL 8 和 Redis，使用 [DDL 提取脚本](it_schema.py) 初始化空库，执行四个集成测试类，再[检查报告](verify_it.py)以防条件跳过。 |
| [Offline evaluation](../.github/workflows/ai-eval.yml) | 使用确定性向量与重排，执行离线评测并上传报告，无需模型密钥。 |

### 复现四个集成测试类

在全新的隔离环境中按 Integration 工作流启动容器并导入测试表，再在 `backend` 目录执行下列命令。MySQL 内外端口均为 13306，Redis 使用本机 16379。脚本只生成测试所需的表，切勿在业务库中执行。

```sh
mvn -B -ntp -pl meng-ai/meng-ai-service,meng-order/meng-order-service -am test '-Dtest=ActionConfirmIT,AgentFlowIT,KnowledgeMysqlIT,OrderAgentMysqlIT' -Dsurefire.failIfNoSpecifiedTests=false -Dai.test.mysql.port=13306 -Dai.test.redis.port=16379 -Dspring.cloud.nacos.config.enabled=false -Dspring.cloud.nacos.discovery.enabled=false
cd ..
python tests/verify_it.py
```

单次令牌消费、跨租客访问、房态冲突和检索写入的验证分别依赖真实的临时 Redis 或 MySQL。在线模型效果另见[消融实验报告](../ai-eval/reports/online/AI在线评测与消融实验报告.md)。

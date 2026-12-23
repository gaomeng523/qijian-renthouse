# 本地开发环境

以下命令从仓库根目录执行，使用 Python 3.10+ 和 Node.js。准备全新、仅本机可访问的 MySQL 8.0 实例（127.0.0.1:3307，开发用户 root）、Redis（6379）、RabbitMQ（5672，本机 guest）和 Nacos 2.2.3（8848，standalone）。禁止在已有业务库上导入整套脚本。

## 生成本地配置

```powershell
python -B backend/deploy/local/bootstrap.py
```

输入这个独立 MySQL 实例的密码。为兼容 SQL、YAML 和 properties，模板只接受以字母开头的 8 至 64 位字母、数字、下划线组合。脚本不会修改 MySQL 用户。生成结果只保存在已忽略的 `backend/deploy/local/private/`，已有目录时拒绝覆盖。

1. 使用 MySQL 客户端在同一个实例上按编号依次执行 **private 目录中生成的 01 至 07 和 09**。`09-ai-schema.sql` 创建 AI 会话、消息、文档、切片、画像和审计表。源目录里的 SQL 含占位符，不能直接导入。`08-chat-sender-from.sql` 仅用于缺少发送者身份的旧聊天库，升级前先备份并在副本验证。
2. 使用生成的 `application.properties` 配置独立 Nacos 的 `conf` 目录，启动 Redis、RabbitMQ 和 Nacos。核对 `renthousejava-dev` 命名空间下的配置。开发环境关闭了 Nacos 鉴权，仅限本机使用。
3. 按根目录说明完成 Maven 打包。在每个运行 Java 或 Node 的 PowerShell 窗口，先加载同一份配置。

```powershell
Get-Content backend/deploy/local/private/.env | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
```

4. 使用 AI 功能时，先按下文启动 Qdrant 和 AI 服务。每条命令使用独立的终端。先启动业务服务及网关，再启动已完成构建的前端。

```powershell
java -jar backend/meng-admin/meng-admin-service/target/meng-admin-service.jar
java -jar backend/meng-portal/meng-portal-service/target/meng-portal-service.jar
java -jar backend/meng-house/meng-house-service/target/meng-house-service.jar
java -jar backend/meng-chat/meng-chat-service/target/meng-chat-service.jar
java -jar backend/meng-order/meng-order-service/target/meng-order-service.jar
java -jar backend/meng-gateway/target/meng-gateway.jar
npm --prefix frontend start
```

5. 在 [管理端](http://127.0.0.1:5189/) 用 `private/admin.txt` 的两行内容登录。在 [租客端](http://127.0.0.1:5189/m/) 用 `13800000000` 获取开发验证码后输入 `123456`。真实短信默认关闭。单独运行管理员登录测试时，将生成的管理员密码通过测试进程的 `QIJIAN_ADMIN_PASSWORD` 提供。

妥善保存 `.env`。已入库手机号依赖原有 `ADMIN_AES_KEY`，变更后需要迁移数据。Java 使用 `QIJIAN_JWT_SECRET` 签发和校验令牌。禁止把这些值放进 VITE 变量或小程序包。

## 启动 AI 服务

新库的 04 模板包含 `meng-ai-dev.yaml` 和网关的两条新增路由。`deny-agent-internal` 拦截外部访问内部接口，`meng-ai` 转发 `/ai/**`，响应超时为 180000 毫秒。**存量库不要重新导入 04**。先备份，按[增量联调手册](../../../AI二次开发文档/04-本地部署联调与演示操作手册.md)单独执行 09 并在 Nacos 合并配置。

从 [Qdrant 发布页](https://github.com/qdrant/qdrant/releases)下载 Windows x86_64 包，将 `qdrant.exe` 解压到 `backend/deploy/local/`，或通过 `-Executable` 指定位置。启动脚本使用回环地址，REST 端口为 6333，gRPC 端口为 6334，数据写入 `backend/logs/qdrant/`。

```powershell
.\backend\deploy\local\start-qdrant.ps1
Invoke-RestMethod http://127.0.0.1:6333/collections
```

在已完成第 3 步的独立终端中启动 `meng-ai-service`。真实模型调用可能计费。保留 Nacos 中的 `${DASHSCOPE_API_KEY:}` 占位符，仅向 AI 进程提供密钥。默认重排模型为 `gte-rerank-v2`。

```powershell
$env:DASHSCOPE_API_KEY = (New-Object System.Net.NetworkCredential('', (Read-Host 'DashScope API Key' -AsSecureString))).Password
try {
    java -jar backend/meng-ai/meng-ai-service/target/meng-ai-service.jar
} finally {
    Remove-Item Env:DASHSCOPE_API_KEY -ErrorAction SilentlyContinue
}
```

网关就绪后，访问 [AI 健康检查](http://127.0.0.1:18080/ai/nologin/health)，核对 `apiKeyConfigured` 和 `qdrantOnline`。确认集合仅用于本次开发后，在管理端「AI 中心 → 知识库与索引」初始化默认知识库并重建房源向量，再用「RAG 召回调试」检查引用和排名。

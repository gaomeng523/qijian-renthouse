# 本地开发环境

以下命令从仓库根目录执行，使用 Python 3.10+ 和 Node.js。准备全新、仅本机可访问的 MySQL 8.0 实例（127.0.0.1:3307，开发用户 root）、Redis（6379）、RabbitMQ（5672，本机 guest）和 Nacos 2.2.3（8848，standalone）。禁止在已有业务库上导入整套脚本。

## 生成本地配置

```powershell
python -B backend/deploy/local/bootstrap.py
```

输入这个独立 MySQL 实例的密码。为兼容 SQL、YAML 和 properties，模板只接受以字母开头的 8 至 64 位字母、数字、下划线组合。脚本不会修改 MySQL 用户。生成结果只保存在已忽略的 `backend/deploy/local/private/`，已有目录时拒绝覆盖。

1. 使用 MySQL 客户端在同一个实例上按编号依次执行 **private 目录中生成的 01 至 07**。源目录里的 SQL 含占位符，不能直接导入。`08-chat-sender-from.sql` 仅用于缺少发送者身份的旧聊天库，升级前先备份并在副本验证。
2. 使用生成的 `application.properties` 配置独立 Nacos 的 `conf` 目录，启动 Redis、RabbitMQ 和 Nacos。核对 `renthousejava-dev` 命名空间下的配置。开发环境关闭了 Nacos 鉴权，仅限本机使用。
3. 按根目录说明完成 Maven 打包。在每个运行 Java 或 Node 的 PowerShell 窗口，先加载同一份配置。

```powershell
Get-Content backend/deploy/local/private/.env | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [Environment]::SetEnvironmentVariable($name, $value, 'Process')
}
```

4. 每条命令使用独立的终端。先启动业务服务及网关，再启动已完成构建的前端。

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

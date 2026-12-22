# 栖间 · 租房系统

租客用微信小程序或 H5 找房、咨询、预约看房。管理员在网页端统一发布房源、确认预约、回复咨询，跟进签约、账单、报修和退租。

![租客从找房到预约的界面原型](prototype/小程序流程.png)

## 快速体验预约流程

本机准备 Node.js 和 npm，开发环境使用 Node.js 24。演示模式的数据保存在内存中，重启后复位。

```sh
git clone https://github.com/gaomeng523/qijian-renthouse.git
cd qijian-renthouse/frontend
npm ci
npm run build
npm run demo
```

1. 打开[租客端预览](http://127.0.0.1:5188/preview)，选一套房，点击「预约看房」，用体验账号登录，选择时段并提交。
2. 打开[管理后台](http://127.0.0.1:5188/)，登录后在预约列表内确认刚才的申请。
3. 回到租客端刷新预约记录，查看状态变化。请使用虚构资料。

![管理端预约列表原型](prototype/05-预约管理.png)

## 仓库导航

| 目录 | 内容 |
| --- | --- |
| [backend](backend) | Java 17、Spring Boot 3.3、Spring Cloud、MyBatis，按业务拆分服务和公共模块 |
| [frontend/admin](frontend/admin) | Vue 3 管理后台 |
| [frontend/src](frontend/src) | uni-app 租客端，共用微信小程序与 H5 业务代码 |
| [prototype](prototype) | 交互原型、流程截图与[设计说明](prototype/设计说明.md) |
| [tests](tests) | 业务回归、临时数据库、浏览器和小程序请求测试 |

后端通过 `meng-gateway` 转发请求，`meng-admin` 和 `meng-portal` 分别处理管理端及租客身份。`meng-house` 负责房源和看房，`meng-chat` 处理咨询，`meng-order` 处理租赁、账单和报修。另有文件服务和微服务模板。详见[后端开发规范](backend/docs/后端开发风格与规范.md)。

## 连接 Java 服务

在仓库根目录执行以下命令。Maven 使用 JDK 17。`-DskipTests` 仍会编译测试代码，避免在未配置隔离环境时启动 Spring 测试。

```sh
cd backend
mvn -B -ntp package -DskipTests
cd ..
```

- **手动联调**请按[本地初始化步骤](backend/deploy/local/README-local.md)生成独立密钥和种子数据，启动 MySQL、Redis、RabbitMQ、Nacos 及 Java 服务。
- **单机试用**可参考 [Docker Compose 打包与启动](backend/deploy/single/README.md)。仅在回环地址提供 Web 服务。
- **微信开发者工具**导入 `frontend/dist/build/mp-weixin`。真机需配置自己的 AppID 和 HTTPS 域名，构建参数见[前端说明](frontend/README.md)。

## 测试

下列脚本按 Windows 编写。先完成 Java 和前端构建，设置 `JAVA_HOME` 指向 JDK 17。离线检查可直接在仓库根目录运行。

```powershell
python -B -X utf8 tests/run.py
```

完整联调需要 Python 3.10+、Node.js、Chrome，以及独立安装的中间件。`MYSQL_TEST_HOME` 指向 MySQL 8.0 安装目录，`REDIS_TEST_EXE` 指向 redis-server.exe，`MIDDLEWARE_HOME` 下应含 `erlang`、`rabbitmq_server-3.13.7` 和 `nacos`（2.2.3）目录。使用无代理干扰的本地回环网络。

```powershell
python -m pip install pymysql cryptography playwright websockets
python -B -X utf8 tests/integration.py
```

脚本新建临时数据目录，检查端口并验证中间件指向，运行数据库升级、验证码、预约、双向聊天、订单、账单和退租等测试，退出时关闭临时服务。微信端检查使用编译产物的请求封装，真机体验仍需开发者工具。

## 使用边界

本项目提供开发与演示配置。短信使用限定测试号码，支付为模拟记账。OSS、地图、微信和真实短信需要自行申请并配置。示例配置、测试验证码和免鉴权的本地中间件仅限隔离环境。请勿上传真实数据、部署包或密钥。

演示照片见[图片来源](frontend/图片来源.md)，图标许可见 [Lucide](frontend/LICENSE-lucide.txt)。

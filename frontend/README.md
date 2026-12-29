# 栖间 · 租房系统前端

## 本地体验

本目录执行 `npm ci`、`npm run build`、`npm run demo`。实测 Node.js 24。管理端打开 http://127.0.0.1:5188/ ，登录后点右上角「打开租客端」。租客端也可以直接打开 http://127.0.0.1:5188/preview 。

在租客端点第一套房源 → 预约看房 → 体验租客账号 → 预约看房 → 提交预约。在管理端刷新列表、确认预约，回租客端刷新查看。两端通过本机演示服务共享内存数据，重启服务复位。请只填虚构资料。演示接口与 Java 网关完全分开，不会自动切换。演示环境的图片上传请用地址输入，文件上传需要真实 OSS 服务。

## AI 助手与运营中心

- 在租客首页打开「AI 找房」，点「登录保存对话」并体验租客账号。选择 4500 元内的整租房，点击「对比前两套」，再输入「帮我约明天下午3点看第一套」。核对确认卡后提交，管理端刷新「看房预约」可查到这笔预约。
- 消息页顶部可回到助手，详情页「问问 AI 这套房」会携带当前房源。导购支持带摘要转人工。切换到租务模式可解读演示账号已有的东方郡租约，或粘贴不含隐私的虚构条款，展开查看出处。
- 管理端「AI 中心」提供监控、知识库和召回调试。「租客管理」详情与「在线咨询」回复抽屉内可查看画像。演示模式采用内存文档与本地匹配规则，向量分、重排分、用量、费用和历史统计均为模拟值，重启后复位。
- `npm.cmd start` 仅转发真实接口。请按[本地说明](../backend/deploy/local/README-local.md#启动-ai-服务)启动 meng-ai 和 Qdrant，核对 09-ai-schema.sql 和 Nacos 的 AI 配置。网关需放行 /ai/nologin/** 并透传 SSE，任一额外反向代理也需禁用事件流缓冲。
- 在 frontend 目录执行 npm.cmd run build 后运行 python tests/smoke/smoke_ai.py（需要 Playwright 和本机 Chrome）。脚本会在随机回环端口启动并关闭演示服务。node tests/smoke/smoke_stream.mjs 可独立验证 UTF-8 分块解析和网关首帧透传。

## 项目结构

| 路径 | 用途 |
|---|---|
| admin | Vue 3 管理端，预约、房源、咨询、租客、订单、账单、工单、参数查看和统计 |
| src | uni-app 租客端，编译为微信小程序和 H5，页面注册在 pages.json |
| src/shared.js | 两端共用的状态、字典和会话转换 |
| demo/server.mjs、demo/gateway.mjs | 本机静态服务与网关转发，默认只监听回环地址 |
| demo/simulation.mjs、photos | 独立演示服务及示意图 |
| dist/admin、dist/build/h5、dist/build/mp-weixin | 三个编译目录 |
| scripts | 图标生成与微信构建产物检查 |
| tests/smoke | 在 frontend 目录执行 `npm run test:smoke` 检查业务规则和流式解析 |
| tests/smoke/smoke.py | Chrome 自动化测试，使用临时演示服务 5193，依赖 Python Playwright 和本机 Chrome |

## 连接 Java 服务

1. 参照[本地初始化步骤](../backend/deploy/local/README-local.md) 准备本地环境，新库核对生成的 01 至 07 数据脚本、09 AI 表结构和 Nacos 网关路由。已有 01 至 07 的数据库升级聊天服务前需要单独应用 08-chat-sender-from.sql，避免重复初始化。启动网关、admin、portal、house、chat、order。文件上传另需 file 和 OSS。
2. 在运行 Node 的终端设置 ADMIN_AES_KEY 环境变量，值与项目 AESUtil 的 16 字节密钥一致。网关兼容层仅在管理端密码登录时按当前 Java 协议转换密码。不要把该变量写进 VITE_ 前缀的客户端配置。
3. 在本目录执行 npm.cmd start。管理端地址为 http://127.0.0.1:5189/ ，H5 为 http://127.0.0.1:5189/m/ 。后端默认为 http://127.0.0.1:18080，可用 GATEWAY 环境变量指定其他本地 HTTP 网关。服务用于本机联调，未配置公网托管和 TLS。
4. 管理员用手机号和密码登录，租客用验证码登录。管理端新增房源后默认下架，需要手动上架。接待账号 ID 默认取当前管理员，在线咨询按登录来源和用户 ID 区分双方，管理员和租客可以同号。原 SQL 中的 example.com 图片是占位地址，正式使用前应替换。房源地图仅展示当前加载范围内有坐标的房源。

## 开发与微信小程序

- 重新构建时先在本目录运行 npm.cmd ci，再执行 npm.cmd run build。单独构建用 build:admin、build:h5、build:wx。开发命令为 npm.cmd run admin、npm.cmd run h5、npm.cmd run wx。
- 以下示例域名需替换成自己的 HTTPS 域名，假设通过 Nginx 的 /api 前缀转发。用 PowerShell 在 frontend 目录执行下面的命令，可生成独立的 dist/build/mp-weixin-cloud 微信开发者工具导入目录。微信后台 request 合法域名填写 `https://rent-api.example.com`，不加 /api。绑定自己的 AppID 后重新构建。

  ```powershell
  $env:VITE_API_BASE = 'https://rent-api.example.com/api'
  $env:UNI_OUTPUT_DIR = Join-Path $PWD 'dist/build/mp-weixin-cloud'
  npm.cmd run build:wx
  Remove-Item Env:VITE_API_BASE, Env:UNI_OUTPUT_DIR
  ```
- 本机联调构建可直接用微信开发者工具导入 dist/build/mp-weixin。当前未绑定真实 AppID。要连接真机，请在 src/manifest.json 的 mp-weixin.appid 中填写自己的 AppID，并按上方云端试用步骤构建。若使用其他环境，可在 .env.local 设置 VITE_API_BASE，直连 Java 网关时省略 /api，通过本项目云端反向代理时保留 /api，地址末尾均不加斜线。配置对应请求和图片域名，按小程序实际能力核对地图及隐私设置。默认回环地址只适用于本机联调。
- 发布前核对 `src/manifest.json` 的 `mp-weixin.appid`，设置正式 `VITE_API_BASE`，执行 `npm.cmd run build:wx` 后运行 `npm.cmd run check:wx-release`。检查默认扫描 `dist/build/mp-weixin`，如设置了 `UNI_OUTPUT_DIR`，请在清除变量前运行。缺少 AppID 或产物含 `127.0.0.1`、`localhost`、`touristappid` 会报错。默认本机联调构建无需通过此检查。
- H5 复用小程序业务代码，列表地图模式只在微信端编译。聊天按会话轮询，租客端每 5 秒、管理端每 6 秒刷新一次。后台切换页面或返回列表时可手动刷新。
- 预约按未来七天的固定时段请求，需管理员确认。程序检查本人同时段重复预约，跨用户容量由业务端决定。租赁流程生成订单，支付为现有接口的模拟记账，未对接微信支付或电子签章。正式发布前仍需验证网关、数据权限、真实图片、真机交互和业务状态流转。
- 演示室内照片来自 Unsplash，素材记录见图片来源.md。图标使用 Lucide。

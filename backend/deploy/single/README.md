# 单机隔离试用

先按仓库首页构建前端和 Java 服务。打包电脑需要 Python 3.10+、Node.js 和 Nacos 2.2.3 解压目录，其中应有 `target/nacos-server.jar` 与 `conf/nacos-logback.xml`。从仓库根目录执行，最后一个参数替换为本机路径。

```sh
python -B backend/deploy/single/package.py trial.tar.gz --nacos /path/to/nacos
```

每次打包都会生成新的 AES 和 JWT 密钥。**压缩包属于私密文件**，只传给一台全新的试用机，禁止上传到仓库或发布页。已有数据库必须保留原配置，不能用新包直接覆盖。

在装有 Docker Compose、Bash、OpenSSL、curl 和 ss 的 Linux 主机上，预留至少 3000 MiB 可用内存及 5 GiB 磁盘。将压缩包复制到仅当前用户可读的目录后运行。

```sh
mkdir -m 700 qijian-trial
tar -xzf trial.tar.gz -C qijian-trial
cd qijian-trial
bash start.sh
```

默认启动独立 MySQL、Redis、RabbitMQ、Nacos、六个 Java 服务和 Web 服务。首次启动会生成 `.env`、`admin.txt` 和初始化文件，后续启动需保留整个目录及数据卷。Web 仅监听 `127.0.0.1:25189`。远程试用可在电脑上运行 `ssh -N -L 25189:127.0.0.1:25189 user@host`，将账号和主机替换为自己的信息，然后打开 [管理端](http://127.0.0.1:25189/) 或 [H5](http://127.0.0.1:25189/m/)。

在解压目录用 `docker compose ps` 查看状态，`docker compose stop` 暂停。预置配置使用模拟短信和支付，不适合直接开放公网。

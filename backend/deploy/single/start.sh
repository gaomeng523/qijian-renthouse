#!/usr/bin/env bash
# 只适用于全新的私有试用环境。原有 MySQL、Redis、Nginx 都不参与启动。
set -euo pipefail
umask 077
cd "$(dirname "$0")"
unset COMPOSE_FILE COMPOSE_PROJECT_NAME
compose() { docker compose --project-name qijian-trial --file compose.yaml "$@"; }
fail() { echo "$1" >&2; exit 1; }
check_capacity() {
    local available
    available=$(awk '/^MemAvailable:/ {print int($2/1024)}' /proc/meminfo)
    echo "当前可用内存 ${available} MiB"
    (( available >= 3000 )) || fail "可用内存不足 3000 MiB，暂缓首次启动。"
    (( $(df -Pm . | awk 'NR==2 {print $4}') >= 5120 )) || fail "部署目录剩余空间不足 5 GiB。"
    [[ -z "$(ss -H -ltn 'sport = :25189')" ]] || fail "25189 已占用。"
}
prepare() {
    local db_root app_pass reg_pass cache_pass mq_pass admin_pass admin_hash
    db_root="R$(openssl rand -hex 20)"
    app_pass="D$(openssl rand -hex 20)"
    reg_pass="N$(openssl rand -hex 20)"
    cache_pass="C$(openssl rand -hex 20)"
    mq_pass="M$(openssl rand -hex 20)"
    admin_pass="A$(openssl rand -hex 9)"
    admin_hash=$(printf %s "$admin_pass" | sha256sum | cut -d' ' -f1)
    mkdir init
    chmod 755 init
    {
        cat templates/web
        printf 'DB_ROOT=%s\nCACHE_PASS=%s\nMQ_PASS=%s\n' "$db_root" "$cache_pass" "$mq_pass"
    } > .env
    { cat templates/admin; echo "$admin_pass"; } > admin.txt
    sed "s/__REG_PASS__/$reg_pass/g" templates/nacos > nacos/conf/application.properties
    for sql in templates/0*.sql; do
        sed -e "s/__APP_PASS__/$app_pass/g" -e "s/__MQ_PASS__/$mq_pass/g" \
            -e "s/__CACHE_PASS__/$cache_pass/g" -e "s/__ADMIN_HASH__/$admin_hash/g" \
            "$sql" > "init/${sql##*/}"
    done
    cat > init/09-users.sql <<SQL
CREATE USER 'tenantapp'@'%' IDENTIFIED BY '$app_pass';
GRANT SELECT,INSERT,UPDATE,DELETE ON renthousejava_dev.* TO 'tenantapp'@'%';
CREATE USER 'registry'@'%' IDENTIFIED BY '$reg_pass';
GRANT SELECT,INSERT,UPDATE,DELETE ON renthousejava_nacos_dev.* TO 'registry'@'%';
CREATE TABLE renthousejava_dev.rent_trial_ready (id INT PRIMARY KEY);
SQL
    chmod 644 init/*.sql
    touch .prepared
}

[[ -f templates/web && -f compose.yaml && -f web/demo/server.mjs ]] || fail "请先解压完整的试用包。"
for tool in openssl sha256sum; do command -v "$tool" >/dev/null || fail "缺少 $tool"; done
if [[ "${1:-}" == --prepare-only ]]; then
    [[ ! -e .env && ! -e init && ! -e admin.txt ]] || fail "已初始化，拒绝覆盖。"
    prepare
    exit 0
fi
for tool in ss curl; do command -v "$tool" >/dev/null || fail "缺少 $tool"; done
docker compose version
docker info >/dev/null
if [[ ! -f .installed ]]; then
    check_capacity
    if [[ ! -f .prepared ]]; then
        [[ ! -e .env && ! -e init && ! -e admin.txt ]] || fail "存在旧配置，拒绝覆盖。"
        volumes=$(docker volume ls -q)
        containers=$(docker ps -aq --filter label=com.docker.compose.project=qijian-trial)
        [[ -z "$containers" && "$volumes" != *qijian-trial_* ]] || fail "已有试用数据卷或容器，请使用原目录。"
        prepare
    fi
fi
[[ -f .prepared && -s .env && -s admin.txt ]] || fail "缺少原配置，拒绝重新初始化。"
compose config -q
if [[ ! -f .installed ]]; then
    compose pull --policy missing
    check_capacity
    touch .installed
elif [[ -z "$(compose ps --status running -q)" ]]; then
    check_capacity
fi
compose up -d mysql redis rabbit nacos
for service in gateway admin portal house chat order web; do
    compose up -d "$service"
done
for i in {1..60}; do
    if curl -fsS --max-time 5 -H 'Content-Type: application/json' -d '{}' \
        http://127.0.0.1:25189/api/portal/home/nologin/houses 2>/dev/null | grep -Eq '"code"[[:space:]]*:[[:space:]]*200000'; then
        echo "房源接口可用。请通过 SSH 本地转发访问 25189，管理员信息保存在当前私有目录的 admin.txt。"
        compose ps
        exit 0
    fi
    sleep 3
done
compose ps
fail "网关检查未通过，请检查服务日志。"

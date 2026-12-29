"""在本机打包已验证的服务，仅供 SSH 隧道试用。"""
import argparse
import io
import os
import re
import tarfile
import sys
from pathlib import Path

here = Path(__file__).resolve().parent
backend = here.parents[1]
frontend = backend.parent / 'frontend'
local = here.parent / 'local'
sys.path.insert(0, str(local))
from bootstrap import credentials, encrypted_phone, PHONE
key, jwt = credentials()
parser = argparse.ArgumentParser()
parser.add_argument('output', type=Path)
parser.add_argument('--nacos', type=Path, default=os.getenv('NACOS_HOME'), required=not os.getenv('NACOS_HOME'))
args = parser.parse_args()


def put(name, value):
    data = value.encode('utf8')
    item = tarfile.TarInfo(name)
    item.size = len(data)
    item.mode = 0o600
    bundle.addfile(item, io.BytesIO(data))


def copy(src, dest):
    if not src.is_file() or src.is_symlink():
        raise ValueError(src)
    bundle.add(src, arcname=dest, recursive=False)


def change(text, old, new):
    if text.count(old) != 1:
        raise ValueError('部署模板与源文件不匹配 ' + old[:18])
    return text.replace(old, new)


with tarfile.open(args.output, 'x:gz', compresslevel=1) as bundle:
    for name in ('compose.yaml', 'start.sh', 'lite.py', 'README.md'):
        put(name, (here / name).read_text('utf8'))
    for name in ('gateway', 'admin', 'portal', 'house', 'chat', 'order'):
        module = backend / ('meng-' + name)
        if name != 'gateway':
            module = module / (module.name + '-service')
        copy(module / 'target' / (module.name + '.jar'), 'jars/' + name + '.jar')
    copy(args.nacos / 'target/nacos-server.jar', 'nacos/nacos-server.jar')
    copy(args.nacos / 'conf/nacos-logback.xml', 'nacos/conf/nacos-logback.xml')
    conf = (local / 'nacos/application.properties').read_text('utf8')
    conf = change(conf, '127.0.0.1:3307/', 'mysql:3306/')
    conf = change(conf, 'db.user.0=root', 'db.user.0=registry')
    conf, count = re.subn(r'(?m)^db.password.0=.*$', 'db.password.0=__REG_PASS__', conf)
    if count != 1:
        raise ValueError('Nacos credentials')
    put('templates/nacos', conf)

    # 新建试用库用 06 中已经包含的新表结构，不运行旧库升级脚本。
    for i in range(1, 8):
        file, = (local / 'sql').glob('0%d-*.sql' % i)
        sql = file.read_text('utf-8-sig')
        if i == 3:
            sql = change(sql, '__ADMIN_PHONE__', encrypted_phone(key))
            if sql.count('__ADMIN_HASH__') != 1:
                raise ValueError('admin seed')
        if i == 4:
            sql = '\n'.join(line for line in sql.splitlines() if not line.startswith('--'))
            sql = change(sql, '127.0.0.1:3307/', 'mysql:3306/')
            sql = change(sql, 'username: root', 'username: tenantapp')
            sql = change(sql, 'username: guest', 'username: qijian')
            sql = change(sql, '      host: 127.0.0.1', '      host: redis\n      password: __CACHE_PASS__')
            sql = change(sql, '    host: 127.0.0.1', '    host: rabbit')
            sql = change(sql, 'minimum-idle: 5', 'minimum-idle: 1')
            sql = change(sql, 'maximum-pool-size: 10', 'maximum-pool-size: 5')
            sql = change(sql, 'org.apache.ibatis.logging.stdout.StdOutImpl',
                         'org.apache.ibatis.logging.nologging.NoLoggingImpl')
            passwords = iter(['__APP_PASS__', '__MQ_PASS__'])
            sql, count = re.subn(r"(?m)^    password: [^'\n]+", lambda m: '    password: ' + next(passwords), sql)
            if count != 2 or 'send-message: false' not in sql:
                raise ValueError('Nacos config')
        if i == 6 and 'sender_from' not in sql:
            raise ValueError('chat schema')
        put('templates/0%d.sql' % i, sql + '\n')

    # 仅修改打包副本中的监听地址，宿主机仍只在回环地址发布。
    server = (frontend / 'demo/server.mjs').read_text('utf8')
    put('web/demo/server.mjs', change(server, ".listen(port, '127.0.0.1'", ".listen(port, '0.0.0.0'"))
    copy(frontend / 'demo/gateway.mjs', 'web/demo/gateway.mjs')
    for directory in ('dist/admin', 'dist/build/h5'):
        root = frontend / directory
        if not (root / 'index.html').is_file():
            raise ValueError(directory)
        for file in root.rglob('*'):
            if file.is_file() and file.suffix != '.map':
                copy(file, 'web/' + file.relative_to(frontend).as_posix())

    put('templates/web', f'ADMIN_AES_KEY={key}\nQIJIAN_JWT_SECRET={jwt}\n')
    put('templates/admin', PHONE + '\n')
print(args.output, args.output.stat().st_size)

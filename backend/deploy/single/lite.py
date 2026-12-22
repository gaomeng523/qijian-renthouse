"""在已准备的私有试用目录中生成单机静态服务地址和 Compose 覆盖文件。"""
from pathlib import Path
import json
import os
import re

os.umask(0o077)
os.chdir(Path(__file__).resolve().parent)
ports = dict(gateway=18080, admin=18081, portal=18083, house=18084, chat=18086, order=18087)
shares = {
    'gateway': 'common redis',
    'admin': 'common redis mysql map caffeine rabbitmq',
    'portal': 'common redis mysql map caffeine sms',
    'house': 'common redis mysql caffeine',
    'chat': 'common redis mysql',
    'order': 'common redis mysql',
}
instances = {'meng-' + name: [{'uri': 'http://%s:%d' % (name, port)}] for name, port in ports.items()}
data = (Path('init') / '04.sql').read_text('utf8')
settings = dict(re.findall(r"\('([\w-]+-dev.yaml)', 'DEFAULT_GROUP', '(.*?)', '', now\(\)", data, re.S))
if len(settings) != 11 or 'send-message: false' not in settings['share-sms-dev.yaml']:
    raise ValueError('Missing private configuration')
if 'jdbc:mysql://mysql:3306/' not in settings['share-mysql-dev.yaml']:
    raise ValueError('Expected isolated database')
common = ['    restart: "no"', '    cgroup_parent: qijiantrial.slice']
lines = ['services:', '  nacos:', '    profiles: [registry-only]']
for name in ('mysql', 'redis', 'rabbit', 'web'):
    lines += ['  ' + name + ':'] + common
for name in ports:
    folder = Path('lite-config') / name
    folder.mkdir(parents=True, exist_ok=True)
    entries = ['share-' + key + '-dev.yaml' for key in shares[name].split()]
    own = 'meng-' + name + '-dev.yaml'
    if own in settings:
        entries.append(own)
    for item in entries:
        (folder / item).write_text(settings[item] + '\n', encoding='utf8')
    env = {
        'JAVA_TOOL_OPTIONS': '-Xms28m -Xmx112m -XX:TieredStopAtLevel=1 -Xss512k -XX:ReservedCodeCacheSize=48m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -Dfile.encoding=UTF-8',
        'SPRING_CLOUD_NACOS_DISCOVERY_ENABLED': 'false',
        'SPRING_CLOUD_NACOS_CONFIG_ENABLED': 'false',
        'SPRING_CLOUD_NACOS_CONFIG_IMPORTCHECK_ENABLED': 'false',
        'SPRING_CONFIG_ADDITIONAL_LOCATION': ','.join('file:/srv/static/' + item for item in entries),
        'SPRING_APPLICATION_JSON': json.dumps({'spring.cloud.discovery.client.simple.instances': instances})
    }
    lines += ['  ' + name + ':'] + common + [
        '    depends_on: !override',
        '      mysql: {condition: service_healthy}',
        '      redis: {condition: service_healthy}',
        '      rabbit: {condition: service_healthy}',
        '    volumes:',
        '      - ./lite-config/' + name + ':/srv/static:ro',
        '    environment:',
    ]
    lines.extend('      ' + key + ': ' + json.dumps(value) for key, value in env.items())
Path('lite.yaml').write_text('\n'.join(lines) + '\n', encoding='utf8')

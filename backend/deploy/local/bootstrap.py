"""生成隔离开发环境的本地配置。只对全新数据库使用一次。"""
import base64
import hashlib
import os
import re
import secrets
import subprocess
from getpass import getpass
from pathlib import Path

PHONE = '13900000000'


def credentials():
    return secrets.token_hex(8), base64.b64encode(secrets.token_bytes(64)).decode()


def encrypted_phone(key):
    script = """
const { createCipheriv } = require('node:crypto')
const cipher = createCipheriv('aes-128-ecb', Buffer.from(process.env.ADMIN_AES_KEY), null)
process.stdout.write(Buffer.concat([cipher.update(process.argv[1]), cipher.final()]).toString('hex'))
"""
    return subprocess.run(['node', '-e', script, PHONE], check=True, capture_output=True,
                          text=True, env=dict(os.environ, ADMIN_AES_KEY=key)).stdout


def seed(sql, key, password):
    if sql.count('__ADMIN_PHONE__') != 1 or sql.count('__ADMIN_HASH__') != 1:
        raise ValueError('管理员初始化模板不匹配')
    return sql.replace('__ADMIN_PHONE__', encrypted_phone(key)).replace(
        '__ADMIN_HASH__', hashlib.sha256(password.encode()).hexdigest())


if __name__ == '__main__':
    os.umask(0o077)
    root = Path(__file__).resolve().parent
    out = root / 'private'
    db = getpass('独立开发库 MySQL 密码（以字母开头，8 至 64 位字母数字或下划线）: ')
    if not re.fullmatch('[A-Za-z][A-Za-z0-9_]{7,63}', db):
        raise SystemExit('密码不符合本地模板要求')
    key, jwt = credentials()
    password = secrets.token_hex(12)
    files = {'.env': f'ADMIN_AES_KEY={key}\nQIJIAN_JWT_SECRET={jwt}\n',
             'admin.txt': f'{PHONE}\n{password}\n'}
    # 08 仅用于旧聊天库升级，新库跳过。
    templates = sorted((root / 'sql').glob('0[1-7]-*.sql'))
    for path in templates + [root / 'sql/09-ai-schema.sql', root / 'nacos/application.properties']:
        text = path.read_text('utf-8-sig').replace('__DB_PASSWORD__', db)
        if path.name.startswith('03'):
            text = seed(text, key, password)
        files[path.name] = text
    out.mkdir(mode=0o700)
    for name, text in files.items():
        (out / name).write_text(text, encoding='utf8', newline='\n')
    print('已生成本机专用文件，禁止提交或分享。目录为', out)

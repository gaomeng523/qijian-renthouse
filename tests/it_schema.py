"""Emit only the schema used by the four isolated Java integration suites."""
from pathlib import Path
import re
import sys

sql = Path(__file__).resolve().parents[1] / 'backend/deploy/local/sql'
house_script = next(sql.glob('05-*.sql')).read_text(encoding='utf8')
house = re.search(r'CREATE TABLE IF NOT EXISTS `house` .*?ENGINE=InnoDB.*?;', house_script, re.S)
if not house:
    raise SystemExit('Cannot locate house DDL')
sys.stdout.reconfigure(encoding='utf-8')
print('USE renthousejava_dev;')
print('CREATE TABLE app_user (id BIGINT PRIMARY KEY) ENGINE=InnoDB;')
print(house.group())
for number in ('07', '09'):
    print(next(sql.glob(number + '-*.sql')).read_text(encoding='utf8'))

"""Fail if Surefire skipped an entire suite or a conditionally enabled test."""
from pathlib import Path
from xml.etree import ElementTree

reports = Path(__file__).resolve().parents[1] / 'backend'
for suite in ('ActionConfirmIT', 'AgentFlowIT', 'KnowledgeMysqlIT', 'OrderAgentMysqlIT'):
    files = list(reports.glob(f'**/target/surefire-reports/TEST-*.{suite}.xml'))
    if len(files) != 1:
        raise SystemExit(f'Expected one test report for {suite}, found {len(files)}')
    result = ElementTree.parse(files[0]).getroot()
    if int(result.get('tests', 0)) == 0 or any(int(result.get(k, 0)) for k in ('skipped', 'errors', 'failures')):
        raise SystemExit(f'Incomplete integration suite: {suite}')
    print(suite, result.get('tests'), 'passed')

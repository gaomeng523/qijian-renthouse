"""Chrome + temporary loopback servers. No Java, credentials or persistent database required."""
from contextlib import contextmanager
from pathlib import Path
import http.client
import json
import os
import socket
import subprocess
import time

from playwright.sync_api import sync_playwright, expect

ROOT = Path(__file__).resolve().parents[2]


@contextmanager
def server():
    with socket.socket() as sock:
        sock.bind(('127.0.0.1', 0))
        port = sock.getsockname()[1]
    env = dict(os.environ, PORT=str(port))
    args = ['node', 'demo/server.mjs', '--demo']
    proc = subprocess.Popen(args, env=env, cwd=ROOT)
    try:
        for _ in range(100):
            if proc.poll() is not None:
                raise RuntimeError('server exited')
            try:
                with socket.create_connection(('127.0.0.1', port), 1):
                    break
            except OSError:
                time.sleep(.05)
        yield f'http://127.0.0.1:{port}'
    finally:
        proc.terminate()
        proc.wait(timeout=5)


def streaming(url):
    conn = http.client.HTTPConnection(url.split('//')[1], timeout=5)
    conn.request('POST', '/api/ai/nologin/chat/stream', json.dumps({'message': '找房'}),
                 {'Accept': 'text/event-stream, application/json', 'Content-Type': 'application/json'})
    resp = conn.getresponse()
    assert resp.getheader('Content-Type').startswith('text/event-stream')
    assert resp.getheader('Cache-Control') == 'no-cache'
    assert resp.getheader('X-Accel-Buffering') == 'no'
    assert resp.readline().strip() == b'event: meta'
    start = time.monotonic()
    body = resp.read().decode()
    assert time.monotonic() - start > .25
    assert body.count('event: delta') > 1
    assert body.index('event: tool_status') < body.index('event: house_cards') < body.index('event: delta') < body.index('event: done')
    conn.close()


def click(page, label):
    page.get_by_text(label, exact=True).last.click()


def exercise(a, m, url):
    def snap(page, name):
        if os.getenv('AI_SCREENSHOTS'):
            folder = ROOT / '.screenshots'
            folder.mkdir(exist_ok=True)
            page.wait_for_timeout(350)
            page.screenshot(path=str(folder / (name+'.png')), animations='disabled')

    def ready():
        expect(m.locator('.entry input')).to_be_enabled()
        expect(m.locator('.assistant')).to_be_visible()

    a.goto(url)
    if os.getenv('AI_SCREENSHOTS'):
        preview = a.context.browser.new_page(viewport=a.viewport_size, device_scale_factor=2)
        preview.on('pageerror', lambda e: errors.append(str(e)))
        preview.on('console', lambda msg: errors.append(msg.text) if msg.type == 'error' else None)
        preview.goto(url+'/preview')
        preview.frame_locator('iframe').locator('.hero').wait_for()
        snap(preview, 'preview')
        preview.close()
    click(a, '进入演示后台')
    a.on('dialog', lambda dialog: dialog.accept())
    click(a, 'AI 中心')
    a.locator('.charts .bar').first.wait_for()
    assert a.locator('.charts .bar').count() == 14
    snap(a, 'ai-monitor')
    click(a, '下一页')
    a.get_by_text('2 /', exact=False).last.wait_for()
    a.locator('.filters select').first.select_option('CHAT_GUIDE')
    a.locator('.filters select').last.select_option('FALLBACK')
    a.get_by_placeholder('用户 ID').fill('21')
    click(a, '查询')
    expect(a.locator('tbody tr').first).to_contain_text('降级')
    a.locator('tbody button').first.click()
    expect(a.locator('.drawer')).to_contain_text('searchHouses')
    snap(a, 'ai-trace')
    a.locator('.close').click()
    click(a, '知识库与索引')
    expect(a.locator('tbody tr')).to_have_count(4)
    click(a, '一键初始化默认知识库')
    a.get_by_text('初始化完成', exact=False).wait_for()
    click(a, '一键全量重建房源向量')
    a.get_by_text('重建完成', exact=False).wait_for()
    snap(a, 'ai-index')
    click(a, '新增文档')
    a.locator('.drawer input').fill('演示验收文档')
    a.locator('.drawer textarea').fill('# 交接\n## 核对\n交接拍照留底')
    click(a, '保存并重新切片')
    expect(a.locator('tbody tr')).to_have_count(5)
    a.locator('tbody tr').first.get_by_text('编辑').click()
    a.locator('.drawer textarea').fill('# 入住\n签名核对\n## 搬出\n交接拍照留底')
    click(a, '保存并重新切片')
    expect(a.locator('tbody tr').first.locator('td').nth(2)).to_have_text('2')
    a.locator('tbody tr').first.get_by_text('删除').click()
    expect(a.locator('tbody tr')).to_have_count(4)
    click(a, 'RAG 召回调试')
    click(a, '测试检索')
    expect(a.locator('.matches tbody tr')).to_have_count(4)
    snap(a, 'ai-rag')
    click(a, '空调自然老化维修')
    expect(a.get_by_placeholder('输入租务问题')).to_have_value('空调自然老化导致故障，维修费用由谁承担？')
    click(a, '测试检索')
    expect(a.locator('.matches tbody tr')).to_have_count(4)
    click(a, '租客管理')
    click(a, '详情')
    tenant = a.get_by_role('dialog', name='租客管理详情')
    expect(tenant.get_by_text('意向区域').locator('..')).to_contain_text('上城区')
    snap(a, 'ai-profile')
    a.keyboard.press('Escape')
    print('Admin monitoring, filtering, index, knowledge CRUD, rerank and profile OK')
    m.goto(url+'/m/')
    m.locator('.hero').wait_for()
    snap(m, 'home')
    m.locator('.ask-ai').click()
    ready()
    snap(m, 'ai-start')
    click(m, '登录保存对话')
    click(m, '体验租客账号')
    m.get_by_text('历史会话', exact=True).wait_for()
    m.locator('.suggest').first.click()
    expect(m.locator('.listing')).to_have_count(4)
    ready()
    snap(m, 'ai-houses')
    click(m, '对比前两套')
    expect(m.locator('.compare')).to_contain_text('宽带')
    expect(m.locator('.compare')).to_contain_text('55.26')
    ready()
    expect(m.locator('.compare .deal')).to_have_count(2)
    snap(m, 'ai-compare')
    m.locator('.entry input').fill('帮我约明天下午3点看第一套')
    click(m, '发送')
    expect(m.locator('.draft')).to_contain_text('待确认')
    ready()
    m.locator('.draft input').last.fill('到门口请联系')
    snap(m, 'ai-book')
    with m.expect_response(lambda r: r.url.endswith('/ai/agent/confirm-action')) as submitted:
        click(m, '确认预约')
    token = submitted.value.request.post_data_json['confirmToken']
    replay = m.request.post(url+'/api/ai/agent/confirm-action',
                            headers={'Authorization': 'Bearer local-demo'},
                            data={'confirmToken': token})
    assert replay.status == 409
    expect(m.locator('.draft')).to_contain_text('预约已提交')
    snap(m, 'ai-submitted')
    click(a, '看房预约')
    first = a.locator('tbody tr').first
    expect(first).to_contain_text('沈一航')
    first.get_by_text('详情').click()
    expect(a.get_by_role('dialog', name='看房预约详情')).to_contain_text('到门口请联系')
    a.keyboard.press('Escape')
    click(m, '＋ 新建对话')
    click(m, '历史会话')
    snap(m, 'ai-history')
    m.locator('.record .fill').first.click()
    expect(m.locator('.draft')).to_contain_text('预约已提交')
    expect(m.locator('.listing')).to_have_count(4)
    click(m, '租务 / 合同排雷')
    click(m, '解读我的当前租约')
    expect(m.locator('.answer').last).to_contain_text('东方郡')
    ready()
    click(m, '粘贴合同条款排雷')
    m.locator('textarea').last.fill('提前退租押金一律不退，电费按表计费。')
    snap(m, 'ai-paste')
    click(m, '开始审查')
    expect(m.locator('.answer').last).to_contain_text('高风险')
    ready()
    snap(m, 'ai-review')
    click(m, '展开 +')
    expect(m.locator('.excerpt').first).to_contain_text('重排匹配分')
    snap(m, 'ai-sources')
    click(m, '收起 −')
    m.locator('.cite').last.click()
    expect(m.locator('.highlighted')).to_contain_text('重排匹配分')
    click(m, '智能找房导购')
    click(m, '转人工管家 ›')
    expect(m.locator('.bubble').last).to_contain_text('【AI 导购摘要】')
    click(a, '在线咨询')
    click(a, '回复')
    chat = a.get_by_role('dialog', name='在线咨询详情')
    expect(chat.get_by_role('log')).to_contain_text('【AI 导购摘要】')
    profile = chat.get_by_role('button', name='AI 客户画像')
    expect(profile).to_have_attribute('aria-expanded', 'false')
    profile.click()
    expect(chat.get_by_text('高意向')).to_be_visible()
    m.go_back()
    m.get_by_text('历史会话', exact=True).wait_for()
    click(m, '历史会话')
    m.locator('.record .fill').first.click()
    expect(m.locator('.sources')).to_have_count(2)
    click(m, '历史会话')
    m.locator('.record').first.get_by_text('删除').click()
    click(m, '确定')
    expect(m.locator('.record')).to_have_count(1)
    guest = m.context.browser.new_page(device_scale_factor=2 if os.getenv('AI_SCREENSHOTS') else 1, viewport={'width': 390, 'height': 844}, has_touch=True)
    guest.on('pageerror', lambda e: errors.append(str(e)))
    guest.on('console', lambda msg: errors.append(msg.text) if msg.type == 'error' else None)
    guest.goto(url+'/m/')
    guest.locator('.hero').click()
    guest.get_by_text('预约看房', exact=True).wait_for()
    snap(guest, 'detail')
    click(guest, '✦ 问问 AI 这套房')
    expect(guest.locator('.listing').first).to_contain_text('春江花月')
    snap(guest, 'ai-context')
    click(guest, '明天下午 3 点看第一套')
    click(guest, '体验租客账号')
    expect(guest.locator('.answer').last).to_contain_text('已有预约')
    expect(guest.locator('.entry input')).to_be_enabled()
    guest.locator('.entry input').fill('帮我约后天下午3点看房源 #1')
    click(guest, '发送')
    expect(guest.locator('.draft').last).to_contain_text('待确认')
    click(guest, '取消')
    expect(guest.locator('.draft').last).to_contain_text('本次已取消')
    expect(guest.locator('.entry input')).to_be_enabled()
    guest.locator('.entry input').fill('帮我约后天下午4点看房源 #1')
    click(guest, '发送')
    expect(guest.locator('.draft').last).to_contain_text('待确认')
    expect(guest.locator('.entry input')).to_be_enabled()
    guest.evaluate('() => { const now = Date.now; Date.now = () => now() + 601000 }')
    expect(guest.locator('.draft').last).to_contain_text('确认已过期')
    expect(guest.locator('.draft button')).to_have_count(0)
    print('Confirmation cancellation and client-side expiry OK')
    guest.go_back()
    guest.get_by_text('房源介绍', exact=True).wait_for()
    guest.goto(url+'/m/#/pages/inbox')
    guest.get_by_text('栖间 AI 租住顾问', exact=True).last.wait_for()
    snap(guest, 'inbox')
    guest.get_by_text('栖间 AI 租住顾问', exact=True).last.click()
    guest.locator('.suggest').first.wait_for()
    guest.locator('.suggest').first.click()
    guest.locator('.stop').click()
    expect(guest.locator('.entry input')).to_be_enabled()
    expect(guest.locator('.answer').last).to_contain_text('已停止生成')
    guest.locator('.entry input').fill('对比三套房源 #1 #2 #3')
    click(guest, '发送')
    expect(guest.locator('.compare .header .value')).to_have_count(3)
    expect(guest.locator('.entry input')).to_be_enabled()
    label = guest.locator('.compare .labels').first
    x = label.bounding_box()['x']
    start = guest.locator('.compare .header .value').first.bounding_box()['x']
    guest.locator('.compare').hover()
    guest.mouse.wheel(180, 0)
    guest.wait_for_function("""start => document.querySelector('.compare .header .value')
                            .getBoundingClientRect().x < start - 30""", arg=start, timeout=2000)
    assert abs(label.bounding_box()['x'] - x) < 1
    print('Stream stop, retry, three-way comparison and sticky labels OK')
    guest.close()
    print('Guest, context house, login, conflict check and history deletion OK')
    print('Tenant search, compare, booking, admin sync, history, contract citations and handoff OK')


with server() as url, sync_playwright() as driver:
    streaming(url)
    browser = driver.chromium.launch(channel='chrome')
    mobile = browser.new_page(device_scale_factor=2 if os.getenv('AI_SCREENSHOTS') else 1, viewport={'width': 390, 'height': 844}, has_touch=True)
    admin = browser.new_page(device_scale_factor=2 if os.getenv('AI_SCREENSHOTS') else 1, viewport={'width': 1440, 'height': 1000})
    errors = []
    for page in (mobile, admin):
        page.set_default_timeout(6000)
        page.on('pageerror', lambda e: errors.append(str(e)))
        page.on('console', lambda msg: errors.append(msg.text) if msg.type == 'error' else None)
        page.on('response', lambda r: errors.append(f'{r.status} {r.url}') if r.status >= 400 else None)
    try:
        exercise(admin, mobile, url)
        assert not errors, errors
        print('SSE framing, browser consoles and HTTP responses OK')
    except Exception:
        print(errors)
        for page in (mobile, admin):
            print(page.url, page.locator('body').inner_text()[-600:])
        raise
    finally:
        browser.close()

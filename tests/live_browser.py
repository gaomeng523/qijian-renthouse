"""Browser regression for the isolated stack started by integration.py."""
from pathlib import Path
from urllib.parse import urlsplit
import re
import json
from websockets.sync.client import connect
import secrets
import subprocess
import sys
from playwright.sync_api import sync_playwright, expect
import pymysql
from integration import base, local, host, ports, verify_stack

import os
from bootstrap import PHONE
admin_phone = PHONE
admin_password = os.environ['QIJIAN_ADMIN_PASSWORD']
code = '123456'
phone = '13800000001'
tag = secrets.token_hex(3)
title = '联调公寓' + tag
ticket = '水龙头漏水' + tag
user = '联调租客' + tag
errors, responses, passed = [], [], []
search = '/portal/home/nologin/houses'


def log(*args):
    print(*args, flush=True)


def check(name):
    if errors:
        raise AssertionError(errors)
    passed.append(name)
    log('PASS', len(passed), name)


def observe(r):
    path = urlsplit(r.url).path
    if not path.startswith('/api/'):
        return
    try:
        obj = r.json()
    except Exception:
        errors.append((path, r.status, 'no json'))
        return
    responses.append((path, obj.get('data')))
    if not r.ok or obj.get('code') != 200000:
        errors.append((path, r.status, obj.get('code')))
        log('API ERROR', errors[-1], re.sub(r'[A-Za-z0-9_.-]{6,}', '***', str(obj.get('msg')))[:90])


def result(path):
    return next(value for key, value in reversed(responses) if key == '/api' + path)


def click(page, label):
    page.get_by_text(label, exact=True).last.click()
    page.wait_for_timeout(420)


def visible(page, label):
    page.get_by_text(label, exact=True).last.wait_for()


def row(a, value):
    return a.locator('tbody tr').filter(has_text=value).first


def tab(m, label):
    m.locator('.uni-tabbar__item').filter(has_text=label).click()
    m.wait_for_timeout(450)


def mine(m, label):
    m.locator('.field:visible').filter(has_text=label).click()
    m.wait_for_timeout(450)


def back(m):
    m.go_back()
    m.wait_for_timeout(550)


def houses(m, **params):
    r = m.request.post(base + '/api' + search, data=params)
    assert r.ok and r.json()['code'] == 200000
    return r.json()['data']


def packet(ws, kind):
    obj = json.loads(ws.recv(timeout=6))
    assert obj['type'] == kind, obj['type']
    return obj['data']


def unread(page, uid, headers):
    obj = page.request.get(base + '/api/chat/message/unread_count?userId=' + str(uid), headers=headers).json()
    assert obj['code'] == 200000
    return obj['data']


def check_code(m):
    path = base + '/api/portal/user/'
    test_phone = '13800000002'
    send = path + 'send_code?phone='
    login = path + 'login/code'
    assert m.request.get(send + '123').status == 400
    denied = m.request.get(send + '13800000003')
    assert denied.status == 403 and denied.json()['code'] == 403001
    denied = m.request.post(login, data={'phone': '13800000003', 'code': code})
    assert denied.status == 403 and denied.json()['code'] == 403001
    response = m.request.get(send + test_phone)
    assert response.ok and response.json()['code'] == 200000 and not response.json().get('data')
    assert code not in response.text()
    repeat = m.request.get(send + test_phone)
    assert repeat.status == 429 and repeat.json()['code'] == 429001
    for attempt in range(5):
        r = m.request.post(login, data={'phone': test_phone, 'code': '000000'})
        assert (r.status, r.json()['code']) == ((400, 400002) if attempt < 4 else (429, 429002))
    expired = m.request.post(login, data={'phone': test_phone, 'code': code})
    assert expired.status == 400 and expired.json()['code'] == 400001
    check('测试手机号限制、验证码不回显、发送间隔、五次输错后失效')


def conflict(m, path, expected, data=None):
    token = result('/portal/user/login/code')['accessToken']
    response = m.request.post(base + '/api/order/' + path, data=data or {},
                              headers={'Authorization': 'Bearer ' + token})
    assert response.status == 409 and response.json()['code'] == expected, (path, response.status, response.json()['code'])
    assert response.json()['msg']
    log('PASS HTTP 409', path.split('?')[0], expected)


def test(a, m):
    assert a.request.get(base + '/mode.json').json()['demo'] is False
    check_code(m)
    m.goto(base + '/m/')
    m.locator('.hero').wait_for()
    pages = [houses(m, pageNo=n, pageSize=1, sortBy='price_asc') for n in (1, 2, 3)]
    assert pages[0]['totalPages'] == pages[0]['totals'] >= 3
    assert len({p['list'][0]['id'] for p in pages}) == 3
    prices = [float(p['list'][0]['price']) for p in pages]
    assert prices == sorted(prices)
    assert result('/portal/home/nologin/dicts') and result('/portal/home/nologin/hot_cities')
    check('非演示首页、城市、字典、房源排序与分页')
    a.goto(base + '/')
    a.locator('input[autocomplete=username]').fill(admin_phone)
    a.locator('input[type=password]').fill(admin_password)
    click(a, '登录')
    a.locator('aside').wait_for()
    click(a, '工作台')
    expect(a.locator('.metrics strong')).to_have_count(4)
    click(a, '系统参数')
    a.locator('.pager').wait_for()
    check('管理员密码登录、工作台和系统参数')
    click(a, '房源管理')
    click(a, '新增房源')
    a.locator('.drawer input').first.fill(title)
    a.locator('.drawer input').nth(1).fill('测试路一号')
    for at, value in [(0, '杭州'), (2, '西湖区'), (4, '2600'), (5, '55'), (13, '联调花园')]:
        a.locator('.drawer .fields input').nth(at).fill(value)
    a.locator('.drawer .check').first.click()
    click(a, '保存为下架房源')
    r = row(a, title)
    expect(r).to_contain_text('已下架')
    assert houses(m, keyword=title)['totals'] == 0
    r.get_by_text('编辑').click()
    a.locator('.drawer .fields input').nth(4).fill('2700')
    click(a, '保存修改')
    expect(r).to_contain_text('2700')
    check('新增、编辑房源，下架期间租客搜索不可见')
    r.get_by_text('上架', exact=True).click()
    expect(r).to_contain_text('已上架')
    m.locator('.search input').fill(title)
    click(m, '搜索')
    visible(m, '联调花园')
    assert result(search)['totals'] == 1
    click(m, '联调花园')
    visible(m, '预约看房')
    h = result('/house/nologin/detail')
    assert h['title'] == title and float(h['price']) == 2700 and h['landlordId']
    check('后台上架，租客关键词搜索，进入详情核对租金和接待人')
    click(m, '预约看房')
    m.locator('.field input:visible').first.fill(phone)
    click(m, '获取验证码')
    assert result('/portal/user/send_code') is None
    m.locator('.field input:visible').last.fill(code)
    click(m, '登录 / 注册')
    visible(m, '预约看房')
    m.wait_for_timeout(500)
    assert result('/portal/user/login_info/get')['userId']
    used = m.request.post(base + '/api/portal/user/login/code', data={'phone': phone, 'code': code})
    assert used.status == 400 and used.json()['code'] == 400001
    click(m, '♡')
    visible(m, '♥')
    check('新租客验证码注册登录、回到原房源、收藏')
    click(m, '预约看房')
    m.locator('.field input:visible').first.fill(user)
    with m.expect_request('**/api/order/appointment/create') as appointment:
        click(m, '提交预约')
    visible(m, '待确认')
    conflict(m, 'appointment/create', 409001, appointment.value.post_data_json)
    click(a, '看房预约')
    r = row(a, title)
    expect(r).to_contain_text(user)
    r.get_by_text('确认预约').click()
    expect(r).to_contain_text('已确认')
    click(m, '刷新')
    visible(m, '已确认')
    check('提交预约，后台确认，租客刷新状态一致')
    click(m, '查看房源')
    click(m, '在线咨询')
    m.locator('input:visible').last.wait_for()
    session = result('/chat/session/create')
    assert session['userId'] == result('/portal/user/login_info/get')['userId']
    assert session['targetId'] == result('/admin/sys_user/login_info/get')['userId']
    assert session['userId'] == session['targetId'], 'Expected a first tenant and admin with matching IDs'
    app = {'Authorization':'Bearer ' + result('/portal/user/login/code')['accessToken']}
    admin = {'Authorization':'Bearer ' + result('/admin/sys_user/login/password')['accessToken']}
    uri = f"ws://{host}:{ports['chat']}/ws/chat"
    with connect(uri, additional_headers=app, proxy=None) as tenant, connect(uri, additional_headers=admin, proxy=None) as operator:
        assert packet(tenant, 'CONNECTED')['userFrom'] == 'app'
        assert packet(operator, 'CONNECTED')['userFrom'] == 'sys'
        m.locator('input:visible').last.fill('在哪里见面' + tag)
        click(m, '发送')
        assert packet(operator, 'CHAT')['senderFrom'] == 'app'
        assert unread(m, session['userId'], app) == 0
        assert unread(a, session['targetId'], admin) == 1
        click(a, '在线咨询')
        r = row(a, title)
        expect(r).to_contain_text('在哪里见面' + tag)
        with a.expect_response('**/api/chat/message/read?*') as read:
            r.get_by_text('回复').click()
        assert read.value.ok
        expect(a.locator('.drawer')).to_contain_text('在哪里见面' + tag)
        assert unread(a, session['targetId'], admin) == 0
        a.locator('.drawer input').fill('小区正门' + tag)
        with a.expect_response('**/api/chat/message/send'):
            click(a, '发送')
        assert packet(tenant, 'CHAT')['senderFrom'] == 'sys'
        m.locator('.bubble').filter(has_text='小区正门' + tag).last.wait_for(timeout=12000)
        expect(m.locator('.mine .bubble')).to_have_count(1)
        expect(m.locator('.mine .bubble')).to_have_text('在哪里见面' + tag)
        expect(m.locator('.bubble')).to_have_count(2)
        m.wait_for_timeout(350)
        assert unread(m, session['userId'], app) == 0
        check('同号聊天身份、WebSocket 双向推送、双方未读数和气泡方向')
    a.locator('.close').click()
    check('租客咨询、后台回复、租客收到消息')
    fixture = dict(token=result('/portal/user/login/code')['accessToken'], userId=session['userId'],
                   sessionId=session['id'], houseId=session['houseId'])
    subprocess.run(['node', Path(__file__).with_name('wx_api.cjs')], input=json.dumps(fixture).encode(),
                   timeout=25, check=True)
    check('微信小程序编译产物的请求封装直连临时网关，核对房源、登录态、会话和消息')
    back(m)
    click(m, '查看租赁费用并申请租赁 ›')
    m.locator('.field input:visible').first.fill(user)
    click(m, '提交租赁订单')
    click(m, '确定')
    visible(m, '待支付')
    click(m, '模拟支付')
    click(m, '确定')
    visible(m, '租赁中')
    click(a, '租赁订单')
    expect(row(a, title)).to_contain_text('租赁中')
    order = next(o for o in result('/order/rental/list') if o['houseTitle'] == title)
    conflict(m, 'rental/pay?orderId=' + str(order['id']), 409003)
    assert float(order['totalAmount']) == 5400
    assert houses(m, keyword=title)['totals'] == 0
    check('租约创建、首期模拟支付、出租后从可租列表移除')
    click(m, '报修')
    m.locator('input:visible').last.fill(ticket)
    m.locator('textarea:visible').last.fill('厨房需要维修')
    click(m, '提交工单')
    click(a, '服务工单')
    r = row(a, ticket)
    r.get_by_text('详情').click()
    a.locator('.drawer textarea').fill('已派单')
    a.locator('.drawer button').filter(has_text='处理中').click()
    expect(r.locator('em')).to_have_text('处理中')
    check('租客报修、后台受理')
    click(a, '租金账单')
    expect(a.locator('tbody tr')).to_have_count(10)
    bills = [b for b in result('/order/bill/list') if b['orderNo'] == order['orderNo']]
    assert len(bills) == 12 and sum(b['status'] == 'PAID' for b in bills) == 1
    check('生成 12 期账单，首期已付、后台分页')
    assert sum(float(b['amount']) for b in bills) == 35100
    click(a, '下一页')
    a.locator('.pager').get_by_text('上一页').wait_for()
    expect(a.locator('.pager button').first).to_be_enabled()
    click(a, '服务工单')
    row(a, ticket).get_by_text('详情').click()
    a.locator('.drawer textarea').fill('已更换水龙头')
    a.locator('.drawer button').filter(has_text='已解决').click()
    expect(row(a, ticket).locator('em')).to_have_text('已解决')
    m.goto(base + '/m/?resume=' + tag)
    m.locator('.hero').wait_for()
    tab(m, '我的')
    mine(m, '报修与反馈')
    visible(m, '已解决')
    expect(m.locator('.card:visible').last).to_contain_text('已更换水龙头')
    check('后台办结工单，租客查看处理意见')
    back(m)
    mine(m, '租金账单')
    expect(m.locator('.badge.UNPAID:visible')).to_have_count(11)
    m.get_by_text('模拟支付', exact=True).first.click()
    click(m, '确定')
    expect(m.locator('.badge.PAID:visible')).to_have_count(2)
    click(a, '租金账单')
    click(a, '已支付')
    paid = [b for b in result('/order/bill/list') if b['orderNo'] == order['orderNo'] and b['status'] == 'PAID']
    assert len(paid) == 2 and sum(float(b['amount']) for b in paid) == 8100
    conflict(m, 'bill/pay?billId=' + str(paid[0]['id']), 409005)
    check('单期模拟支付，后台核对已付期数和金额')
    back(m)
    mine(m, '我的租约')
    click(m, '办理退租')
    click(m, '确定')
    visible(m, '已退租')
    click(a, '租赁订单')
    expect(row(a, title)).to_contain_text('已退租')
    back(m)
    mine(m, '租金账单')
    expect(m.locator('.badge.CANCELLED:visible')).to_have_count(10)
    expect(m.locator('.badge.PAID:visible')).to_have_count(2)
    assert houses(m, keyword=title)['totals'] == 1
    conflict(m, 'rental/terminate?orderId=' + str(order['id']), 409004)
    check('退租后保留已付、取消剩余 10 期、房源重新上架')
    back(m)
    mine(m, '资料设置')
    m.locator('.field input:visible').first.fill(user)
    click(m, '保存')
    visible(m, user)
    click(a, '租客管理')
    a.locator('.search input').fill(phone)
    click(a, '查询')
    expect(row(a, user)).to_contain_text(phone[:3] + '****' + phone[-4:])
    check('资料更新、后台按手机号查询、显示脱敏手机号')
    tab(m, '消息')
    m.locator('.soft:visible').filter(has_text='系统通知').click()
    click(m, '全部已读')
    assert all(n['isRead'] for n in result('/order/notification/list'))
    back(m)
    m.get_by_text('0 条未读 ›', exact=True).wait_for()
    check('通知中心全部已读，消息页未读数归零')
    tab(m, '收藏')
    m.locator('.card:visible').filter(has_text=title).click()
    click(m, '查看租赁费用并申请租赁 ›')
    click(m, '提交租赁订单')
    click(m, '确定')
    click(m, '取消订单')
    click(m, '确定')
    visible(m, '已取消')
    assert houses(m, keyword=title)['totals'] == 1
    cancelled = next(o for o in result('/order/rental/list') if o['status'] == 'CANCELLED' and o['houseTitle'] == title)
    conflict(m, 'rental/cancel?orderId=' + str(cancelled['id']), 409004)
    check('重新申请后取消未付款订单，房源保持上架')
    m.goto(base + '/m/?again=' + tag)
    m.locator('.hero').wait_for()
    tab(m, '预约')
    click(a, '看房预约')
    row(a, title).get_by_text('完成看房').click()
    expect(row(a, title)).to_contain_text('已完成')
    click(m, '刷新')
    visible(m, '已完成')
    click(m, '查看房源')
    click(m, '预约看房')
    click(m, '提交预约')
    visible(m, '待确认')
    click(m, '取消预约')
    click(m, '确定')
    visible(m, '已取消')
    click(a, '刷新')
    expect(a.locator('tbody tr').filter(has_text=title).filter(has_text='已取消')).to_have_count(1)
    conflict(m, 'appointment/status', 409007, {'id': result('/order/appointment/create'), 'status': 'CANCELLED'})
    check('完成看房，重新预约并取消，后台同步')
    tab(m, '收藏')
    click(m, '移除')
    visible(m, '暂无记录')
    tab(m, '我的')
    mine(m, '浏览历史')
    visible(m, title)
    click(m, '清空')
    click(m, '确定')
    visible(m, '暂无记录')
    check('移除收藏、查看及清空历史')
    back(m)
    click(m, '退出登录')
    click(m, '确定')
    visible(m, '登录 / 注册')
    click(a, '退出')
    visible(a, '登录')
    check('两端退出登录')


def verify_db(folder):
    pw = re.search("IDENTIFIED BY '([^']+)'", (folder / 'init.sql').read_text())[1]
    with pymysql.connect(host=host, port=ports['mysql'], user='root', password=pw,
                         database='renthousejava_dev', connect_timeout=4) as db, db.cursor() as c:
        # 手机号以密文保存，临时库中应当只有验证成功的租客。
        c.execute("SELECT id, nick_name FROM app_user")
        assert c.fetchall() == ((result('/portal/user/login_info/get')['userId'], user),)
        c.execute('SELECT id, status FROM house WHERE title=%s', (title,))
        rows = c.fetchall()
        assert len(rows) == 1 and rows[0][1] == 'UP'
        hid = rows[0][0]
        for table, expected in [
            ('rental_order', {'TERMINATED':1, 'CANCELLED':1}),
            ('rental_bill', {'PAID':2, 'CANCELLED':10}),
            ('house_appointment', {'COMPLETED':1, 'CANCELLED':1}),
            ('house_repair', {'RESOLVED':1}),
        ]:
            c.execute('SELECT status, count(*) FROM ' + table + ' WHERE house_id=%s GROUP BY status', (hid,))
            assert dict(c.fetchall()) == expected, table
        c.execute('SELECT count(*), sum(is_read) FROM chat_message WHERE house_id=%s', (hid,))
        assert c.fetchone() == (2, 2)
        c.execute('SELECT sender_from FROM chat_message WHERE house_id=%s ORDER BY id', (hid,))
        assert c.fetchall() == (('app',), ('sys',))
        c.execute('SELECT sum(amount) FROM rental_bill WHERE house_id=%s AND status=%s', (hid, 'PAID'))
        assert c.fetchone()[0] == 8100
        for table in ('house_favorite', 'house_browse_history'):
            c.execute('SELECT count(*) FROM ' + table + ' WHERE house_id=%s', (hid,))
            assert c.fetchone()[0] == 0
    check('独立查询 MySQL 核对房态、预约、聊天、租约、账单、工单、收藏与足迹')


def allow_local(route):
    if route.request.url.startswith(base + '/'):
        route.continue_()
    else:
        route.abort()


def run(folder):
    verify_stack(folder)
    with sync_playwright() as p:
        b = p.chromium.launch(channel='chrome')
        a = b.new_page(viewport={'width':1440, 'height':1000})
        m = b.new_page(viewport={'width':390, 'height':844}, has_touch=True)
        try:
            for page in (a, m):
                page.route('**/*', allow_local)
                page.set_default_timeout(8000)
                page.on('dialog', lambda d: d.accept())
                page.on('pageerror', lambda e: errors.append(('JS', str(e)[:90])))
                page.on('response', observe)
            test(a, m)
            verify_db(folder)
            assert not errors, errors
            log('RESULT', len(passed), 'passed,', len(set(k for k, v in responses)), 'API paths, 0 errors')
        except Exception:
            log('Recent API paths', [k for k, v in responses[-8:]], errors)
            log('Tenant page', urlsplit(m.url).fragment.split('?')[0])
            raise
        finally:
            b.close()


if __name__ == '__main__':
    run(Path(sys.argv[1]))

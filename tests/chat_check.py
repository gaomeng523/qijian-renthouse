"""Exercise H5 chat against an isolated demo server with 125 messages."""
from pathlib import Path
import os
import socket
import subprocess
from playwright.sync_api import sync_playwright, expect

with socket.socket() as sock:
    sock.bind(("127.0.0.1", 0))
    port = sock.getsockname()[1]
base = f"http://127.0.0.1:{port}"
frontend = Path(__file__).resolve().parents[1] / "frontend"
server = subprocess.Popen(["node", "demo/server.mjs", "--demo"], cwd=frontend, env=dict(os.environ, PORT=str(port)))
try:
    with sync_playwright() as p:
        b = p.chromium.launch(channel="chrome")
        m = b.new_page(viewport={"width":390, "height":844}, has_touch=True)
        m.set_default_timeout(6000)
        assert m.request.get(base+"/mode.json").json()["demo"] and server.poll() is None
        m.goto(base+"/m/")
        m.locator(".hero").click()
        m.get_by_text("在线咨询",exact=True).click()
        m.get_by_text("体验租客账号",exact=True).click()
        m.wait_for_timeout(650)
        chat = m.request.post(base+"/api/chat/session/create", data={
            "userId":21, "targetId":10, "houseId":1, "houseTitle":"Test"}).json()["data"]
        def send(n):
            payload = dict(sessionId=chat["id"], receiverId=21, senderId=10, content=f"message {n}")
            assert m.request.post(base+"/api/chat/nologin/send", data=payload).json()["code"]==200000
        for i in range(125):
            send(i)
        m.get_by_text("在线咨询",exact=True).click()
        bubbles = m.locator(".bubble")
        expect(bubbles).to_have_count(30)
        for count in [60,90,120,125]:
            m.get_by_text("加载更早消息",exact=True).click()
            expect(bubbles).to_have_count(count)
        assert bubbles.all_text_contents()==[f"message {i}" for i in range(125)]
        print("PASS 125 messages in order without duplicates")
        send(125)
        expect(bubbles).to_have_count(126,timeout=8500)
        assert bubbles.all_text_contents()==[f"message {i}" for i in range(126)]
        print("PASS polling keeps all pages")
        for i in range(126, 164):
            send(i)
        expect(bubbles).to_have_count(164,timeout=12000)
        assert bubbles.all_text_contents()==[f"message {i}" for i in range(164)]
        print("PASS polling catches up after a burst of 38 messages")
        b.close()
finally:
    server.terminate()
    server.wait()


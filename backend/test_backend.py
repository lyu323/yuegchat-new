#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""后端自检：HTTP 状态/去重/离线队列/ACK + TCP hello/msg/ping，零第三方依赖"""
import json, os, socket, subprocess, sys, tempfile, time, urllib.request

HERE = os.path.dirname(os.path.abspath(__file__))
PORT = 47932
TCP = 47933


def req(path, obj=None):
    data = json.dumps(obj, ensure_ascii=False).encode("utf-8") if obj is not None else None
    r = urllib.request.Request("http://127.0.0.1:%d%s" % (PORT, path), data=data,
                               headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(r, timeout=5) as f:
        return json.loads(f.read().decode("utf-8"))


def read_until(f, t, max_lines=20):
    """跳过 hello 后服务端主动推送的 peers / 离线补发消息，直到目标类型"""
    for _ in range(max_lines):
        line = f.readline()
        if not line:
            return {}
        o = json.loads(line.decode())
        if o.get("t") == t:
            return o
    return {}


def main():
    db = os.path.join(tempfile.gettempdir(), "yuegchat_backend_test.db")
    if os.path.exists(db): os.remove(db)
    p = subprocess.Popen([sys.executable, os.path.join(HERE, "server.py"),
                          "--host", "127.0.0.1", "--http-port", str(PORT),
                          "--tcp-port", str(TCP), "--db", db, "--ttl", "600"],
                         stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
    ok = 0
    try:
        for _ in range(30):
            try:
                if req("/api/health")["ok"]: break
            except Exception:
                time.sleep(0.2)
        assert req("/api/status")["ok"] is True; ok += 1
        print("✔ /api/status")
        r1 = req("/api/message", {"from": "ygAAAAAAAAAAAA", "name": "测试A",
                                  "text": "YGE1:{\"v\":1,\"msgId\":\"test-001\",\"type\":\"msg\",\"payload\":\"你好\"}"})
        assert r1["ok"] is True and r1["msgId"] == "test-001"; ok += 1
        print("✔ POST /api/message 提取 YGE1 msgId")
        r2 = req("/api/message", {"from": "ygAAAAAAAAAAAA", "name": "测试A",
                                  "text": "YGE1:{\"v\":1,\"msgId\":\"test-001\",\"type\":\"msg\",\"payload\":\"你好\"}"})
        assert r2["duplicate"] is True; ok += 1
        print("✔ 重复 msgId 去重")
        r3 = req("/api/message", {"from": "ygBBBBBBBBBBBB", "name": "测试B",
                                  "text": "SECURE2:YG2:AbCdEf0123456789"})
        assert r3["ok"] is True; ok += 1
        print("✔ SECURE2/YG2 密文原样透传")
        msgs = req("/api/messages?peer=ygAAAAAAAAAAAA")["messages"]
        assert any(m["msgId"] == "test-001" for m in msgs)
        assert any(m["crypto"] == "SECURE2" or m["crypto"] == "YG2" for m in msgs); ok += 1
        print("✔ /api/messages 密文与信封可读、crypto 标记正确")
        assert req("/api/ack", {"msgId": "test-001"})["ok"] is True; ok += 1
        print("✔ POST /api/ack")
        assert req("/api/friend", {"from": "ygAAAAAAAAAAAA", "name": "测试A"})["ok"] is True; ok += 1
        print("✔ POST /api/friend")
        # TCP 行协议
        s = socket.create_connection(("127.0.0.1", TCP), timeout=5)
        f = s.makefile("rwb")
        f.write((json.dumps({"t": "hello", "id": "ygCCCCCCCCCCCC", "name": "测试C"}) + "\n").encode()); f.flush()
        hello = read_until(f, "hello"); assert hello["t"] == "hello"; ok += 1
        print("✔ TCP hello 注册")
        f.write((json.dumps({"t": "msg", "from": "ygCCCCCCCCCCCC", "to": "",
                             "text": "YG2:tcp-cipher"}) + "\n").encode()); f.flush()
        ack = read_until(f, "ack"); assert ack["t"] == "ack" and ack["msgId"]; ok += 1
        print("✔ TCP msg → ack 与离线队列")
        f.write((json.dumps({"t": "ping"}) + "\n").encode()); f.flush()
        pong = read_until(f, "pong"); assert pong["t"] == "pong"; ok += 1
        print("✔ TCP ping/pong 心跳")
        peers = req("/api/peers"); assert peers["ok"] is True; ok += 1
        print("✔ /api/peers")
        s.close()
        print("\n后端自检 %d/11 全部通过" % ok)
    finally:
        p.terminate()
        try: p.wait(timeout=5)
        except Exception: p.kill()
        if os.path.exists(db): os.remove(db)
    return 0 if ok == 11 else 1


if __name__ == "__main__":
    sys.exit(main())

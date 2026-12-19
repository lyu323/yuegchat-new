#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
YUegChat 局域网后端服务（零第三方依赖，Python 3.8+ 直接运行）

与 App 内置协议完全兼容：
  HTTP 47832  GET  /                    状态页 HTML
              GET  /api/status          服务/账号/队列状态
              GET  /api/peers           在线连接
              GET  /api/messages?peer=x 与某账号的消息（含密文，原样返回）
              POST /api/message        {"from","name","text"} 收消息（落库+转发）
              POST /api/friend         {"from","name"} 建立好友关系
              POST /api/ack            {"msgId"} 确认投递
              GET  /api/health         健康检查
  TCP  47833  JSON 行协议
              {"t":"hello","id":..,"name":..}   注册
              {"t":"msg","to":..,"text":..}     发消息（to 为空=广播）
              {"t":"ping"}                      心跳 → pong

设计原则：
  · YGE1: 版本化信封 / YG2: 本地认证密文 / SECURE2: 端到端密文 一律原样透传，
    后端不解密、不解析业务内容，只按 msgId 去重、按 to 路由、按 TTL 清理。
  · 设备不在线时消息进 SQLite 离线队列，上线用 /api/messages?peer= 拉取。
  · 默认只在局域网监听；可加 --token 做简单鉴权，不需要公网/云账号/推送。
"""
import argparse
import hashlib
import json
import os
import socket
import socketserver
import sqlite3
import sys
import threading
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

VERSION = "yuegchat-backend/1.0.0"
HTTP_PORT = 47832
TCP_PORT = 47833
ENC_PREFIXES = ("YG2:", "SECURE2:", "SECURE1:", "YGE1:", "YUEGSEC:", "YUEGPAY:")

CFG = {"token": "", "ttl": 86400, "db": "yuegchat_backend.db", "host": "0.0.0.0"}
DB_LOCK = threading.RLock()
CONNS = {}                      # id -> dict(socket, out, name, ip, last_seen)
CONNS_LOCK = threading.RLock()
START = time.time()


# ------------------------------ 存储层 ------------------------------
def db():
    con = sqlite3.connect(CFG["db"], check_same_thread=False, timeout=5)
    con.row_factory = sqlite3.Row
    return con


def init_db():
    with DB_LOCK:
        c = db()
        c.executescript("""
        PRAGMA journal_mode=WAL;
        CREATE TABLE IF NOT EXISTS messages(
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            msg_id TEXT UNIQUE NOT NULL,
            from_id TEXT, name TEXT, to_id TEXT DEFAULT '',
            text TEXT, crypto TEXT DEFAULT 'none',
            created_at INTEGER, ttl INTEGER DEFAULT 86400000,
            delivered INTEGER DEFAULT 0);
        CREATE INDEX IF NOT EXISTS idx_msg_to ON messages(to_id, delivered);
        CREATE TABLE IF NOT EXISTS peers(
            id TEXT PRIMARY KEY, name TEXT, ip TEXT, last_seen INTEGER);
        CREATE TABLE IF NOT EXISTS friends(
            owner TEXT, peer TEXT, name TEXT, created_at INTEGER,
            UNIQUE(owner, peer));
        CREATE TABLE IF NOT EXISTS acks(msg_id TEXT PRIMARY KEY, at INTEGER);
        """)
        c.commit()
        c.close()


def summarize(text):
    """日志脱敏：只打前缀与长度，绝不打印密文/消息全文"""
    if not text:
        return "(空)"
    for p in ENC_PREFIXES:
        if text.startswith(p):
            return "%s… [%d 字, 不解密]" % (p, len(text))
    return text[:24] + ("…" if len(text) > 24 else "")


def msg_id_of(text, from_id):
    """从 YGE1 信封提取 msgId，否则内容哈希兜底（同一密文重发只落一次）"""
    if text and text.startswith("YGE1:"):
        try:
            o = json.loads(text[5:])
            v = o.get("msgId", "")
            if v:
                return str(v)
        except Exception:
            pass
    raw = "%s|%s" % (from_id or "", text or "")
    return hashlib.sha256(raw.encode("utf-8", "replace")).hexdigest()[:32]


def crypto_of(text):
    for p in ("YG2:", "SECURE2:", "SECURE1:"):
        if text and text.startswith(p):
            return p[:-1]
    return "none"


def store(from_id, name, to_id, text, msg_id=None, ttl_ms=None):
    """落库 + 去重；返回 (ok, msgId)。重复 msgId 返回 (False, msgId)"""
    mid = msg_id or msg_id_of(text, from_id)
    now = int(time.time() * 1000)
    ttl = int(ttl_ms if ttl_ms else CFG["ttl"] * 1000)
    with DB_LOCK:
        c = db()
        try:
            c.execute("INSERT INTO messages(msg_id,from_id,name,to_id,text,crypto,created_at,ttl,delivered)"
                      " VALUES(?,?,?,?,?,?,?,?,0)",
                      (mid, from_id or "", name or "", to_id or "", text or "",
                       crypto_of(text), now, ttl))
            c.commit()
            ok = True
        except sqlite3.IntegrityError:
            ok = False        # 已存在：多通道重复投递，只落一次
        finally:
            c.close()
    if ok:
        print("[store] %s → %s : %s" % (from_id or "?", to_id or "广播", summarize(text)))
    return ok, mid


def messages_for(peer, limit=200, only_pending=False):
    with DB_LOCK:
        c = db()
        q = "SELECT * FROM messages WHERE (to_id='' OR to_id=?)"
        args = [peer or ""]
        if only_pending:
            q += " AND delivered=0"
        q += " ORDER BY id DESC LIMIT ?"
        args.append(limit)
        rows = [dict(r) for r in c.execute(q, args)]
        c.close()
    for m in rows:
        m["msgId"] = m["msg_id"]      # 与 App 侧 YGE1 信封字段同名，便于客户端消费
    return list(reversed(rows))


def mark_delivered(mid):
    with DB_LOCK:
        c = db()
        c.execute("UPDATE messages SET delivered=1 WHERE msg_id=?", (mid,))
        c.execute("INSERT OR REPLACE INTO acks(msg_id,at) VALUES(?,?)", (mid, int(time.time() * 1000)))
        c.commit()
        c.close()


def upsert_peer(pid, name, ip):
    if not pid:
        return
    with DB_LOCK:
        c = db()
        c.execute("INSERT OR REPLACE INTO peers(id,name,ip,last_seen) VALUES(?,?,?,?)",
                  (pid, name or "", ip or "", int(time.time() * 1000)))
        c.commit()
        c.close()


def add_friend(owner, peer, name):
    with DB_LOCK:
        c = db()
        c.execute("INSERT OR IGNORE INTO friends(owner,peer,name,created_at) VALUES(?,?,?,?)",
                  (owner, peer, name or "", int(time.time() * 1000)))
        c.commit()
        c.close()


def peers_snapshot():
    with CONNS_LOCK:
        live = [{"id": k, "name": v["name"], "ip": v["ip"], "last_seen": v["last_seen"]}
                for k, v in CONNS.items()]
    with DB_LOCK:
        c = db()
        known = [dict(r) for r in c.execute("SELECT * FROM peers ORDER BY last_seen DESC LIMIT 100")]
        c.close()
    return {"live": live, "known": known}


def cleanup_loop():
    while True:
        time.sleep(60)
        now = int(time.time() * 1000)
        try:
            with DB_LOCK:
                c = db()
                c.execute("DELETE FROM messages WHERE created_at + ttl < ?", (now,))
                c.execute("DELETE FROM peers WHERE last_seen + 604800000 < ?", (now,))
                c.commit()
                c.close()
        except Exception as e:
            print("[cleanup] " + repr(e))


# ------------------------------ 转发层 ------------------------------
def tcp_send(entry, obj):
    try:
        line = (json.dumps(obj, ensure_ascii=False) + "\n").encode("utf-8")
        with entry["lock"]:
            entry["out"].write(line)
            entry["out"].flush()
        return True
    except Exception:
        return False


def fanout(from_id, name, to_id, text, mid):
    """在线连接立即转发；离线留队列。返回送达连接数"""
    payload = {"t": "msg", "from": from_id, "name": name,
               "text": text, "msgId": mid, "ts": int(time.time() * 1000)}
    n = 0
    with CONNS_LOCK:
        targets = [(k, v) for k, v in CONNS.items()
                   if k != from_id and (not to_id or k == to_id)]
    for pid, entry in targets:
        if tcp_send(entry, payload):
            n += 1
        else:
            with CONNS_LOCK:
                CONNS.pop(pid, None)
    return n


def broadcast_peers():
    with CONNS_LOCK:
        targets = list(CONNS.values())
    for e in targets:
        tcp_send(e, {"t": "peers", "peers": peers_snapshot()["live"]})


# ------------------------------ TCP 行协议 ------------------------------
def tcp_client(sock, addr):
    sock.settimeout(120)
    f = sock.makefile("rb")
    out = sock.makefile("wb")
    entry = {"socket": sock, "out": out, "name": "", "ip": addr[0],
             "last_seen": int(time.time() * 1000), "lock": threading.Lock()}
    pid = ""
    try:
        for raw in f:
            try:
                line = raw.decode("utf-8", "replace").strip()
                if not line:
                    continue
                o = json.loads(line)
                t = o.get("t", "")
                entry["last_seen"] = int(time.time() * 1000)
                if t == "hello":
                    if CFG["token"] and o.get("token") != CFG["token"]:
                        tcp_send(entry, {"t": "error", "msg": "token 不正确"})
                        break
                    pid = str(o.get("id", "")) or addr[0]
                    entry["name"] = o.get("name", "") or pid
                    with CONNS_LOCK:
                        old = CONNS.pop(pid, None)
                        if old:
                            try: old["socket"].close()
                            except Exception: pass
                        CONNS[pid] = entry
                    upsert_peer(pid, entry["name"], addr[0])
                    tcp_send(entry, {"t": "hello", "id": pid, "name": "YUegChat 后端",
                                     "version": VERSION, "peers": peers_snapshot()["live"]})
                    # 上线补发离线队列
                    for m in messages_for(pid, only_pending=True):
                        tcp_send(entry, {"t": "msg", "from": m["from_id"], "name": m["name"],
                                         "text": m["text"], "msgId": m["msg_id"]})
                        mark_delivered(m["msg_id"])
                    broadcast_peers()
                    print("[tcp] hello %s (%s)" % (pid, addr[0]))
                elif t == "msg":
                    text = o.get("text", "")
                    to = o.get("to", "")
                    frm = o.get("from", "") or o.get("id", "") or pid
                    ok, mid = store(frm, o.get("name", entry["name"]), to, text,
                                    o.get("msgId") or None)
                    if ok:
                        fanout(frm, o.get("name", entry["name"]), to, text, mid)
                    tcp_send(entry, {"t": "ack", "msgId": mid, "duplicate": not ok})
                elif t == "ack":
                    mid = o.get("msgId", "")
                    if mid: mark_delivered(mid)
                elif t == "ping":
                    tcp_send(entry, {"t": "pong", "ts": int(time.time() * 1000)})
                elif t == "peers":
                    tcp_send(entry, {"t": "peers", "peers": peers_snapshot()["live"]})
            except Exception as e:
                print("[tcp] 报文异常：%s" % repr(e))
    except Exception:
        pass
    finally:
        with CONNS_LOCK:
            if pid and CONNS.get(pid) is entry:
                CONNS.pop(pid, None)
        try: sock.close()
        except Exception: pass
        if pid:
            print("[tcp] 断开 %s" % pid)
            broadcast_peers()


def tcp_server(host, port):
    srv = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    srv.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
    srv.bind((host, port))
    srv.listen(32)
    print("[tcp] 监听 %s:%d" % (host, port))
    while True:
        s, a = srv.accept()
        threading.Thread(target=tcp_client, args=(s, a), daemon=True).start()


# ------------------------------ HTTP 接口 ------------------------------
class Handler(BaseHTTPRequestHandler):
    server_version = VERSION
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):
        # 只记方法与路径，不记正文
        print("[http] " + (fmt % args)[:160])

    def _json(self, obj, code=200):
        b = json.dumps(obj, ensure_ascii=False).encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(b)

    def _html(self, s):
        b = s.encode("utf-8")
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Connection", "close")
        self.end_headers()
        self.wfile.write(b)

    def _auth(self):
        return (not CFG["token"]) or self.headers.get("X-YuegChat-Token", "") == CFG["token"]

    def _body(self):
        try:
            n = int(self.headers.get("Content-Length", "0"))
            return json.loads(self.rfile.read(n).decode("utf-8")) if n else {}
        except Exception:
            return {}

    def do_GET(self):
        path = self.path.split("?", 1)[0]
        q = {}
        if "?" in self.path:
            for kv in self.path.split("?", 1)[1].split("&"):
                if "=" in kv:
                    k, v = kv.split("=", 1)
                    q[k] = v
        if path == "/":
            st = self._status()
            self._html("""<!doctype html><html><head><meta charset="utf-8">
<title>YUegChat 后端</title><style>body{background:#0A0E17;color:#F8FBFF;font:14px/1.8 monospace;padding:32px}
h1{color:#00E5FF}a{color:#00E5FF}.k{color:#7C4DFF}pre{background:#141A26;padding:16px;border-radius:12px}</style>
</head><body><h1>YUegChat 局域网后端</h1>
<p><span class="k">版本</span> %s · <span class="k">运行</span> %d 秒 · TCP 在线 %d</p>
<pre>%s</pre><p>接口：/api/status · /api/peers · /api/messages?peer= · POST /api/message · POST /api/friend · POST /api/ack</p>
<p>密文 YG2: / SECURE2: 原样透传，不解密；离线队列 TTL %s 秒。</p></body></html>"""
                       % (VERSION, int(time.time() - START), len(peers_snapshot()["live"]),
                          json.dumps(st, ensure_ascii=False, indent=2), CFG["ttl"]))
            return
        if not self._auth():
            return self._json({"ok": False, "error": "token 不正确"}, 401)
        if path == "/api/health":
            return self._json({"ok": True, "version": VERSION, "uptime": int(time.time() - START)})
        if path == "/api/status":
            return self._json(self._status())
        if path == "/api/peers":
            return self._json({"ok": True, **peers_snapshot()})
        if path == "/api/messages":
            peer = q.get("peer", "")
            return self._json({"ok": True, "peer": peer,
                               "messages": messages_for(peer, only_pending=q.get("pending") == "1")})
        return self._json({"ok": False, "error": "未知接口"}, 404)

    def _status(self):
        with DB_LOCK:
            c = db()
            total = c.execute("SELECT COUNT(*) FROM messages").fetchone()[0]
            pending = c.execute("SELECT COUNT(*) FROM messages WHERE delivered=0").fetchone()[0]
            accounts = c.execute("SELECT COUNT(*) FROM peers").fetchone()[0]
            c.close()
        return {"ok": True, "service": VERSION, "uptime": int(time.time() - START),
                "http_port": self.server.server_address[1], "tcp_port": CFG.get("tcp_port", TCP_PORT),
                "accounts": accounts, "tcp_connections": len(CONNS),
                "messages": total, "queue_pending": pending,
                "crypto": "YG2/SECURE2 原样透传（后端不解密）", "ttl_seconds": CFG["ttl"]}

    def do_POST(self):
        path = self.path.split("?", 1)[0]
        if not self._auth():
            return self._json({"ok": False, "error": "token 不正确"}, 401)
        o = self._body()
        if path == "/api/message":
            frm, name = o.get("from", ""), o.get("name", "")
            text = o.get("text", "")
            to = o.get("to", "")
            if not text:
                return self._json({"ok": False, "error": "text 不能为空"}, 400)
            ok, mid = store(frm, name, to, text, o.get("msgId") or None)
            sent = fanout(frm, name, to, text, mid) if ok else 0
            upsert_peer(frm, name, self.client_address[0])
            # App 的 sendHttp 通过检测 "ok":true 判定送达
            return self._json({"ok": True, "msgId": mid, "duplicate": not ok,
                               "forwarded": sent, "queued": not ok or sent == 0})
        if path == "/api/friend":
            add_friend(o.get("owner", "") or o.get("from", ""), o.get("peer", "") or o.get("name", ""),
                       o.get("name", ""))
            return self._json({"ok": True})
        if path == "/api/ack":
            mid = o.get("msgId", "")
            if mid: mark_delivered(mid)
            return self._json({"ok": True, "msgId": mid})
        return self._json({"ok": False, "error": "未知接口"}, 404)


def main():
    ap = argparse.ArgumentParser(description="YUegChat 局域网后端（零依赖）")
    ap.add_argument("--host", default="0.0.0.0", help="监听地址，默认 0.0.0.0（局域网）")
    ap.add_argument("--http-port", type=int, default=HTTP_PORT)
    ap.add_argument("--tcp-port", type=int, default=TCP_PORT)
    ap.add_argument("--db", default="yuegchat_backend.db")
    ap.add_argument("--token", default="", help="可选简单鉴权；留空=局域网内免鉴权")
    ap.add_argument("--ttl", type=int, default=86400, help="离线队列保留秒数")
    a = ap.parse_args()
    CFG.update({"host": a.host, "db": a.db, "token": a.token, "ttl": a.ttl, "tcp_port": a.tcp_port})
    init_db()
    threading.Thread(target=cleanup_loop, daemon=True).start()
    threading.Thread(target=tcp_server, args=(a.host, a.tcp_port), daemon=True).start()
    srv = ThreadingHTTPServer((a.host, a.http_port), Handler)
    srv.daemon_threads = True
    print("[http] 监听 %s:%d · 数据库 %s · token %s"
          % (a.host, a.http_port, a.db, "已启用" if a.token else "关闭（局域网模式）"))
    print("[ready] %s 已启动" % VERSION)
    try:
        srv.serve_forever(poll_interval=0.5)
    except KeyboardInterrupt:
        print("\n[bye] 已停止")
    finally:
        srv.server_close()


if __name__ == "__main__":
    main()

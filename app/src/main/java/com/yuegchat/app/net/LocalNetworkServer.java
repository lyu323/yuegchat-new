package com.yuegchat.app.net;

import android.content.Context;

import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * App 内置联网服务端：本机就是一个"服务器"，其他设备通过 IP + 端口连进来。
 *
 * 端口 47832 = HTTP/1.1 接口（浏览器 / curl / 其他客户端可直接访问）
 *   GET  /                    状态页（中文 HTML）
 *   GET  /api/status          服务与账号状态 JSON
 *   GET  /api/peers           在线连接 JSON
 *   GET  /api/messages?peer=x 与某个账号的聊天记录
 *   POST /api/message         {"from","name","text"} 发消息给本机（落库 + 广播）
 *   POST /api/friend          {"from","name"} 建立好友关系
 * 端口 47833 = TCP 长连接（JSON 行协议）
 *   {"t":"hello","id":"...","name":"..."} 注册
 *   {"t":"msg","to":"...","text":"..."}   发消息（可定向 / 广播）
 *   {"t":"ping"} 心跳
 *
 * 消息会写进本地 messages 表并自动建立好友，因此"消息"页能直接看到并回聊。
 * 纯 Java 实现，无第三方依赖；数据只在本机与主动连入的对端之间流转。
 */
public final class LocalNetworkServer {

    public static final int HTTP_PORT = 47832;
    public static final int TCP_PORT = 47833;

    public interface Listener {
        void onLog(String s);
        void onChanged();
        void onIncoming(String from, String name, String text);
    }

    private static LocalNetworkServer instance;

    private Context ctx;
    private Listener listener;
    private String account, name;
    private volatile boolean running;
    private ServerSocket httpSocket, tcpSocket;
    private final Map<String, Conn> conns = new LinkedHashMap<String, Conn>();

    private static class Conn {
        Socket socket; OutputStream out; String id, label; long seen;
    }

    public static synchronized LocalNetworkServer get(Context c) {
        if (instance == null) instance = new LocalNetworkServer();
        instance.ctx = c.getApplicationContext();
        return instance;
    }

    public void setListener(Listener l) { listener = l; }
    public boolean isRunning() { return running; }
    public int peers() { synchronized (conns) { return conns.size(); } }

    /** 给 UI 的在线连接快照（不暴露内部集合） */
    public java.util.List<String> peerSnapshot() {
        java.util.List<String> r = new java.util.ArrayList<String>();
        synchronized (conns) {
            for (Conn c : conns.values()) {
                String ip = "?";
                try { ip = c.socket.getInetAddress().getHostAddress(); } catch (Throwable ignored) {}
                r.add("▸ " + c.label + " (" + c.id + ")" + (ip.isEmpty() ? "" : "  " + ip));
            }
        }
        return r;
    }

    public static String localIp() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements();) {
                NetworkInterface n = e.nextElement();
                for (Enumeration<InetAddress> a = n.getInetAddresses(); a.hasMoreElements();) {
                    InetAddress i = a.nextElement();
                    if (!i.isLoopbackAddress() && i instanceof Inet4Address) return i.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        return "127.0.0.1";
    }

    public String baseUrl() { return "http://" + localIp() + ":" + HTTP_PORT + "/"; }

    public synchronized boolean start(Listener l) {
        if (running) { listener = l; log("服务已在运行"); return true; }
        listener = l;
        account = SessionManager.getInstance(ctx).getAccountId();
        name = ProfileStore.displayName(ctx, account);
        try {
            httpSocket = new ServerSocket(HTTP_PORT);
            tcpSocket = new ServerSocket(TCP_PORT);
            running = true;
            new Thread(new Runnable() { @Override public void run() { acceptHttp(); } }, "net-http").start();
            new Thread(new Runnable() { @Override public void run() { acceptTcp(); } }, "net-tcp").start();
            log("✔ 联网服务已启动：" + baseUrl() + "  (TCP " + TCP_PORT + ")");
            changed();
            return true;
        } catch (Throwable t) {
            log("启动失败：" + t.getClass().getSimpleName() + "（端口可能被占用）");
            stopSockets();
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
        stopSockets();
        synchronized (conns) {
            for (Conn c : conns.values()) try { c.socket.close(); } catch (Throwable ignored) {}
            conns.clear();
        }
        log("联网服务已停止");
        changed();
    }

    private void stopSockets() {
        try { if (httpSocket != null) httpSocket.close(); } catch (Throwable ignored) {}
        try { if (tcpSocket != null) tcpSocket.close(); } catch (Throwable ignored) {}
        httpSocket = null; tcpSocket = null;
    }

    // ---------------- HTTP ----------------
    private void acceptHttp() {
        while (running) {
            try {
                final Socket s = httpSocket.accept();
                s.setSoTimeout(8000);
                new Thread(new Runnable() { @Override public void run() { handleHttp(s); } }, "net-http-c").start();
            } catch (Throwable t) { if (!running) break; }
        }
    }

    private void handleHttp(final Socket s) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
            String line = r.readLine();
            if (line == null) { s.close(); return; }
            String[] head = line.split(" ");
            String method = head.length > 0 ? head[0] : "GET";
            String path = head.length > 1 ? head[1] : "/";
            int len = 0;
            String l;
            while ((l = r.readLine()) != null && !l.isEmpty()) {
                if (l.toLowerCase().startsWith("content-length:")) {
                    try { len = Integer.parseInt(l.substring(15).trim()); } catch (Throwable ignored) {}
                }
            }
            char[] body = new char[Math.min(Math.max(len, 0), 65536)];
            int n = 0;
            if (len > 0) { n = r.read(body, 0, body.length); if (n < 0) n = 0; }
            String payload = new String(body, 0, n);

            String resp;
            String type = "application/json; charset=utf-8";
            if (path.startsWith("/api/status")) resp = statusJson().toString();
            else if (path.startsWith("/api/peers")) resp = peersJson().toString();
            else if (path.startsWith("/api/messages")) resp = messagesJson(query(path, "peer")).toString();
            else if ("POST".equals(method) && path.startsWith("/api/message")) {
                resp = handlePostMessage(payload).toString();
            } else if ("POST".equals(method) && path.startsWith("/api/friend")) {
                resp = handlePostFriend(payload).toString();
            } else {
                type = "text/html; charset=utf-8";
                resp = indexHtml();
            }
            byte[] b = resp.getBytes("UTF-8");
            OutputStream o = s.getOutputStream();
            o.write(("HTTP/1.1 200 OK\r\nContent-Type: " + type
                    + "\r\nContent-Length: " + b.length
                    + "\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
            o.write(b);
            o.flush();
            log("HTTP " + method + " " + path + " → 200");
        } catch (Throwable t) {
            log("HTTP 处理异常：" + t.getClass().getSimpleName());
        } finally { try { s.close(); } catch (Throwable ignored) {} }
    }

    private static String query(String path, String key) {
        int q = path.indexOf('?');
        if (q < 0) return "";
        for (String kv : path.substring(q + 1).split("&")) {
            int i = kv.indexOf('=');
            if (i > 0 && kv.substring(0, i).equals(key)) return kv.substring(i + 1);
        }
        return "";
    }

    private JSONObject statusJson() {
        JSONObject j = new JSONObject();
        try {
            j.put("ok", true).put("app", "YUegChat").put("account", account)
             .put("name", name).put("ip", localIp())
             .put("http_port", HTTP_PORT).put("tcp_port", TCP_PORT)
             .put("peers", peers()).put("running", running)
             .put("time", System.currentTimeMillis());
        } catch (Throwable ignored) {}
        return j;
    }

    private JSONObject peersJson() {
        JSONObject j = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            synchronized (conns) {
                for (Conn c : conns.values()) {
                    arr.put(new JSONObject().put("id", c.id).put("name", c.label)
                            .put("ip", c.socket.getInetAddress().getHostAddress()).put("seen", c.seen));
                }
            }
            j.put("ok", true).put("peers", arr).put("count", arr.length());
        } catch (Throwable ignored) {}
        return j;
    }

    private JSONObject messagesJson(String peer) {
        JSONObject j = new JSONObject();
        JSONArray arr = new JSONArray();
        try {
            if (peer != null && !peer.isEmpty()) {
                android.database.Cursor c = DatabaseHelper.getInstance(ctx).getMessages(account, peer);
                while (c != null && c.moveToNext()) {
                    arr.put(new JSONObject()
                            .put("sender", c.getString(c.getColumnIndex(DatabaseHelper.COL_SENDER_ID)))
                            .put("receiver", c.getString(c.getColumnIndex(DatabaseHelper.COL_RECEIVER_ID)))
                            .put("content", c.getString(c.getColumnIndex(DatabaseHelper.COL_CONTENT)))
                            .put("ts", c.getLong(c.getColumnIndex(DatabaseHelper.COL_TIMESTAMP))));
                }
                c.close();
            }
            j.put("ok", true).put("messages", arr);
        } catch (Throwable ignored) {}
        return j;
    }

    private JSONObject handlePostMessage(String payload) {
        try {
            JSONObject j = new JSONObject(payload);
            String from = j.optString("from", ""), nm = j.optString("name", "联网用户");
            String text = j.optString("text", "");
            if (from.isEmpty() || text.trim().isEmpty())
                return new JSONObject().put("ok", false).put("error", "from/text 不能为空");
            ensureRemoteUser(from, nm);
            incoming(from, nm, text.trim());
            return new JSONObject().put("ok", true).put("delivered", true);
        } catch (Throwable t) {
            try { return new JSONObject().put("ok", false).put("error", "JSON 格式错误"); }
            catch (Throwable x) { return new JSONObject(); }
        }
    }

    private JSONObject handlePostFriend(String payload) {
        try {
            JSONObject j = new JSONObject(payload);
            String from = j.optString("from", ""), nm = j.optString("name", "联网用户");
            if (from.isEmpty()) return new JSONObject().put("ok", false).put("error", "from 不能为空");
            ensureRemoteUser(from, nm);
            return new JSONObject().put("ok", true).put("friend", from);
        } catch (Throwable t) {
            try { return new JSONObject().put("ok", false).put("error", "JSON 格式错误"); }
            catch (Throwable x) { return new JSONObject(); }
        }
    }

    private String indexHtml() {
        return "<!doctype html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'>"
             + "<style>body{background:#0A0E17;color:#E6F7FA;font-family:sans-serif;padding:22px}"
             + "h1{color:#00E5FF}code{background:#1C2333;padding:2px 6px;border-radius:4px}li{margin:8px 0}</style>"
             + "<h1>YUegChat 联网服务</h1><p>本机账号 <b>" + name + "</b> (" + account + ")"
             + " · IP " + localIp() + " · 在线连接 " + peers() + "</p>"
             + "<h3>HTTP 接口</h3><ul>"
             + "<li>GET <code>/api/status</code> 服务状态</li>"
             + "<li>GET <code>/api/peers</code> 在线连接</li>"
             + "<li>GET <code>/api/messages?peer=账号</code> 聊天记录</li>"
             + "<li>POST <code>/api/message</code> <code>{\"from\":\"账号\",\"name\":\"昵称\",\"text\":\"内容\"}</code></li>"
             + "<li>POST <code>/api/friend</code> 建立好友</li></ul>"
             + "<p>TCP 长连接端口 " + TCP_PORT + "，JSON 行协议：hello / msg / ping。</p>";
    }

    // ---------------- TCP 长连接 ----------------
    private void acceptTcp() {
        while (running) {
            try {
                final Socket s = tcpSocket.accept();
                s.setSoTimeout(0);
                final Conn c = new Conn();
                c.socket = s; c.id = ""; c.label = "未注册"; c.seen = System.currentTimeMillis();
                try { c.out = s.getOutputStream(); } catch (Throwable ignored) {}
                new Thread(new Runnable() { @Override public void run() { readTcp(c); } }, "net-tcp-c").start();
            } catch (Throwable t) { if (!running) break; }
        }
    }

    private void readTcp(final Conn c) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(c.socket.getInputStream(), "UTF-8"));
            String line;
            while (running && (line = r.readLine()) != null) {
                try {
                    JSONObject j = new JSONObject(line);
                    String t = j.optString("t", "");
                    if ("hello".equals(t)) {
                        c.id = j.optString("id", "");
                        c.label = j.optString("name", "联网用户");
                        c.seen = System.currentTimeMillis();
                        if (!c.id.isEmpty()) {
                            synchronized (conns) { conns.put(c.id, c); }
                            ensureRemoteUser(c.id, c.label);
                            log("▸ 连接注册：" + c.label + " (" + c.id + ")");
                            changed();
                        }
                        sendJson(c, new JSONObject().put("t", "hello").put("id", account)
                                .put("name", name).put("ip", localIp()));
                    } else if ("msg".equals(t)) {
                        String text = j.optString("text", "").trim();
                        String to = j.optString("to", "");
                        if (!text.isEmpty()) {
                            broadcast(c.id.isEmpty() ? "匿名" : c.id,
                                    c.label, text, to, c.id.isEmpty() ? "" : c.id);
                        }
                    } else if ("ping".equals(t)) {
                        sendJson(c, new JSONObject().put("t", "pong").put("ts", System.currentTimeMillis()));
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        synchronized (conns) { conns.values().remove(c); }
        try { c.socket.close(); } catch (Throwable ignored) {}
        log("▸ 连接断开：" + c.label);
        changed();
    }

    private void sendJson(Conn c, JSONObject j) {
        if (c == null || c.out == null) return;
        try { c.out.write((j.toString() + "\n").getBytes("UTF-8")); c.out.flush(); }
        catch (Throwable ignored) {}
    }

    /** 服务端发出的消息：写本地库 + 转发给指定 / 全部连接 */
    private void broadcast(String from, String nm, String text, String to, String exclude) {
        JSONObject j = new JSONObject();
        try { j.put("t", "msg").put("from", from).put("name", nm)
                .put("text", text).put("ts", System.currentTimeMillis()); }
        catch (Throwable ignored) {}
        List<Conn> copy = new ArrayList<Conn>();
        synchronized (conns) { copy.addAll(conns.values()); }
        int n = 0;
        for (Conn c : copy) {
            if (c.id.equals(exclude)) continue;
            if (!to.isEmpty() && !to.equals(c.id)) continue;
            sendJson(c, j);
            n++;
        }
        // 广播型消息本机服务端也要收：否则 A 连到 B 发消息，B 本机看不到
        if (to.isEmpty() && com.yuegchat.app.net.Envelope.parse(text) != null) {
            com.yuegchat.app.net.TransportHub.onRaw(ctx, from, nm, text);
        }
        String shown = text;
        com.yuegchat.app.net.Envelope e = com.yuegchat.app.net.Envelope.parse(text);
        if (e != null) shown = e.payload;
        if (shown != null && (shown.startsWith("SECURE3:") || shown.startsWith("SECURE2:") || shown.startsWith("SECURE1:")
                || shown.startsWith(com.yuegchat.app.yec.YecCipher.PREFIX))) shown = "[YEC 加密消息]";
        log("⇄ 转发给 " + n + " 个连接：" + shown);
    }

    /** 收到外部发来的消息：落库 + 建好友 + 通知 UI + 转发给其他连接 */
    private void incoming(String from, String nm, String text) {
        ensureRemoteUser(from, nm);
        try {
            // 统一收件入口：编码/占位用户/好友策略/刷新事件由 DataHub 收口，
            // SECURE2 / SECURE1 密文原样落库，由聊天页用会话密钥解密
            com.yuegchat.app.net.TransportHub.onRaw(ctx, from, nm, text);
        } catch (Throwable t) { com.yuegchat.app.core.AppLog.e("Server.incoming", t); }
        boolean secure = (text.startsWith("SECURE3:") || text.startsWith("SECURE2:") || text.startsWith("SECURE1:")
                || text.startsWith(com.yuegchat.app.yec.YecCipher.PREFIX));
        String shown = secure ? "[加密通话消息]" : text;
        log("◂ 收到 " + nm + " (" + from + ")：" + shown);
        if (listener != null) listener.onIncoming(from, nm, shown);
        // 转发仍用原始密文，保证对端能用自己的会话密钥解密
        broadcast(from, nm, text, "", from);
        changed();
    }

    /** 供 TCP 客户端把收到的消息落到本机库并通知 UI */
    public void onRemoteMessage(String from, String nm, String text) {
        if (from == null || from.isEmpty()) return;
        incoming(from, nm == null ? "联网用户" : nm, text == null ? "" : text);
    }

    /** 远端账号不在本机 users 表，插入占位行让聊天页能正常显示 */
    private void ensureRemoteUser(String id, String nm) {
        try {
            DatabaseHelper db = DatabaseHelper.getInstance(ctx);
            if (!db.accountExists(id)) db.insertUser(id, id + "@lan.invalid", nm, "");
            if (!db.friendExists(account, id))
                db.addFriendRequest(account, id, nm, name == null ? account : name);
        } catch (Throwable ignored) {}
    }

    /** 本机主动发消息给远端服务器（HTTP POST /api/message），异步 */
    public void sendHttp(final String host, final String text) {
        final String me = SessionManager.getInstance(ctx).getAccountId();
        final String myName = ProfileStore.displayName(ctx, me);
        new Thread(new Runnable() {
            @Override public void run() {
                Socket s = null;
                try {
                    String h = host.trim();
                    int port = HTTP_PORT;
                    int c = h.lastIndexOf(':');
                    if (c > 0) { try { port = Integer.parseInt(h.substring(c + 1)); h = h.substring(0, c); } catch (Throwable ignored) {} }
                    h = h.replace("http://", "").replace("https://", "").replace("/", "");
                    JSONObject j = new JSONObject().put("from", me).put("name", myName).put("text", text);
                    byte[] b = j.toString().getBytes("UTF-8");
                    s = new Socket();
                    s.connect(new java.net.InetSocketAddress(h, port), 4000);
                    s.setSoTimeout(5000);
                    OutputStream o = s.getOutputStream();
                    o.write(("POST /api/message HTTP/1.1\r\nHost: " + h + "\r\nContent-Type: application/json\r\n"
                            + "Content-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                    o.write(b); o.flush();
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                    String line;
                    boolean ok = false;
                    while ((line = r.readLine()) != null) { if (line.contains("\"ok\":true") || line.contains("\"ok\": true")) ok = true; }
                    log((ok ? "✔ 已送达 " : "✘ 发送未确认 ") + h + ":" + port);
                } catch (Throwable t) {
                    log("发送失败：" + t.getClass().getSimpleName() + "（确认对方已启动联网服务且 IP 可达）");
                } finally { if (s != null) try { s.close(); } catch (Throwable ignored) {} }
            }
        }, "net-send").start();
    }

    private void log(String s) { if (listener != null) listener.onLog(s); }
    private void changed() { if (listener != null) listener.onChanged(); }
}

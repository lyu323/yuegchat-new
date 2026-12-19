package com.yuegchat.app.nearby;

import android.content.Context;
import android.net.wifi.WifiManager;

import org.json.JSONObject;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 本地局域网消息：UDP 广播发现 + 单播文本消息，纯本地，不经过任何服务器。
 * 端口 47831；报文为 UTF-8 JSON：{t:hello|msg, id, name, text, ts}。
 */
public final class LanHub {

    public static final int PORT = 47831;

    public interface Listener {
        void onLog(String s);
        void onPeersChanged();
        void onMessage(String from, String name, String text);
    }

    private static LanHub instance;
    private Context ctx;
    private Listener listener;
    private volatile boolean running;
    private DatagramSocket socket;
    private WifiManager.MulticastLock lock;
    private String account, name;
    /** 每次启动生成实例 ID：旧版所有设备默认账号都是 teg00000000，
     *  用 id.equals(account) 自过滤会把对方设备全过滤掉 → 局域网发现永不生效。
     *  账号现已安装级唯一，uid 仍保留用于区分同一进程多次启动/同一账号多开 */
    private String uid = "";
    // 接收线程会 put/remove，UI 线程会遍历；用同步 Map + 快照避免 ConcurrentModificationException 闪退
    private final Map<String, String> peers =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, String>()); // ip -> name
    private final Map<String, Long> seen =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, Long>());
    /** ip → 对端真实账号（报文 id 字段，安装级唯一） */
    private final Map<String, String> accounts =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, String>());

    public static synchronized LanHub get(Context c) {
        if (instance == null) instance = new LanHub();
        instance.ctx = c.getApplicationContext();
        return instance;
    }

    public void setListener(Listener l) { listener = l; }
    public boolean isRunning() { return running; }
    /** 给 UI 线程的安全快照，绝不把内部 Map 直接暴露出去遍历 */
    public Map<String, String> snapshot() {
        synchronized (peers) { return new LinkedHashMap<String, String>(peers); }
    }
    /** 兼容旧调用，但返回的是副本 */
    public Map<String, String> peers() { return snapshot(); }

    public String localIp() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements();) {
                NetworkInterface n = e.nextElement();
                for (Enumeration<InetAddress> a = n.getInetAddresses(); a.hasMoreElements();) {
                    InetAddress i = a.nextElement();
                    if (!i.isLoopbackAddress() && i instanceof java.net.Inet4Address)
                        return i.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        return "127.0.0.1";
    }

    public synchronized boolean start(String account, String name) {
        if (running) return true;
        this.account = account; this.name = name;
        uid = java.util.UUID.randomUUID().toString().substring(0, 12);
        try {
            socket = new DatagramSocket(null);   // 先 setReuseAddress 再 bind，避免端口占用导致启动失败
            socket.setReuseAddress(true);
            socket.setBroadcast(true);
            socket.bind(new java.net.InetSocketAddress(PORT));
            try {
                WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
                lock = wm.createMulticastLock("YUegChatLan");
                lock.setReferenceCounted(true);
                lock.acquire();
            } catch (Throwable ignored) {}
            running = true;
            new Thread(new Runnable() { @Override public void run() { receiveLoop(); } }, "lan-recv").start();
            log("局域网监听已启动：0.0.0.0:" + PORT + " · 实例 " + uid);
            announce();
            // 周期广播：对方晚开机也能被发现，不再只依赖启动那一次
            new Thread(new Runnable() { @Override public void run() {
                while (running) {
                    try { Thread.sleep(15000L); } catch (Throwable ignored) { break; }
                    if (!running) break;
                    announce();
                }
            } }, "lan-announce").start();
            return true;
        } catch (Throwable t) {
            log("启动失败：" + t);
            return false;
        }
    }

    /** 已发现设备的 ip → 对端账号（供加密会话选人等场景用） */
    public Map<String, String> peerAccounts() {
        return new java.util.HashMap<String, String>(accounts);
    }

    /** 对端账号 → ip，用于按账号定点发送 */
    public String ipOf(String id) {
        if (id == null) return "";
        for (Map.Entry<String, String> e : accounts.entrySet())
            if (id.equals(e.getValue())) return e.getKey();
        return "";
    }

    public synchronized void stop() {
        running = false;
        accounts.clear();
        try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        socket = null;
        try { if (lock != null && lock.isHeld()) lock.release(); } catch (Throwable ignored) {}
        lock = null;
        synchronized (peers) { peers.clear(); }
        synchronized (seen) { seen.clear(); }
        log("局域网监听已停止");
    }

    /** 向广播地址与常见子网广播地址各发一次 hello */
    public void announce() {
        sendRaw("255.255.255.255", packet("hello", ""));
        String ip = localIp();
        int i = ip.lastIndexOf('.');
        if (i > 0) sendRaw(ip.substring(0, i + 1) + "255", packet("hello", ""));
    }

    public boolean send(String ip, String text) {
        if (ip == null || ip.isEmpty() || text == null || text.trim().isEmpty()) return false;
        return sendRaw(ip, packet("msg", text.trim()));
    }

    private String packet(String type, String text) {
        try {
            return new JSONObject().put("t", type).put("id", account)
                    .put("uid", uid).put("name", name).put("text", text)
                    .put("ts", System.currentTimeMillis()).toString();
        } catch (Throwable t) { return "{}"; }
    }

    private boolean sendRaw(String host, String body) {
        if (socket == null || socket.isClosed()) return false;
        try {
            byte[] b = body.getBytes("UTF-8");
            if (b.length > 1400) return false;
            DatagramPacket p = new DatagramPacket(b, b.length,
                    new InetSocketAddress(InetAddress.getByName(host), PORT));
            socket.send(p);
            return true;
        } catch (Throwable t) {
            log("发送失败 " + host + "：" + t.getClass().getSimpleName());
            return false;
        }
    }

    private void receiveLoop() {
        byte[] buf = new byte[2048];
        while (running) {
            try {
                DatagramPacket p = new DatagramPacket(buf, buf.length);
                socket.receive(p);
                String ip = p.getAddress().getHostAddress();
                String s = new String(p.getData(), p.getOffset(), p.getLength(), "UTF-8");
                JSONObject j = new JSONObject(s);
                String t = j.optString("t", ""), id = j.optString("id", ""),
                        who = j.optString("uid", ""),
                        nm = j.optString("name", "局域网用户"), text = j.optString("text", "");
                // 只过滤"本机实例"，不再按账号过滤（本地版账号可能全部相同）
                if (!who.isEmpty() && who.equals(uid)) continue;
                if (who.isEmpty() && ip.equals(localIp())) continue;
                if ("hello".equals(t)) {
                    boolean fresh = !peers.containsKey(ip);
                    peers.put(ip, nm); seen.put(ip, System.currentTimeMillis());
                    if (fresh) { log("发现设备 " + nm + " (" + ip + ")"); changed(); sendRaw(ip, packet("hello", "")); }
                } else if ("msg".equals(t)) {
                    peers.put(ip, nm); seen.put(ip, System.currentTimeMillis());
                    // 始终落库 + 通知，页面返回/销毁后消息也不丢（旧版只回调 listener，返回即静默丢失）
                    persist(ip, nm, text, id);
                    msg(ip, nm, text); changed();
                }
                // 清理 90 秒未见的设备
                long now = System.currentTimeMillis();
                boolean dirty = false;
                synchronized (seen) {
                    java.util.Iterator<Map.Entry<String, Long>> it = seen.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<String, Long> e = it.next();
                        if (now - e.getValue() > 90000L) {
                            it.remove();
                            synchronized (peers) { peers.remove(e.getKey()); }
                            dirty = true;
                        }
                    }
                }
                if (dirty) changed();
            } catch (Throwable ignored) {
                if (!running) break;
            }
        }
    }

    /** 近场消息落进本机聊天库，返回页面后仍可在消息/聊天页看到 */
    private void persist(String ip, String nm, String text, String remoteId) {
        if (text == null || text.trim().isEmpty()) return;
        // 优先用对端唯一账号作身份；拿不到才退回 IP 占位
        String who = (remoteId != null && !remoteId.isEmpty() && !remoteId.equals(account))
                ? remoteId : ip;
        try {
            com.yuegchat.app.database.DatabaseHelper db =
                    com.yuegchat.app.database.DatabaseHelper.getInstance(ctx);
            db.ensureUser(who, nm);
            // 只有普通消息自动建好友关系；加密通话密文保持"无需加好友"
            boolean secure = text.startsWith("SECURE1:");
            if (!secure && !db.friendExists(account, who)) db.addFriendRequest(account, who, nm, name);
            String store = secure ? text : com.yuegchat.app.utils.MessageCodec.encode(text);
            db.insertMessage(who, account, store, System.currentTimeMillis(), 1);
            com.yuegchat.app.utils.NotifyHelper.message(ctx, who, nm,
                    secure ? "[加密通话消息]" : text);
        } catch (Throwable t) {
            android.util.Log.e("YUegChat", "LanHub.persist", t);
        }
    }

    private void log(final String s) { if (listener != null) listener.onLog(s); }
    private void changed() { if (listener != null) listener.onPeersChanged(); }
    private void msg(String ip, String nm, String text) {
        if (listener != null) listener.onMessage(ip, nm, text);
    }
}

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
    // 接收线程会 put/remove，UI 线程会遍历；用同步 Map + 快照避免 ConcurrentModificationException 闪退
    private final Map<String, String> peers =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, String>()); // ip -> name
    private final Map<String, Long> seen =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, Long>());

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
        try {
            socket = new DatagramSocket(PORT);
            socket.setBroadcast(true);
            socket.setReuseAddress(true);
            try {
                WifiManager wm = (WifiManager) ctx.getSystemService(Context.WIFI_SERVICE);
                lock = wm.createMulticastLock("YUegChatLan");
                lock.setReferenceCounted(true);
                lock.acquire();
            } catch (Throwable ignored) {}
            running = true;
            new Thread(new Runnable() { @Override public void run() { receiveLoop(); } }, "lan-recv").start();
            log("局域网监听已启动：0.0.0.0:" + PORT);
            announce();
            return true;
        } catch (Throwable t) {
            log("启动失败：" + t);
            return false;
        }
    }

    public synchronized void stop() {
        running = false;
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
                    .put("name", name).put("text", text)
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
                        nm = j.optString("name", "局域网用户"), text = j.optString("text", "");
                if (id.equals(account)) continue;
                if ("hello".equals(t)) {
                    boolean fresh = !peers.containsKey(ip);
                    peers.put(ip, nm); seen.put(ip, System.currentTimeMillis());
                    if (fresh) { log("发现设备 " + nm + " (" + ip + ")"); changed(); sendRaw(ip, packet("hello", "")); }
                } else if ("msg".equals(t)) {
                    peers.put(ip, nm); seen.put(ip, System.currentTimeMillis());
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

    private void log(final String s) { if (listener != null) listener.onLog(s); }
    private void changed() { if (listener != null) listener.onPeersChanged(); }
    private void msg(String ip, String nm, String text) {
        if (listener != null) listener.onMessage(ip, nm, text);
    }
}

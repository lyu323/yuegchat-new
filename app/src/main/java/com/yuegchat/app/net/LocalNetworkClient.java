package com.yuegchat.app.net;

import android.content.Context;

import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/** 联网客户端：连到另一台设备的 YUegChat 服务端（TCP 47833，JSON 行协议）。 */
public final class LocalNetworkClient {

    public interface Listener {
        void onLog(String s);
        void onChanged();
    }

    private static LocalNetworkClient instance;
    private Context ctx;
    private Listener listener;
    private volatile boolean connected;
    private Socket socket;
    private OutputStream out;
    private String host = "", account, name;

    public static synchronized LocalNetworkClient get(Context c) {
        if (instance == null) instance = new LocalNetworkClient();
        instance.ctx = c.getApplicationContext();
        return instance;
    }

    public void setListener(Listener l) { listener = l; }
    public boolean isConnected() { return connected; }
    public String host() { return host; }

    public void connect(final String target) {
        disconnect();
        final String h = target.replace("http://", "").replace("/", "").trim();
        if (h.isEmpty()) { log("请输入远端 IP"); return; }
        account = SessionManager.getInstance(ctx).getAccountId();
        name = ProfileStore.displayName(ctx, account);
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    String ip = h;
                    int port = LocalNetworkServer.TCP_PORT;
                    int c = h.lastIndexOf(':');
                    if (c > 0) { port = Integer.parseInt(h.substring(c + 1)); ip = h.substring(0, c); }
                    Socket s = new Socket();
                    s.connect(new InetSocketAddress(ip, port), 4500);
                    socket = s; host = h; out = s.getOutputStream();
                    connected = true;
                    log("✔ 已连到 " + h);
                    changed();
                    sendObj(new JSONObject().put("t", "hello").put("id", account).put("name", name));
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                    String line;
                    while (connected && (line = r.readLine()) != null) {
                        try {
                            JSONObject j = new JSONObject(line);
                            String t = j.optString("t", "");
                            if ("msg".equals(t)) {
                                String from = j.optString("from", ""), nm = j.optString("name", "联网用户");
                                String text = j.optString("text", "");
                                if (!text.isEmpty()) {
                                    com.yuegchat.app.net.TransportHub.onRaw(ctx, from, nm, text);
                                }
                            } else if ("hello".equals(t)) {
                                log("↔ 服务端：" + j.optString("name", "") + " (" + j.optString("id", "") + ")");
                            }
                        } catch (Throwable ignored) {}
                    }
                } catch (Throwable t) {
                    log("连接失败：" + t.getClass().getSimpleName() + "（对方需启动联网服务）");
                }
                connected = false; out = null;
                try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
                socket = null;
                changed();
                log("连接已断开");
            }
        }, "net-client").start();
    }

    public boolean send(String to, String text) {
        if (!connected || out == null || text == null || text.trim().isEmpty()) return false;
        try {
            JSONObject j = new JSONObject().put("t", "msg").put("to", to == null ? "" : to)
                    .put("text", text.trim()).put("ts", System.currentTimeMillis());
            out.write((j.toString() + "\n").getBytes("UTF-8"));
            out.flush();
            log("我 → 服务端：" + text.trim());
            return true;
        } catch (Throwable t) { log("发送失败：" + t.getClass().getSimpleName()); return false; }
    }

    public void disconnect() {
        connected = false;
        try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        socket = null; out = null;
        changed();
    }

    private void sendObj(JSONObject j) {
        try { if (out != null) { out.write((j.toString() + "\n").getBytes("UTF-8")); out.flush(); } }
        catch (Throwable ignored) {}
    }

    private void log(String s) { if (listener != null) listener.onLog(s); }
    private void changed() { if (listener != null) listener.onChanged(); }
}

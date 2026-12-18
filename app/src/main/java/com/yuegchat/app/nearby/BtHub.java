package com.yuegchat.app.nearby;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.os.Build;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 蓝牙近场消息：经典蓝牙 RFCOMM，服务端监听 + 客户端连接，JSON 行报文。
 * 仅与已配对设备通信，不联网、不扫描周边陌生设备，权限按需申请。
 */
public final class BtHub {

    private static final String NAME = "YUegChat";
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    public interface Listener {
        void onLog(String s);
        void onMessage(String from, String text);
        void onChanged();
    }

    private static BtHub instance;
    private Context ctx;
    private Listener listener;
    private volatile boolean serving;
    private BluetoothAdapter adapter;
    private String account, name;
    private final List<SocketEntry> sockets = new ArrayList<SocketEntry>();

    private static class SocketEntry {
        BluetoothSocket socket; OutputStream out; String peer;
    }

    public static synchronized BtHub get(Context c) {
        if (instance == null) instance = new BtHub();
        instance.ctx = c.getApplicationContext();
        return instance;
    }

    public void setListener(Listener l) { listener = l; }
    public boolean isServing() { return serving; }
    public int connectionCount() { synchronized (sockets) { return sockets.size(); } }

    public BluetoothAdapter adapter() {
        try {
            if (adapter == null) adapter = BluetoothAdapter.getDefaultAdapter();
        } catch (Throwable ignored) {}
        return adapter;
    }

    public String stateText(Context c) {
        BluetoothAdapter a = adapter();
        if (a == null) return "本机不支持蓝牙";
        if (!a.isEnabled()) return "蓝牙未开启（请到系统设置打开）";
        return "蓝牙已开启 / 已配对 " + bonded().size() + " 台 / 连接 " + connectionCount() + " 个";
    }

    public List<BluetoothDevice> bonded() {
        List<BluetoothDevice> r = new ArrayList<BluetoothDevice>();
        try {
            BluetoothAdapter a = adapter();
            if (a == null || !a.isEnabled()) return r;
            Set<BluetoothDevice> s = a.getBondedDevices();
            if (s != null) r.addAll(s);
        } catch (Throwable t) { log("读取已配对设备失败：" + t.getClass().getSimpleName()); }
        return r;
    }

    public boolean startServer(String account, String name) {
        BluetoothAdapter a = adapter();
        if (a == null || !a.isEnabled()) { log("蓝牙未开启"); return false; }
        this.account = account; this.name = name;
        if (serving) return true;
        try {
            final android.bluetooth.BluetoothServerSocket server =
                    a.listenUsingRfcommWithServiceRecord(NAME, SPP);
            serving = true;
            log("蓝牙服务已启动，等待已配对设备连接");
            changed();
            new Thread(new Runnable() {
                @Override public void run() {
                    while (serving) {
                        try {
                            BluetoothSocket s = server.accept();
                            log("蓝牙设备已连接：" + peerName(s.getRemoteDevice()));
                            attach(s);
                        } catch (Throwable t) {
                            if (!serving) break;
                        }
                    }
                    try { server.close(); } catch (Throwable ignored) {}
                }
            }, "bt-accept").start();
            return true;
        } catch (Throwable t) {
            log("蓝牙服务启动失败：" + t.getClass().getSimpleName()
                    + (Build.VERSION.SDK_INT >= 31 ? "（需 BLUETOOTH_CONNECT 权限）" : ""));
            return false;
        }
    }

    public void connect(final BluetoothDevice device) {
        final BluetoothAdapter a = adapter();
        if (a == null || device == null) return;
        try { a.cancelDiscovery(); } catch (Throwable ignored) {}
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    log("正在连接 " + peerName(device) + "…");
                    BluetoothSocket s = device.createRfcommSocketToServiceRecord(SPP);
                    s.connect();
                    log("已连接 " + peerName(device));
                    attach(s);
                } catch (Throwable t) {
                    log("连接失败：" + t.getClass().getSimpleName()
                            + "（需双方都开着本 App 并已配对）");
                }
            }
        }, "bt-connect").start();
    }

    private void attach(final BluetoothSocket s) {
        final SocketEntry e = new SocketEntry();
        e.socket = s;
        e.peer = peerName(s.getRemoteDevice());
        try { e.out = s.getOutputStream(); } catch (Throwable t) { e.out = null; }
        synchronized (sockets) { sockets.add(e); }
        changed();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    BufferedReader r = new BufferedReader(new InputStreamReader(s.getInputStream(), "UTF-8"));
                    String line;
                    while ((line = r.readLine()) != null) {
                        try {
                            JSONObject j = new JSONObject(line);
                            msg(e.peer, j.optString("text", ""));
                        } catch (Throwable ignored) { msg(e.peer, line); }
                    }
                } catch (Throwable ignored) {}
                synchronized (sockets) { sockets.remove(e); }
                try { s.close(); } catch (Throwable ignored) {}
                log("蓝牙连接已断开：" + e.peer);
                changed();
            }
        }, "bt-read").start();
    }

    /** 向所有已建立的连接发送一条文本（局域网/蓝牙双通道由 NearbyActivity 选择） */
    public int send(String text) {
        String body;
        try {
            body = new JSONObject().put("id", account).put("name", name)
                    .put("text", text).put("ts", System.currentTimeMillis()).toString() + "\n";
        } catch (Throwable t) { return 0; }
        int n = 0;
        synchronized (sockets) {
            for (SocketEntry e : sockets) {
                try {
                    if (e.out == null) continue;
                    e.out.write(body.getBytes("UTF-8"));
                    e.out.flush();
                    n++;
                } catch (Throwable ignored) {}
            }
        }
        return n;
    }

    public void stop() {
        serving = false;
        synchronized (sockets) {
            for (SocketEntry e : sockets) try { e.socket.close(); } catch (Throwable ignored) {}
            sockets.clear();
        }
        changed();
        log("蓝牙服务已停止");
    }

    private String peerName(BluetoothDevice d) {
        try { String n = d.getName(); return n == null || n.isEmpty() ? "蓝牙设备" : n; }
        catch (Throwable t) { return "蓝牙设备"; }
    }

    private void log(String s) { if (listener != null) listener.onLog(s); }
    private void msg(String from, String text) { if (listener != null) listener.onMessage(from, text); }
    private void changed() { if (listener != null) listener.onChanged(); }
}

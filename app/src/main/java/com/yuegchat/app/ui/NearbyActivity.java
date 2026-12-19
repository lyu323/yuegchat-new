package com.yuegchat.app.ui;

import android.app.Activity;
import android.bluetooth.BluetoothDevice;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.nearby.BtHub;
import com.yuegchat.app.nearby.LanHub;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 近场通信：本地局域网（UDP 发现 + 文本消息）与蓝牙（已配对 RFCOMM）双通道。 */
public class NearbyActivity extends Activity implements LanHub.Listener, BtHub.Listener {

    private final Handler h = new Handler(Looper.getMainLooper());
    private LinearLayout box, lanPeers, btPeers, logBox;
    private TextView lanState, btState;
    private EditText input;
    private LanHub lan;
    private BtHub bt;
    private String account, displayName;
    private final List<String> lanIps = new ArrayList<String>();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        account = SessionManager.getInstance(this).getAccountId();
        displayName = ProfileStore.displayName(this, account);
        lan = LanHub.get(this); lan.setListener(this);
        bt = BtHub.get(this); bt.setListener(this);

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "近场通信",
                "本地局域网 + 蓝牙发消息，不经过任何服务器",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(NearbyActivity.this); } }));

        // ---- 局域网 ----
        box.addView(UiKit.section(this, "本地局域网（同一 Wi-Fi）"));
        LinearLayout card = UiKit.card(this);
        lanState = UiKit.text(this, "", 12, UiKit.TEXT_SUB);
        card.addView(lanState);
        lanPeers = new LinearLayout(this);
        lanPeers.setOrientation(LinearLayout.VERTICAL);
        card.addView(lanPeers);
        card.addView(UiKit.text(this,
                "· 服务在返回本页后继续在后台接收，消息自动存入聊天列表并发通知",
                11, UiKit.TEXT_MUTED));
        box.addView(card);
        box.addView(UiKit.row(this, "启动局域网发现", "UDP 47831 广播发现 + 单播文本消息", "启动",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (lan.start(account, displayName)) UiKit.toast(NearbyActivity.this, "局域网已启动");
                    refresh();
                } }));
        box.addView(UiKit.row(this, "重新广播 / 停止", "刷新在线设备或关闭监听", "切换",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (lan.isRunning()) { lan.stop(); } else { lan.start(account, displayName); }
                    refresh();
                } }));

        // ---- 蓝牙 ----
        box.addView(UiKit.section(this, "蓝牙近场（已配对设备）"));
        LinearLayout bcard = UiKit.card(this);
        btState = UiKit.text(this, "", 12, UiKit.TEXT_SUB);
        bcard.addView(btState);
        btPeers = new LinearLayout(this);
        btPeers.setOrientation(LinearLayout.VERTICAL);
        bcard.addView(btPeers);
        bcard.addView(UiKit.text(this,
                "· 连接断开后点设备可重连；返回页面不停止已建立的连接",
                11, UiKit.TEXT_MUTED));
        box.addView(bcard);
        box.addView(UiKit.row(this, "开启蓝牙服务 / 权限", "RFCOMM 监听，需要附近设备也开着本 App", "开启",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (!bt.hasConnectPermission()) {
                        log("请求 BLUETOOTH_CONNECT 权限…授权后会自动启动服务");
                        ensureBtPermission();
                        UiKit.toast(NearbyActivity.this, "请在弹窗中授权，授权后自动启动");
                    } else {
                        bt.startServer(account, displayName);
                        UiKit.toast(NearbyActivity.this, "蓝牙服务已启动");
                    }
                    refresh();
                } }));
        box.addView(UiKit.row(this, "停止蓝牙服务", "断开全部 RFCOMM 连接", "停止",
                new View.OnClickListener() { @Override public void onClick(View v) { bt.stop(); refresh(); } }));

        // ---- 发送 ----
        box.addView(UiKit.section(this, "发送消息"));
        input = new EditText(this);
        input.setHint("输入消息，选择下方通道发送");
        input.setTextColor(UiKit.TEXT);
        input.setHintTextColor(UiKit.TEXT_MUTED);
        input.setBackground(UiKit.round(UiKit.CARD_2, 14, this));
        input.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 14), UiKit.dp(this, 16), UiKit.dp(this, 14));
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        box.addView(UiKit.row(this, "局域网广播发送", "发给当前发现的全部局域网设备", "发送",
                new View.OnClickListener() { @Override public void onClick(View v) { sendLan(); } }));
        box.addView(UiKit.row(this, "蓝牙连接发送", "发给已建立的全部蓝牙连接", "发送",
                new View.OnClickListener() { @Override public void onClick(View v) { sendBt(); } }));

        // ---- 日志 ----
        box.addView(UiKit.section(this, "运行日志"));
        LinearLayout lc = UiKit.card(this);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        lc.addView(logBox);
        box.addView(lc);
        LinearLayout tip = UiKit.card(this);
        tip.addView(UiKit.text(this,
                "· 局域网需两台设备在同一 Wi-Fi，且路由器未开启 AP 隔离\n"
              + "· 蓝牙仅连接「已配对」设备，双方需先在系统设置配对并同时打开本页\n"
              + "· 全部报文只在本机网络内传输；远程后端保持关闭，消息不上传服务器\n"
              + "· 收到的消息统一落本机库：回到「消息」页即可看到，加密通话密文需会话密钥解密",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2);
        tlp.topMargin = UiKit.dp(this, 12);
        box.addView(tip, tlp);

        refresh();
    }

    private void ensureBtPermission() {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                if (checkSelfPermission("android.permission.BLUETOOTH_CONNECT") != 0) {
                    requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"}, 2001);
                }
            } catch (Throwable ignored) {}
        }
    }

    /** 蓝牙权限授权后自动补做启动/连接，旧版申请完就不管了 → 表现为「点了没反应」 */
    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != 2001 || !alive()) return;
        boolean ok = results != null && results.length > 0
                && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        if (ok) {
            log("BLUETOOTH_CONNECT 已授权，正在启动蓝牙服务…");
            bt.startServer(account, displayName);
            UiKit.toast(this, "已授权，蓝牙服务已启动");
        } else {
            log("BLUETOOTH_CONNECT 被拒绝，请到系统设置授予附近设备权限");
            UiKit.toast(this, "未授权，蓝牙功能不可用");
        }
        refresh();
    }

    private void sendLan() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) { UiKit.toast(this, "请输入消息"); return; }
        if (!lan.isRunning()) { UiKit.toast(this, "请先启动局域网发现"); return; }
        lan.announce();
        int n = 0;
        synchronized (lanIps) {
            for (String ip : lanIps) { if (lan.send(ip, text)) n++; }
        }
        if (n == 0) {
            // 尚未发现设备时也尝试子网广播一次文本
            lan.send(lan.localIp().replaceAll("\\.\\d+$", ".255"), text);
            UiKit.toast(this, "已向子网广播（暂无已发现设备）");
        } else {
            log("我 → " + n + " 台设备：" + text);
            UiKit.toast(this, "已发送给 " + n + " 台设备");
        }
        input.setText("");
    }

    private void sendBt() {
        String text = input.getText().toString().trim();
        if (text.isEmpty()) { UiKit.toast(this, "请输入消息"); return; }
        int n = bt.send(text);
        if (n == 0) UiKit.toast(this, "暂无蓝牙连接，请先点已配对设备连接");
        else { log("我 → " + n + " 个蓝牙连接：" + text); UiKit.toast(this, "已发送给 " + n + " 个连接"); }
        input.setText("");
    }

    private void refresh() {
        if (lanState == null || isFinishing() || isDestroyedCompat()) return;
        lanState.setText("状态：" + (lan.isRunning() ? "监听中" : "未启动")
                + " / 本机 IP：" + lan.localIp() + " / 端口 " + LanHub.PORT
                + " / 已发现 " + lan.peers().size() + " 台");
        lanPeers.removeAllViews();
        lanIps.clear();
        for (Map.Entry<String, String> e : lan.snapshot().entrySet()) {
            final String ip = e.getKey();
            lanIps.add(ip);
            TextView t = UiKit.text(this, "▸ " + e.getValue() + "  (" + ip + ")  点击单独发送",
                    12, UiKit.accent(this));
            t.setPadding(0, UiKit.dp(this, 8), 0, 0);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                String s = input.getText().toString().trim();
                if (s.isEmpty()) { UiKit.toast(NearbyActivity.this, "请先输入消息"); return; }
                lan.send(ip, s);
                log("我 → " + ip + "：" + s);
                input.setText("");
            } });
            lanPeers.addView(t);
        }
        btState.setText(bt.stateText(this));
        btPeers.removeAllViews();
        for (final BluetoothDevice d : bt.bonded()) {
            TextView t = UiKit.text(this, "▸ " + safeName(d) + "  (" + d.getAddress() + ")  点击连接",
                    12, UiKit.accent(this));
            t.setPadding(0, UiKit.dp(this, 8), 0, 0);
            t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                ensureBtPermission();
                bt.startServer(account, displayName);
                bt.connect(d);
            } });
            btPeers.addView(t);
        }
        if (bt.bonded().isEmpty())
            btPeers.addView(UiKit.text(this, "暂无已配对设备，请先到系统蓝牙设置配对", 12, UiKit.TEXT_MUTED));
    }

    private String safeName(BluetoothDevice d) {
        try { String n = d.getName(); return n == null || n.isEmpty() ? "蓝牙设备" : n; }
        catch (Throwable t) { return "蓝牙设备"; }
    }

    private void log(String s) {
        if (logBox == null) return;
        TextView t = UiKit.text(this, s, 11, UiKit.TEXT_SUB);
        t.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 3));
        logBox.addView(t);
        while (logBox.getChildCount() > 60) logBox.removeViewAt(0);
    }

    @Override public void onLog(final String s) { ui(new Runnable() { @Override public void run() { log(s); } }); }
    @Override public void onPeersChanged() { ui(new Runnable() { @Override public void run() { refresh(); } }); }
    @Override public void onChanged() { ui(new Runnable() { @Override public void run() { refresh(); } }); }
    @Override public void onMessage(final String from, final String name, final String text) {
        try { com.yuegchat.app.utils.NotifyHelper.message(this, from, name, text); } catch (Throwable ignored) {}
        ui(new Runnable() { @Override public void run() { log(name + " (" + from + ") → 我：" + text); } });
    }
    @Override public void onMessage(final String from, final String text) {
        try { com.yuegchat.app.utils.NotifyHelper.message(this, from, "[蓝牙] " + from, text); } catch (Throwable ignored) {}
        ui(new Runnable() { @Override public void run() { log("[蓝牙] " + from + " → 我：" + text); } });
    }

    private boolean isDestroyedCompat() {
        return android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed();
    }

    private boolean alive() { return !isFinishing() && !isDestroyedCompat(); }

    /** 所有后台回调统一走这里，页面已销毁就不再排队 UI 操作 */
    private void ui(Runnable r) {
        if (alive()) h.post(r);
    }

    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { lan.setListener(null); bt.setListener(null); } catch (Throwable ignored) {}
        try { h.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
    }
}

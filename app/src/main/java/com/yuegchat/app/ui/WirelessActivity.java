package com.yuegchat.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.wireless.AdbBridge;
import com.yuegchat.app.wireless.ShizukuClientProvider;
import com.yuegchat.app.wireless.ShellHub;
import com.yuegchat.app.wireless.WirelessAdb;
import com.yuegchat.app.wireless.WirelessAdbService;

/** 内置无线调试：App 内直接完成发现 / 配对 / 连接 / shell 验证，全中文、纯本地。 */
public class WirelessActivity extends Activity implements WirelessAdb.Log {

    private LinearLayout box, statusBox, logBox;
    private final Handler h = new Handler(Looper.getMainLooper());
    private WirelessAdb w;
    private final Runnable refresh = new Runnable() {
        @Override public void run() { renderStatus(); h.postDelayed(this, 3000L); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); buildUi(); }
        catch (Throwable t) {
            android.util.Log.e("YUegChat", "WirelessActivity onCreate", t);
            TextView tv = UiKit.text(this, "无线调试页加载失败\n" + android.util.Log.getStackTraceString(t), 12, UiKit.DANGER);
            tv.setBackgroundColor(UiKit.BG);
            tv.setTextIsSelectable(true);
            setContentView(tv);
        }
    }

    private void buildUi() {
        w = WirelessAdb.get(this);
        w.setLog(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 32));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "内置无线调试",
                "通知栏输 6 位配对码 · 不需要电脑 · 可选 Shizuku binder",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(WirelessActivity.this); } }));

        box.addView(UiKit.section(this, "连接状态（每 3 秒刷新）"));
        LinearLayout card = UiKit.card(this);
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(statusBox);
        box.addView(card);
        renderStatus();

        box.addView(UiKit.section(this, "操作"));
        box.addView(UiKit.row(this, "① 通知栏输码激活", "启动前台服务，下拉通知直接输入配对码", "启动",
                new View.OnClickListener() { @Override public void onClick(View v) { activate(); } }));
        addGap();
        box.addView(UiKit.row(this, "② App 内直接输码", "配对弹窗保持打开时，可在这里输入 6 位码", "输入",
                new View.OnClickListener() { @Override public void onClick(View v) { askCode(); } }));
        addGap();
        box.addView(UiKit.row(this, "③ 安全只读通道", "只放行只读查询命令，已移除重启/改写系统状态的操作", "说明",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    new AlertDialog.Builder(WirelessActivity.this).setTitle("只读通道安全说明")
                            .setMessage(AdbBridge.safePolicy() + "\n\n测试结果：" + ShellHub.reject("reboot"))
                            .setPositiveButton("知道了", null).show();
                } }));
        addGap();
        box.addView(UiKit.row(this, "④ 重新搜索端口", "刷新 mDNS 发现与本机 LISTEN 端口", "刷新",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    w.forceDiscovery(); UiKit.toast(WirelessActivity.this, "已重新搜索");
                } }));

        box.addView(UiKit.section(this, "系统入口与命令"));
        box.addView(UiKit.row(this, "一键启动 Shizuku 服务", "配对后用 ADB shell 直接启动 server", "启动",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        UiKit.toast(WirelessActivity.this, "正在启动…");
                        new Thread(new Runnable() {
                            @Override public void run() {
                                final String r = ShellHub.startShizuku(WirelessActivity.this);
                                h.post(new Runnable() { @Override public void run() {
                                    onLog(r);
                                    UiKit.toast(WirelessActivity.this, r);
                                } });
                            }
                        }, "start-shizuku").start();
                    }
                }));
        addGap();
        box.addView(UiKit.row(this, "开发者选项", "打开系统开发者设置", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    new AdbBridge(WirelessActivity.this, null).openDeveloperSettings();
                } }));
        addGap();
        box.addView(UiKit.row(this, "无线调试设置页", "打开系统无线调试页面", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    new AdbBridge(WirelessActivity.this, null).openWirelessDebug();
                } }));
        addGap();
        box.addView(UiKit.row(this, "复制 Shizuku 启动命令", "供已配对的 ADB shell 启动 Shizuku 服务", "复制",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.copy(WirelessActivity.this, "Shizuku 启动命令", ShellHub.shizukuStartCommand());
                } }));
        addGap();
        box.addView(UiKit.row(this, "去联网服务", "本机做成服务器，HTTP / TCP 收发消息", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(WirelessActivity.this, NetworkActivity.class);
                } }));
        addGap();
        box.addView(UiKit.row(this, "复制 adb pair / connect", "本机 IP + 当前端口生成命令", "复制",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    String ip = AdbBridge.localIp();
                    String s = AdbBridge.pairCommand(ip, String.valueOf(w.pairingPort), "配对码")
                            + "\n" + AdbBridge.connectCommand(ip, w.connectPort);
                    UiKit.copy(WirelessActivity.this, "ADB 命令", s);
                } }));

        box.addView(UiKit.section(this, "运行日志"));
        LinearLayout lc = UiKit.card(this);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        lc.addView(logBox);
        box.addView(lc);

        box.addView(UiKit.section(this, "说明"));
        LinearLayout tip = UiKit.card(this);
        TextView d = UiKit.text(this,
                "· 配对码只在系统「使用配对码配对设备」私有窗口显示，任何 App 都读不到，需你手动输一次。\n"
              + "· 配对弹窗关闭后 adbd 会停止监听配对端口，发现连接被拒时先重新打开弹窗再点「重新搜索端口」。\n"
              + "· 本页与聊天、朋友圈等基础功能完全解耦：没有 ADB 通道也不影响 App 使用。\n"
              + "· 全部实现为 App 内置 Java 代码（SPAKE2 / TLS / ADB 协议 / 通知栏 RemoteInput），不下载、不安装、不依赖其他 App。",
                12, UiKit.TEXT_SUB);
        tip.addView(d);
        box.addView(tip);

        View back = UiKit.primaryButton(this, "返回", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiKit.dp(this, 24);
        box.addView(back, lp);
        w.startDiscovery();
    }

    private void addGap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, UiKit.dp(this, 8)));
        box.addView(v);
    }

    private void renderStatus() {
        if (isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
        if (statusBox == null || w == null) return;
        statusBox.removeAllViews();
        try {
            for (String s : w.status()) {
                TextView t = UiKit.text(this, s, 13,
                        s.startsWith("✔") || s.contains("✔") ? UiKit.C_00E5FF : UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 3));
                statusBox.addView(t);
            }
            TextView ch = UiKit.text(this,
                    "当前执行通道：" + (w.connected ? "内置无线调试 ADB shell" : "无（基础功能不受影响）")
                    + "\nShizuku binder：" + (ShizukuClientProvider.getBinder() == null ? "未送达（切回前台一次）" : "已接收"),
                    12, UiKit.TEXT_MUTED);
            ch.setPadding(0, UiKit.dp(this, 8), 0, 0);
            statusBox.addView(ch);
        } catch (Throwable ignored) {}
    }

    private void activate() {
        if (Build.VERSION.SDK_INT >= 33 && !UiKit.notificationGranted(this)) {
            try { requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1002); }
            catch (Throwable ignored) {}
            UiKit.toast(this, "请先允许通知权限，再点一次启动");
            return;
        }
        try {
            Intent i = WirelessAdbService.start(this);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
            UiKit.toast(this, "已启动，下拉通知栏输入 6 位配对码");
        } catch (Throwable t) { UiKit.toast(this, "启动失败：" + t.getClass().getSimpleName()); }
    }

    private void askCode() {
        final EditText et = new EditText(this);
        et.setHint("6 位配对码");
        et.setInputType(InputType.TYPE_CLASS_NUMBER);
        et.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 12), UiKit.dp(this, 20), UiKit.dp(this, 12));
        new AlertDialog.Builder(this).setTitle("输入配对码")
                .setMessage("请保持系统「使用配对码配对设备」弹窗打开")
                .setView(et)
                .setPositiveButton("开始配对", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int x) { doPair(et.getText().toString().trim()); }
                }).setNegativeButton("取消", null).show();
    }

    private void doPair(final String code) {
        if (code.length() < 6) { UiKit.toast(this, "请输入 6 位配对码"); return; }
        UiKit.toast(this, "正在配对…");
        new Thread(new Runnable() {
            @Override public void run() {
                final boolean ok = w.pair(code);
                h.post(new Runnable() { @Override public void run() {
                    UiKit.toast(WirelessActivity.this, ok ? "✔ 配对成功" : "✘ 配对失败：" + w.lastResult);
                    renderStatus();
                } });
            }
        }, "adb-pair-local").start();
    }

    @Override public void onLog(final String s) {
        h.post(new Runnable() {
            @Override public void run() {
                if (logBox == null) return;
                TextView t = UiKit.text(WirelessActivity.this, s, 11, UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(WirelessActivity.this, 2), 0, UiKit.dp(WirelessActivity.this, 2));
                logBox.addView(t);
                while (logBox.getChildCount() > 60) logBox.removeViewAt(0);
            }
        });
    }

    @Override protected void onResume() { super.onResume(); h.post(refresh); }
    @Override protected void onPause() { super.onPause(); h.removeCallbacks(refresh); }
    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { h.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
        try { w.setLog(null); w.stopDiscovery(); } catch (Throwable ignored) {}
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (c == 1002) UiKit.toast(this, UiKit.notificationGranted(this) ? "通知权限已授权，请再点启动" : "通知权限未授权");
    }
}

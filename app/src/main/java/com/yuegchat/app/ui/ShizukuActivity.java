package com.yuegchat.app.ui;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.utils.ShizukuManager;
import com.yuegchat.app.wireless.ShellHub;
import com.yuegchat.app.wireless.ShizukuBridge;
import com.yuegchat.app.wireless.ShizukuClientProvider;

import java.io.File;

/** Shizuku 增强页：binder 接收、授权弹窗、真实 shell 通道、rish 部署与诊断。 */
public class ShizukuActivity extends Activity implements ShizukuBridge.Callback {

    private LinearLayout box, statusBox, logBox;
    private final Handler h = new Handler(Looper.getMainLooper());
    private ShizukuBridge bridge;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); buildUi(); }
        catch (Throwable t) {
            android.util.Log.e("YUegChat", "ShizukuActivity onCreate", t);
            TextView tv = UiKit.text(this, "Shizuku 页加载失败\n" + android.util.Log.getStackTraceString(t), 12, UiKit.DANGER);
            tv.setBackgroundColor(UiKit.BG); tv.setTextIsSelectable(true);
            setContentView(tv);
        }
    }

    private void buildUi() {
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 32));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "Shizuku 增强",
                "官方权限机制 · App 内接收 binder · 真实 shell 通道",
                new View.OnClickListener() { @Override public void onClick(View v) { finish(); } }));

        box.addView(UiKit.section(this, "服务状态"));
        LinearLayout card = UiKit.card(this);
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(statusBox);
        box.addView(card);
        renderStatus();

        box.addView(UiKit.section(this, "授权与执行"));
        box.addView(UiKit.row(this, "一键申请授权", "调用官方 requestPermission 弹窗", "申请",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (bridge != null) bridge.requestPermission(new Runnable() {
                        @Override public void run() { renderStatus(); }
                    });
                    renderStatus();
                } }));
        addGap();
        box.addView(UiKit.row(this, "执行示例 shell", "经 newProcess 执行 id，验证真实权限", "执行",
                new View.OnClickListener() { @Override public void onClick(View v) { testShell(); } }));
        addGap();
        box.addView(UiKit.row(this, "部署 / 检查 rish", "部署内置 rish 并修复执行权限", "检查",
                new View.OnClickListener() { @Override public void onClick(View v) { checkRish(); } }));
        addGap();
        box.addView(UiKit.row(this, "完整诊断", "读取 rish、设备信息与通道状态", "诊断",
                new View.OnClickListener() { @Override public void onClick(View v) { diagnose(); } }));

        box.addView(UiKit.section(this, "启动与联动"));
        box.addView(UiKit.row(this, "一键启动 Shizuku 服务", "经当前 shell 通道执行 start.sh，无需打开其他 App", "启动",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { startServer(); }
                }));
        gap();
        box.addView(UiKit.row(this, "去内置无线调试", "不依赖 Shizuku 直接拿 ADB shell", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(ShizukuActivity.this, WirelessActivity.class);
                } }));
        addGap();
        box.addView(UiKit.row(this, "复制 Shizuku 启动命令", "无线调试 shell 启动 server 用", "复制",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.copy(ShizukuActivity.this, "Shizuku 启动命令", ShellHub.shizukuStartCommand());
                } }));

        box.addView(UiKit.section(this, "运行日志"));
        LinearLayout lc = UiKit.card(this);
        logBox = new LinearLayout(this);
        logBox.setOrientation(LinearLayout.VERTICAL);
        lc.addView(logBox);
        box.addView(lc);

        box.addView(UiKit.section(this, "机制说明"));
        LinearLayout tip = UiKit.card(this);
        tip.addView(UiKit.text(this,
                "· 本 App 已声明 moe.shizuku.manager.permission.API_V23 与自己的 .shizuku provider，"
              + "Shizuku server 会主动把 binder 送进来，无需跨用户权限。\n"
              + "· 若显示「binder 未送达」：在 Shizuku 里点「通过无线调试启动」，再切回本 App 前台一次。\n"
              + "· 授权走官方 requestPermission(14)，权限判定走 checkSelfPermission(15)，"
              + "命令执行走 newProcess(7) 返回的 IRemoteProcess 输出流，全部为手工 AIDL transact。\n"
              + "· 已有 root 或内置无线调试 ADB shell 时，即使 Shizuku 不可用也能执行 shell。",
                12, UiKit.TEXT_SUB));
        box.addView(tip);

        View back = UiKit.primaryButton(this, "返回", new View.OnClickListener() {
            @Override public void onClick(View v) { finish(); }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiKit.dp(this, 24);
        box.addView(back, lp);
    }

    private void addGap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, UiKit.dp(this, 8)));
        box.addView(v);
    }

    private void line(String s, int color) {
        TextView t = UiKit.text(this, s, 13, color);
        t.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 3));
        statusBox.addView(t);
    }

    private void renderStatus() {
        if (statusBox == null) return;
        statusBox.removeAllViews();
        try {
            bridge = new ShizukuBridge(this, this);
            line("① " + bridge.summary(), bridge.serviceOnline ? UiKit.C_00E5FF : UiKit.TEXT_SUB);
            line("② binder：" + (ShizukuClientProvider.getBinder() == null ? "未送达"
                    : "已接收（" + new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                        .format(new java.util.Date(ShizukuClientProvider.receivedAt())) + "）"), UiKit.TEXT_SUB);
            line("③ server 版本：" + (bridge.version.isEmpty() ? "未知" : bridge.version)
                    + " / uid：" + bridge.getUid(), UiKit.TEXT_SUB);
            line("④ SELinux：" + bridge.getSELinuxContext(), UiKit.TEXT_SUB);
            line("⑤ SDK 授权：" + (bridge.checkSelfPermission() ? "✔ 已授权" : "○ 未授权")
                    + " · 通道验证请点「执行示例 shell」", UiKit.TEXT_SUB);
            line("⑥ 当前通道：" + (ShellHub.hasRoot() ? "已有 root：su -c" : (bridge.granted ? "Shizuku shell" : "待获取")),
                    UiKit.TEXT_SUB);
        } catch (Throwable t) { line("检测异常：" + t.getClass().getSimpleName(), UiKit.DANGER); }
    }

    private void gap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, UiKit.dp(this, 8)));
        box.addView(v);
    }

    private void startServer() {
        onLog("$ 启动 Shizuku 服务…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = ShellHub.startShizuku(ShizukuActivity.this);
                h.post(new Runnable() { @Override public void run() {
                    onLog(r);
                    UiKit.toast(ShizukuActivity.this, r);
                    renderStatus();
                } });
            }
        }, "start-shizuku").start();
    }

    private void testShell() {
        onLog("$ id（经当前可用通道）");
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = ShellHub.exec(ShizukuActivity.this, "id", 6000);
                h.post(new Runnable() { @Override public void run() { onLog(r == null ? "（无输出）" : r); } });
            }
        }, "shizuku-test").start();
    }

    private void checkRish() {
        try {
            boolean ok = ShizukuManager.deploy(this);
            boolean fix = ShizukuManager.fixRishPermission(this);
            File f = new File(ShizukuManager.getRishPath(this));
            onLog("rish 部署=" + ok + " 权限修复=" + fix + " 路径=" + f.getAbsolutePath()
                    + " 可执行=" + f.canExecute());
            UiKit.toast(this, ok ? "rish 已就绪" : "rish 部署未完成");
        } catch (Throwable t) { onLog("rish 检查异常：" + t); }
    }

    private void diagnose() {
        onLog("--- 环境诊断 ---");
        try { for (String s : ShellHub.diagnose(this)) onLog(s); }
        catch (Throwable t) { onLog("诊断异常：" + t); }
        try { onLog(ShizukuManager.diagnose(this)); }
        catch (Throwable t) { onLog("rish 诊断异常：" + t); }
        onLog("--- 设备信息 ---");
        try { onLog(ShizukuManager.getDeviceInfo(this)); }
        catch (Throwable t) { onLog("设备信息异常：" + t); }
    }

    @Override public void onLog(final String s) {
        h.post(new Runnable() {
            @Override public void run() {
                if (logBox == null) return;
                TextView t = UiKit.text(ShizukuActivity.this, s, 11, UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(ShizukuActivity.this, 2), 0, UiKit.dp(ShizukuActivity.this, 2));
                logBox.addView(t);
                while (logBox.getChildCount() > 80) logBox.removeViewAt(0);
            }
        });
    }
}

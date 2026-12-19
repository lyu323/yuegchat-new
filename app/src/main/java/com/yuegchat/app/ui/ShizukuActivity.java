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
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(ShizukuActivity.this); } }));

        box.addView(UiKit.section(this, "服务状态"));
        LinearLayout card = UiKit.card(this);
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(statusBox);
        box.addView(card);
        renderStatus();

        box.addView(UiKit.section(this, "授权与执行"));
        box.addView(UiKit.row(this, "刷新状态", "重新读取 binder / 授权 / AIDL 口径，不执行任何命令", "刷新",
                new View.OnClickListener() { @Override public void onClick(View v) { renderStatus(); } }));
        addGap();
        box.addView(UiKit.row(this, "一键申请授权", "调用官方 requestPermission 弹窗", "申请",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (bridge != null) bridge.requestPermission(new Runnable() {
                        @Override public void run() { renderStatus(); }
                    });
                    renderStatus();
                } }));
        addGap();
        box.addView(UiKit.row(this, "部署 / 检查 rish", "部署内置 rish 并修复执行权限", "检查",
                new View.OnClickListener() { @Override public void onClick(View v) { checkRish(); } }));
        addGap();
        box.addView(UiKit.row(this, "完整诊断", "读取 rish、设备信息与通道状态", "诊断",
                new View.OnClickListener() { @Override public void onClick(View v) { diagnose(); } }));
        addGap();
        box.addView(UiKit.row(this, "只读通道自检", "用户主动触发一次 id（只读），验证 shell 是否真能用", "自检",
                new View.OnClickListener() { @Override public void onClick(View v) { selfCheck(); } }));
        addGap();
        box.addView(UiKit.row(this, "复制完整诊断", "状态 + 通道 + rish 信息一键复制", "复制",
                new View.OnClickListener() { @Override public void onClick(View v) { copyDiagnose(); } }));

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
        box.addView(UiKit.row(this, "去联网服务", "本机做成服务器，HTTP / TCP 收发消息", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(ShizukuActivity.this, NetworkActivity.class);
                } }));
        addGap();
        box.addView(UiKit.row(this, "打开 Shizuku App", "跳到已安装的 Shizuku 管理端", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) { openShizukuApp(); } }));
        addGap();
        box.addView(UiKit.row(this, "Shizuku 终端", "新建终端会话，执行只读命令", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(ShizukuActivity.this,
                            com.yuegchat.app.activities.ShizukuTerminalActivity.class);
                    i.putExtra("new_session", true);
                    startActivity(i);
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
              + "命令执行走 IShizukuService.newProcess 返回的 IRemoteProcess 输出流；\n"
              + "· 已删除「执行示例 shell」等测试入口、su 通道与所有改写系统状态的命令，避免误触软重启。\n"
              + "· 安全策略：" + com.yuegchat.app.wireless.AdbBridge.safePolicy() + "\n"
              + "· 官方现行 server 启动入口是 nativeLibraryDir/libshizuku.so（旧版 start.sh 仅作兜底）。\n"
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
        if (isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed())) return;
        if (statusBox == null) return;
        statusBox.removeAllViews();
        try {
            bridge = new ShizukuBridge(this, this);
            line("① " + bridge.summary(), bridge.serviceOnline ? UiKit.C_00E5FF : UiKit.TEXT_SUB);
            line("② binder：" + (ShizukuClientProvider.getBinder() == null ? "未送达（官方机制：server 在 App 进程启动时经 .shizuku provider 注入，切回本 App 前台一次即可）"
                    : "已接收（" + new java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                        .format(new java.util.Date(ShizukuClientProvider.receivedAt())) + "）"), UiKit.TEXT_SUB);
            line("③ server 版本：" + (bridge.version.isEmpty() ? "未知" : bridge.version)
                    + " / uid：" + bridge.getUid(), UiKit.TEXT_SUB);
            line("④ SELinux：" + bridge.getSELinuxContext(), UiKit.TEXT_SUB);
            line("⑤ SDK 授权：" + (bridge.checkSelfPermission() ? "✔ 已授权" : "○ 未授权")
                    + " · 已移除测试 shell 入口", UiKit.TEXT_SUB);
            line("⑥ 只读自检：手动触发，默认不执行任何命令", UiKit.TEXT_SUB);
            line("⑦ 当前通道：" + (ShellHub.hasRoot(this) ? "已有 root：su -c" : (bridge.granted ? "Shizuku shell" : "待获取"))
                    + " / AIDL 口径：" + ShizukuBridge.codeSetName(),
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

    /** 只读自检：只在用户点「自检」时跑一次，不自动 fork、不碰系统状态 */
    private void selfCheck() {
        onLog("$ id  (只读自检)");
        new Thread(new Runnable() {
            @Override public void run() {
                String r = "自检未完成";
                try {
                    ShizukuBridge b = new ShizukuBridge(ShizukuActivity.this, null);
                    ShizukuBridge.ExecChannel ch = b.channel();
                    r = ch == null ? "无可用 Shizuku 通道（binder 未送达或未授权）"
                            : ch.exec("id", 5000).trim();
                } catch (Throwable t) { r = "自检异常：" + t.getClass().getSimpleName(); }
                final String result = r;
                h.post(new Runnable() { @Override public void run() {
                    onLog(result.isEmpty() ? "（无输出：通道可能未就绪）" : result);
                    UiKit.toast(ShizukuActivity.this,
                            result.contains("uid=") ? "shell 通道可用" : "shell 通道未就绪");
                    renderStatus();
                } });
            }
        }, "shizuku-selfcheck").start();
    }

    private void openShizukuApp() {
        try {
            String[] pkgs = {"moe.shizuku.privileged.api", "moe.shizuku.manager"};
            for (String p : pkgs) {
                android.content.Intent i = getPackageManager().getLaunchIntentForPackage(p);
                if (i != null) { startActivity(i); onLog("已打开 " + p); return; }
            }
            onLog("未找到 Shizuku 管理端 App，请先安装 Shizuku");
            UiKit.toast(this, "未安装 Shizuku App");
        } catch (Throwable t) { onLog("打开失败：" + t.getClass().getSimpleName()); }
    }

    private void copyDiagnose() {
        try {
            StringBuilder sb = new StringBuilder("YUegChat Shizuku 诊断\n");
            ShizukuBridge b = new ShizukuBridge(this, null);
            sb.append(b.summary()).append('\n')
              .append("binder：").append(ShizukuClientProvider.getBinder() == null ? "未送达" : "已接收").append('\n')
              .append("API 口径：").append(ShizukuBridge.codeSetName()).append('\n');
            for (String s : ShellHub.diagnose(this)) sb.append(s).append('\n');
            sb.append(ShizukuManager.diagnose(this));
            UiKit.copy(this, "Shizuku 诊断", sb.toString());
            onLog("诊断信息已复制");
        } catch (Throwable t) { onLog("复制诊断失败：" + t.getClass().getSimpleName()); }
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
                if (logBox == null || isFinishing()) return;
                TextView t = UiKit.text(ShizukuActivity.this, s, 11, UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(ShizukuActivity.this, 2), 0, UiKit.dp(ShizukuActivity.this, 2));
                logBox.addView(t);
                while (logBox.getChildCount() > 80) logBox.removeViewAt(0);
            }
        });
    }

    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }

    @Override protected void onDestroy() {
        super.onDestroy();
        try { h.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
    }
}

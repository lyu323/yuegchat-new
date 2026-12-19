package com.yuegchat.app.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.yuegchat.app.activities.BackupRestoreActivity;
import com.yuegchat.app.activities.ShizukuTerminalActivity;
import com.yuegchat.app.plugins.PluginActivity;
import com.yuegchat.app.plugins.PluginDevGuideActivity;
import com.yuegchat.app.plugins.PluginMarketActivity;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.wireless.ShellHub;

import java.io.File;

/**
 * 「终端工具箱」页构建器：把设置中心的全部功能搬到这里，统一分组、卡片、主题色与按压反馈。
 * 纯代码 UI，与原有界面风格一致；所有入口都是 App 内已有能力，无新增外部依赖。
 */
public final class Toolbox {

    private Toolbox() {}

    public static void build(final Activity a, LinearLayout root) {
        if (a == null || root == null) return;
        root.removeAllViews();
        try {
            root.setBackgroundColor(UiKit.BG);
            int pad = UiKit.dp(a, 16);
            root.setPadding(pad, UiKit.dp(a, 18), pad, UiKit.dp(a, 32));

            // 页头
            LinearLayout head = new LinearLayout(a);
            head.setOrientation(LinearLayout.VERTICAL);
            head.setBackground(UiKit.round(UiKit.CARD_2, 16, a));
            head.setPadding(UiKit.dp(a, 18), UiKit.dp(a, 20), UiKit.dp(a, 18), UiKit.dp(a, 20));
            TextView t = UiKit.text(a, "🖥  终端工具箱", 22, UiKit.TEXT);
            t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            head.addView(t);
            TextView sub = UiKit.text(a, "外观 · 功能 · 权限 · 诊断 · 脚本，全部本地运行不联网", 12, UiKit.TEXT_MUTED);
            sub.setPadding(0, UiKit.dp(a, 6), 0, 0);
            head.addView(sub);
            root.addView(head);

            // ---- 快捷工具（图二原有 4 张卡片，全部接上真实功能）----
            root.addView(UiKit.section(a, "快捷工具"));
            featureCard(a, root, "🖥", "图形终端", "对接 Termux / 自研终端控制台", "打开",
                    go(a, ShizukuTerminalActivity.class));
            featureCard(a, root, "⚙", "Shizuku 工具箱", "binder 接收 · 官方授权弹窗 · ADB Shell", "打开",
                    go(a, ShizukuActivity.class));
            featureCard(a, root, "🧩", "插件市场", "安装、管理自定义 JS 插件", "打开",
                    go(a, PluginMarketActivity.class));
            featureCard(a, root, "📜", "运维脚本库", "一键执行常用玩机命令", "打开",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showScripts(a); }
                    });
            featureCard(a, root, "📡", "通信中心", "局域网 / 蓝牙 / 联网 / 加密会话状态总览", "打开",
                    go(a, CommunicationHubActivity.class));
            featureCard(a, root, "🔐", "加密通话", "会话密钥 · 指纹比对 · 端到端加密消息", "打开",
                    go(a, SecureCallActivity.class));
            featureCard(a, root, "👥", "本地群聊", "创建群 / 按群号加入，消息存本机", "打开",
                    go(a, GroupCenterActivity.class));
            featureCard(a, root, "▣", "二维码中心", "加好友码 / 扫码登录码 / 付款码 / 自定义码", "打开",
                    go(a, QRCenterActivity.class));
            featureCard(a, root, "🌐", "联网服务", "本机即服务器 · HTTP API + TCP 长连接收发消息", "打开",
                    go(a, NetworkActivity.class));
            featureCard(a, root, "📡", "近场通信", "局域网 UDP 广播 + 蓝牙 RFCOMM 发消息", "打开",
                    go(a, NearbyActivity.class));

            // ---- 外观（原设置中心）----
            root.addView(UiKit.section(a, "外观"));
            addRow(a, root, "主题强调色", "主色与渐变、选中态统一换色", UiKit.accentName(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            int cur = UiKit.prefs(a).getInt("accent", 0);
                            UiKit.prefs(a).edit().putInt("accent", (cur + 1) % UiKit.ACCENT_COUNT).commit();
                            UiKit.applyTheme(a);
                            UiKit.toast(a, "已切换为「" + UiKit.accentName(a) + "」");
                            a.recreate();
                        }
                    });
            addRow(a, root, "卡片圆角风格", "紧凑 / 标准 / 圆润 / 胶囊，全 App 卡片统一", UiKit.radiusName(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            int cur = UiKit.prefs(a).getInt("radius", 1);
                            UiKit.prefs(a).edit().putInt("radius", (cur + 1) % UiKit.RADIUS_COUNT).commit();
                            UiKit.toast(a, "已切换为「" + UiKit.radiusName(a) + "」");
                            a.recreate();
                        }
                    });
            addRow(a, root, "界面字号", "影响所有页面的文字大小", UiKit.textScaleName(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            int cur = UiKit.prefs(a).getInt("text_scale", 1);
                            UiKit.prefs(a).edit().putInt("text_scale", (cur + 1) % 4).commit();
                            UiKit.toast(a, "已切换为「" + UiKit.textScaleName(a) + "」");
                            a.recreate();
                        }
                    });
            addRow(a, root, "界面动效", "开屏 3D 与页面切换动画", bool(UiKit.animation(a)),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            boolean b = !UiKit.animation(a);
                            UiKit.prefs(a).edit().putBoolean("animation", b).commit();
                            UiKit.toast(a, "界面动效：" + bool(b));
                        }
                    });
            addRow(a, root, "沉浸式状态栏", "统一状态栏与导航栏配色", bool(UiKit.immersive(a)),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            boolean b = !UiKit.immersive(a);
                            UiKit.prefs(a).edit().putBoolean("immersive", b).commit();
                            UiKit.applyImmersive(a);
                            UiKit.toast(a, "沉浸式状态栏：" + bool(b));
                        }
                    });

            // ---- 功能入口 ----
            root.addView(UiKit.section(a, "功能"));
            addRow(a, root, "备份与还原", "导出 / 导入本地数据", "打开", go(a, BackupRestoreActivity.class));
            addRow(a, root, "插件管理", "安装、启用、卸载本地插件", "打开", go(a, PluginActivity.class));
            addRow(a, root, "插件开发指南", "插件结构与 API 说明", "打开", go(a, PluginDevGuideActivity.class));
            addRow(a, root, "插件快捷动作", "聊天 / 我的 / 动态页可直接执行已装插件", "打开",
                    go(a, com.yuegchat.app.plugins.PluginHubActivity.class));
            addRow(a, root, "插件使用说明", "安装后怎么用、哪些插件需要 Shizuku / ADB 通道", "查看",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showPluginGuide(a); }
                    });
            addRow(a, root, "二维码中心", "全局二维码：加好友、扫码登录、付款码", "打开",
                    go(a, QRCenterActivity.class));
            addRow(a, root, "联网服务", "本机做成服务器，HTTP / TCP 收发消息进聊天列表", "打开",
                    go(a, NetworkActivity.class));
            addRow(a, root, "会员中心", "本地装扮权益、主题与圆角档位", "打开",
                    go(a, MemberCenterActivity.class));
            addRow(a, root, "社区话题", "创建 / 浏览本地社区话题", "打开",
                    go(a, CommunityTopicActivity.class));
            addRow(a, root, "收付款", "离线收款信息码（不结算）", "打开",
                    go(a, PayCodeActivity.class));
            addRow(a, root, "传文件", "选文件存本机并经联网服务投递信息", "打开",
                    go(a, FileTransferActivity.class));
            addRow(a, root, "相册与收藏", "本机图片、文件与文字收藏", "打开",
                    go(a, CollectionActivity.class));
            addRow(a, root, "分享邀请", "生成可被扫一扫识别的邀请码", "打开",
                    go(a, InviteActivity.class));
            addRow(a, root, "加密通话", "端到端加密会话消息与密钥管理", "打开",
                    go(a, SecureCallActivity.class));
            addRow(a, root, "近场通信", "局域网 UDP + 蓝牙 RFCOMM 发消息", "打开",
                    go(a, NearbyActivity.class));
            addRow(a, root, "内置无线调试", "通知栏输配对码 · App 内 ADB shell", "打开",
                    go(a, WirelessActivity.class));
            addRow(a, root, "Shizuku 增强", "binder 接收 · 官方授权弹窗 · shell 通道", "打开",
                    go(a, ShizukuActivity.class));
            addRow(a, root, "Shizuku 终端", "权限状态与 Shell 工具", "打开",
                    go(a, ShizukuTerminalActivity.class));
            addRow(a, root, "设置中心", "完整设置与关于信息", "打开", go(a, SettingsActivity.class));
            addRow(a, root, "架构自检", "运行时逐项校验底座、协议、图标体系与信任域", "运行",
                    go(a, com.yuegchat.app.ui.SelfCheckActivity.class));
            addRow(a, root, "架构信息", "Java + XML 骨架 · 协议层 · 稳定身份 · 密钥协商 · 动作信任域", "查看",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showArchitecture(a); }
                    });

            // ---- 通道与权限 ----
            root.addView(UiKit.section(a, "通道与权限"));
            addRow(a, root, "一键启动 Shizuku 服务", "经当前 shell 通道执行 start.sh，无需打开其他 App", "启动",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { startShizuku(a); }
                    });
            addRow(a, root, "已有 root 通道", "默认关闭：避免频繁拉起 su 触发外部管理器重启",
                    ShellHubRootState(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            boolean on = !com.yuegchat.app.wireless.ShellHub.rootEnabled(a);
                            com.yuegchat.app.wireless.ShellHub.setRootEnabled(a, on);
                            UiKit.toast(a, on ? "已开启 root 通道（谨慎使用）" : "已关闭 root 通道");
                            a.recreate();
                        }
                    });
            addRow(a, root, "通道诊断", "Shizuku / 无线调试 ADB / 可选 root 三级状态", "查看",
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showDiagnose(a); }
                    });
            addRow(a, root, "通知权限", "Android 13+ 需要运行时授权", notifyName(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { requestNotify(a); }
                    });
            addRow(a, root, "本地身份", "免注册访客账号", SessionManager.getInstance(a).getAccountId(), null);
            addRow(a, root, "本地数据库", "聊天 / 好友 / 动态均存本机", dbSize(a), null);
            addRow(a, root, "崩溃日志", "上次异常的堆栈记录", crashState(a),
                    new View.OnClickListener() {
                        @Override public void onClick(View v) { showCrashLog(a); }
                    });
            addRow(a, root, "运行状态", "网络后端已关闭，数据不出本机", "离线", null);

            // ---- 关于 ----
            root.addView(UiKit.section(a, "关于"));
            LinearLayout about = UiKit.card(a);
            about.addView(UiKit.text(a, "YUegChat · 本地版", 16, UiKit.TEXT));
            TextView d = UiKit.text(a,
                    "由反编译取回的核心与 UI 源码重建的全新工程。\n"
                  + "聊天、朋友圈、联系人、插件、Shizuku 终端等功能完整保留；\n"
                  + "邮箱注册、验证码、远程后端与域名同步已关闭。\n"
                  + "版本 1.0.15-ui · 通信与二维码修复版", 12, UiKit.TEXT_SUB);
            d.setPadding(0, UiKit.dp(a, 8), 0, 0);
            about.addView(d);
            root.addView(about);
            // 工具箱在 onResume 动态重建，App 的 onActivityCreated 字号钩子覆盖不到
            try { UiKit.applyTextScale(a, root); } catch (Throwable ignored) {}
        } catch (Throwable t) {
            com.yuegchat.app.core.AppLog.e("Toolbox.build", t);
            TextView tv = UiKit.text(a, "工具箱加载失败：" + android.util.Log.getStackTraceString(t),
                    12, UiKit.DANGER);
            tv.setTextIsSelectable(true);
            root.addView(tv);
        }
    }

    /** 带图标的功能卡：贴近图三的卡片视觉 */
    private static void featureCard(Context c, LinearLayout root, String icon, String title,
                                    String sub, String value, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(android.view.Gravity.CENTER_VERTICAL);
        card.setBackground(UiKit.round(UiKit.CARD_2, 16, c));
        int p = UiKit.dp(c, 16);
        card.setPadding(p, UiKit.dp(c, 18), p, UiKit.dp(c, 18));
        TextView ic = UiKit.text(c, icon, 26, UiKit.accentBright(c));
        ic.setGravity(android.view.Gravity.CENTER);
        ic.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(c, 40), -2));
        card.addView(ic);
        LinearLayout mid = new LinearLayout(c);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(UiKit.dp(c, 10), 0, 0, 0);
        TextView t = UiKit.text(c, title, 17, UiKit.accent(c));
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        mid.addView(t);
        TextView s = UiKit.text(c, sub, 12, UiKit.TEXT_MUTED);
        s.setPadding(0, UiKit.dp(c, 4), 0, 0);
        mid.addView(s);
        card.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = UiKit.text(c, "›", 24, UiKit.accent(c));
        card.addView(v);
        if (click != null) card.setOnClickListener(click);
        UiKit.press(card);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiKit.dp(c, 10);
        root.addView(card, lp);
    }

    private static void addRow(Context c, LinearLayout root, String title, String sub, String value,
                               View.OnClickListener click) {
        LinearLayout r = UiKit.iconRow(c, title, sub, value, click);
        UiKit.press(r);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = UiKit.dp(c, 8);
        root.addView(r, lp);
    }

    /** 架构信息：让重构底座可见、可核对 */
    private static void showArchitecture(final Activity a) {
        String msg = "· UI 形态：Java 逻辑 + XML 布局（骨架/卡片/行/顶栏/底栏/弹窗）\n"
              + "· 图标体系：65 个单色矢量图标 + IconStamp 全局标准化（清除 emoji / Unicode 混用）\n"
              + "· 传输层：TransportHub 自动启动通道 + 发件侧统一投递 + 信封去重/ACK/群路由\n"
              + "· 二维码：QRIntent 统一解析与动作执行、可读混合码、PNG 无损保存\n"
              + "· 微信/QQ 式行结构：固定图标槽、统一 chevron、分组标题、九宫格矢量图标\n"
              + "· 协议层：Envelope(YGE1) + DeliveryTracker 去重/可解释失败 + Handshake 密钥协商\n"
              + "· 稳定身份：Identity 按设备确定性派生，卸载重装不换号\n"
              + "· 动作信任域：ActionPolicy 白名单/风险分级/来源校验/审计日志\n"
              + "· 自检页：SelfCheckActivity 运行时逐项校验\n\n"
              + "· 页面基类：BaseActivity（38 页统一沉浸式、主题、返回、刷新与异常兜底）\n"
              + "· 图标系统：Icons · " + com.yuegchat.app.core.Icons.count() + " 个自绘矢量图标，按主题色着色\n"
              + "· 路由层：Router · " + com.yuegchat.app.core.Router.all().size() + " 条统一路由\n"
              + "· 动作分发：Actions · 快捷菜单与工具箱共用动作表\n"
              + "· 数据仓储：DataHub · 好友/消息/群/话题/文件/密钥统一入口\n"
              + "· 刷新总线：RefreshBus · 数据写入后局部增量刷新\n"
              + "· 线程与日志：AppExecutors / AppLog 统一收口\n"
              + "· 设计系统：UiKit · 卡片/行/顶栏/按钮/空状态统一口径";
        new android.app.AlertDialog.Builder(a).setTitle("架构底座 · 1.0.15-ui")
                .setMessage(msg).setPositiveButton("知道了", null).show();
    }

    private static String ShellHubRootState(Activity a) {
        return com.yuegchat.app.wireless.ShellHub.rootEnabled(a) ? "已开启" : "默认关闭";
    }

    /** 插件使用说明：把「安装完怎么用」与通道依赖讲清楚 */
    private static void showPluginGuide(final Activity a) {
        dialog(a, "插件使用说明",
                "① 安装：终端工具箱 → 插件市场 → 点条目上的「安装」，会生成 plugin.json + main.js 并自动启用\n"
              + "② 查看：插件管理页可启用 / 停用 / 卸载 / 导出；带「Shizuku」「ADB」「无线调试」标记的插件"
              + "需要相应 shell 通道，请先到内置无线调试或 Shizuku 增强页获取权限\n"
              + "③ 生效范围：本版插件框架读取 main.js 做入口检查与状态输出，桥接 execShell 会经 "
              + "ShellHub 真执行只读命令；插件本身没有 JS 运行时引擎，不会解释执行脚本逻辑\n"
              + "④ 自定义插件：可用「发布插件」导出 .ycplugin 包，再在插件管理页导入\n"
              + "⑤ 危险命令（重启 / 改写系统状态）一律拦截，不会造成软重启");
    }

    private static View.OnClickListener go(final Activity a, final Class<?> cls) {
        return new View.OnClickListener() {
            @Override public void onClick(View v) { UiKit.go(a, cls); }
        };
    }

    private static String bool(boolean b) { return b ? "已开启" : "已关闭"; }

    private static String notifyName(Activity a) {
        if (Build.VERSION.SDK_INT < 33) return "无需申请";
        try {
            return a.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    == PackageManager.PERMISSION_GRANTED ? "已授权" : "未授权";
        } catch (Throwable t) { return "未知"; }
    }

    private static void requestNotify(final Activity a) {
        if (Build.VERSION.SDK_INT < 33) { UiKit.toast(a, "当前系统无需申请"); return; }
        try {
            if (a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
                a.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1003);
            else UiKit.toast(a, "已授权");
        } catch (Throwable t) { UiKit.toast(a, "申请失败"); }
    }

    private static String dbSize(Context c) {
        try {
            File f = c.getDatabasePath("yuegchat.db");
            if (f != null && f.exists()) return (f.length() / 1024) + " KB";
        } catch (Throwable ignored) {}
        return "首次使用后创建";
    }

    private static String crashState(Context c) {
        return new File(c.getFilesDir(), "yueg_crash.txt").exists() ? "有记录 · 点击查看" : "无记录";
    }

    private static void dialog(Context c, String title, String body,
                               final android.content.DialogInterface.OnClickListener clear) {
        if (c instanceof Activity && ((Activity) c).isFinishing()) return;
        android.widget.ScrollView sv = new android.widget.ScrollView(c);
        sv.setBackgroundColor(UiKit.BG);
        TextView tv = UiKit.text(c, body, 12, UiKit.TEXT_SUB);
        tv.setTextIsSelectable(true);
        tv.setPadding(UiKit.dp(c, 16), UiKit.dp(c, 18), UiKit.dp(c, 16), UiKit.dp(c, 18));
        sv.addView(tv);
        android.app.AlertDialog.Builder b = new AlertDialog.Builder(c).setTitle(title).setView(sv)
                .setPositiveButton("关闭", null);
        if (clear != null) b.setNeutralButton("清空", clear);
        try { b.show(); } catch (Throwable ignored) {}
    }

    private static void dialog(Context c, String title, String body) {
        dialog(c, title, body, null);
    }

    private static void showDiagnose(final Activity a) {
        StringBuilder sb = new StringBuilder();
        try {
            for (String s : ShellHub.diagnose(a)) sb.append(s).append('\n');
        } catch (Throwable t) { sb.append("诊断异常：").append(t); }
        dialog(a, "通道诊断", sb.toString());
    }

    private static void startShizuku(final Activity a) {
        UiKit.toast(a, "正在启动 Shizuku 服务…");
        new Thread(new Runnable() {
            @Override public void run() {
                final String r = ShellHub.startShizuku(a);
                a.runOnUiThread(new Runnable() {
                    @Override public void run() { dialog(a, "启动 Shizuku 服务", r); }
                });
            }
        }, "start-shizuku").start();
    }

    public static void showCrashLog(final Activity a) {
        final File f = new File(a.getFilesDir(), "yueg_crash.txt");
        String s;
        if (!f.exists()) s = "暂无崩溃记录，运行状态良好。";
        else {
            try {
                java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(f));
                StringBuilder sb = new StringBuilder();
                String line; int n = 0;
                while ((line = r.readLine()) != null && n++ < 200) sb.append(line).append('\n');
                r.close(); s = sb.toString();
            } catch (Throwable t) { s = "读取失败：" + t; }
        }
        dialog(a, "崩溃日志", s,
                new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try { if (f.exists()) f.delete(); } catch (Throwable ignored) {}
                        UiKit.toast(a, "崩溃日志已清空");
                    }
                });
    }

    /** 运维脚本库：真正经当前 shell 通道执行，不再只弹「开发中」 */
    private static void showScripts(final Activity a) {
        final String[][] scripts = new String[][]{
                {"设备信息", "getprop ro.product.model; getprop ro.build.version.release; uname -r"},
                {"内核与 KMI", "uname -a; getprop ro.boot.bootloader"},
                {"内存占用", "cat /proc/meminfo | head -8"},
                {"CPU 信息", "cat /proc/cpuinfo | head -12"},
                {"电池状态", "dumpsys battery | head -14"},
                {"SELinux 状态", "getenforce; id"},
                {"已装应用数", "pm list packages | wc -l"},
                {"磁盘占用", "df -h /data /system /sdcard"},
                {"网络接口", "ip addr"},
                {"当前进程", "ps -A | head -20"}
        };
        CharSequence[] names = new CharSequence[scripts.length];
        for (int i = 0; i < scripts.length; i++) names[i] = scripts[i][0];
        new AlertDialog.Builder(a).setTitle("运维脚本库 · 点击执行")
                .setItems(names, new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        final String cmd = scripts[which][1];
                        final String name = scripts[which][0];
                        UiKit.toast(a, "执行中：" + name);
                        new Thread(new Runnable() {
                            @Override public void run() {
                                final String r = ShellHub.exec(a, cmd, 12000);
                                a.runOnUiThread(new Runnable() {
                                    @Override public void run() {
                                        dialog(a, name + " · 输出",
                                                "$ " + cmd + "\n\n" + (r == null || r.trim().isEmpty()
                                                        ? "（无输出：当前可能没有可用 shell 通道，请先到「内置无线调试」或「Shizuku 增强」获取权限）"
                                                        : r));
                                    }
                                });
                            }
                        }, "script-run").start();
                    }
                }).setNegativeButton("取消", null).show();
    }
}

package com.yuegchat.app.plugins;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;

import com.yuegchat.app.activities.BackupRestoreActivity;
import com.yuegchat.app.activities.EditProfileActivity;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.ui.MemberCenterActivity;
import com.yuegchat.app.ui.NetworkActivity;
import com.yuegchat.app.ui.NearbyActivity;
import com.yuegchat.app.ui.QRCenterActivity;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.wireless.ShellHub;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** 插件动作引擎：安装后在聊天 / 我的 / 动态 / 终端等页面点一下就真正生效。 */
public final class PluginActions {

    private PluginActions() {}

    public static class Result {
        public String message = "";   // 展示用结果
        public String insert = "";    // 需要写回输入框的文本
        public String toast = "";     // 短提示
    }

    /** 执行插件动作；input 为当前输入框文字或聊天对象账号，可为空 */
    public static Result run(Activity a, String id, String input) {
        Result r = new Result();
        if (a == null || id == null) { r.message = "插件无效"; return r; }
        // 动作信任域：白名单 + 来源校验 + 风险分级 + 审计日志（远程来源不得触发高权限动作）
        if (!com.yuegchat.app.plugins.ActionPolicy.check(a, id, "plugin")) {
            r.message = "动作被策略拒绝：不在白名单或来源不允许"; return r;
        }
        String acc = SessionManager.getInstance(a).getAccountId();
        String name = ProfileStore.displayName(a, acc);
        String txt = input == null ? "" : input;

        try {
            // ---- 聊天类 ----
            if (id.equals("com.yuegchat.quickreply")) {
                r.insert = "收到，我看到了～"; r.toast = "已插入快捷回复"; return r;
            }
            if (id.equals("com.yuegchat.sticker")) {
                r.insert = "✨🎉😄👍"; r.toast = "已插入表情"; return r;
            }
            if (id.equals("com.yuegchat.mention")) {
                r.insert = "@" + name + " " + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
                r.toast = "已插入提醒"; return r;
            }
            if (id.equals("com.yuegchat.wordcount")) {
                r.message = "当前输入 " + txt.length() + " 字（含空格），"
                        + "去空格 " + txt.replace(" ", "").length() + " 字"; return r;
            }
            if (id.equals("com.yuegchat.chatstats")) {
                r.message = "本机消息总数：" + countRows(a, "SELECT COUNT(*) FROM messages")
                        + " 条\n好友数：" + friendCount(a, acc) + " 人\n动态数：" + momentCount(a); return r;
            }
            if (id.equals("com.yuegchat.chatbackup")) {
                String s = exportChats(a, acc, txt);
                UiKit.copy(a, "聊天记录", s);
                r.message = "已复制最近聊天记录到剪贴板（" + s.length() + " 字）"; return r;
            }

            // ---- 我的 / 装扮 ----
            if (id.equals("com.yuegchat.hello")) {
                r.message = "你好，" + name + "！\n本地时间："
                        + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())
                        + "\n本机账号：" + acc; return r;
            }
            if (id.equals("com.yuegchat.theme")) {
                int cur = UiKit.prefs(a).getInt("accent", 0);
                UiKit.prefs(a).edit().putInt("accent", (cur + 1) % UiKit.ACCENT_COUNT).commit();
                UiKit.applyTheme(a);
                r.toast = "已切换为「" + UiKit.accentName(a) + "」";
                r.message = "主题强调色 → " + UiKit.accentName(a) + "（" + (cur + 1) % UiKit.ACCENT_COUNT + "/" + UiKit.ACCENT_COUNT + "）";
                a.recreate(); return r;
            }
            if (id.equals("com.yuegchat.avatar")) { go(a, EditProfileActivity.class); r.toast = "已打开编辑资料"; return r; }
            if (id.equals("com.yuegchat.member")) { go(a, MemberCenterActivity.class); r.toast = "已打开会员中心"; return r; }
            if (id.equals("com.yuegchat.backup")) { go(a, BackupRestoreActivity.class); r.toast = "已打开备份与还原"; return r; }
            if (id.equals("com.yuegchat.profilecard")) {
                String card = "YUegChat 名片\n昵称：" + name + "\n账号：" + acc
                        + "\n签名：" + ProfileStore.signature(a, acc);
                UiKit.copy(a, "个人名片", card);
                r.message = card; return r;
            }
            if (id.equals("com.yuegchat.privacy")) {
                File f = new File(a.getFilesDir(), "yueg_crash.txt");
                r.message = "隐私自查：\n· 远程后端：已关闭\n· 数据存放：本机 yuegchat.db 与 files/\n"
                        + "· 崩溃日志：" + (f.exists() ? "有记录" : "无记录")
                        + "\n· shell 通道：只读白名单 + 危险命令拦截已启用"; return r;
            }
            if (id.equals("com.yuegchat.notify")) {
                String st = Build.VERSION.SDK_INT < 33 ? "当前系统无需运行时授权"
                        : (a.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED
                            ? "已授权" : "未授权");
                r.message = "通知权限：" + st + "\n通知渠道：YUegChat 消息通知"; return r;
            }

            // ---- 动态 / 社区 ----
            if (id.equals("com.yuegchat.contacts")) {
                r.message = "好友数：" + friendCount(a, acc) + " 人\n"
                        + "（本地免注册版，好友关系存本机 friends 表）"; return r;
            }
            if (id.equals("com.yuegchat.moments")) {
                r.message = "本地动态：" + momentCount(a) + " 条\n点赞记录："
                        + countRows(a, "SELECT COUNT(*) FROM moment_likes") + " 条\n评论："
                        + countRows(a, "SELECT COUNT(*) FROM moment_comments") + " 条"; return r;
            }
            if (id.equals("com.yuegchat.mood")) {
                String s = "📍 " + new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(new Date())
                        + " 心情签到";
                DatabaseHelper.getInstance(a).insertMoment(acc, s, System.currentTimeMillis());
                r.message = "已发布一条本地动态：" + s; return r;
            }
            if (id.equals("com.yuegchat.community")) {
                r.message = "本地社区模块：数据只存本机，远程社区后端已关闭\n"
                        + "可用入口：终端工具箱、联网服务、近场通信、二维码中心"; return r;
            }

            // ---- 二维码 / 联网 ----
            if (id.equals("com.yuegchat.qrcode")) {
                String s = "YUEGCHAT_ADD:" + acc;
                UiKit.copy(a, "加好友码内容", s);
                go(a, QRCenterActivity.class);
                r.message = "已复制加好友码内容：" + s + "\n并打开二维码中心"; return r;
            }
            if (id.equals("com.yuegchat.qrlogin")) {
                String s = "YUEGCHAT:" + acc + ":" + System.currentTimeMillis();
                UiKit.copy(a, "扫码登录码", s);
                go(a, QRCenterActivity.class);
                r.message = "已生成登录票据（本地版不联网验证）：" + s; return r;
            }
            if (id.equals("com.yuegchat.paycode")) {
                String s = "YUEGPAY:" + acc + ":0:收款:" + System.currentTimeMillis();
                UiKit.copy(a, "付款码内容", s);
                go(a, QRCenterActivity.class);
                r.message = "已生成离线收款信息码内容：" + s + "\n（不联网、不结算）"; return r;
            }
            if (id.equals("com.yuegchat.netstatus")) {
                r.message = "联网服务地址：http://" + com.yuegchat.app.net.LocalNetworkServer.localIp()
                        + ":" + com.yuegchat.app.net.LocalNetworkServer.HTTP_PORT + "/\n"
                        + "HTTP 端口 " + com.yuegchat.app.net.LocalNetworkServer.HTTP_PORT
                        + " / TCP 端口 " + com.yuegchat.app.net.LocalNetworkServer.TCP_PORT; return r;
            }
            if (id.equals("com.yuegchat.nearby")) { go(a, NearbyActivity.class); r.toast = "已打开近场通信"; return r; }
            if (id.equals("com.yuegchat.netmsg")) { go(a, NetworkActivity.class); r.toast = "已打开联网服务"; return r; }

            // ---- 终端 / 系统（只读）----
            if (id.equals("com.yuegchat.deviceinfo")) {
                r.message = ShellHub.exec(a, "getprop ro.product.model; getprop ro.build.version.release; uname -r", 8000).trim();
                if (r.message.isEmpty()) r.message = "未取得 shell 通道，请先到 Shizuku 增强 / 内置无线调试授权";
                return r;
            }
            if (id.equals("com.yuegchat.perf")) {
                r.message = ShellHub.exec(a, "cat /proc/meminfo | head -8; df -h /data", 8000).trim();
                if (r.message.isEmpty()) r.message = "未取得 shell 通道"; return r;
            }
            if (id.equals("com.yuegchat.scripts") || id.equals("com.yuegchat.terminal")) {
                r.message = ShellHub.exec(a, "id; getprop ro.product.model", 6000).trim();
                if (r.message.isEmpty()) r.message = "未取得 shell 通道"; return r;
            }
            if (id.equals("com.yuegchat.shizuku")) {
                StringBuilder sb = new StringBuilder();
                for (String s : ShellHub.diagnose(a)) sb.append(s).append('\n');
                r.message = sb.toString(); return r;
            }
            if (id.equals("com.yuegchat.wireless")) { go(a, com.yuegchat.app.ui.WirelessActivity.class); r.toast = "已打开内置无线调试"; return r; }
            if (id.equals("com.yuegchat.shellsafe")) {
                r.message = "只读通道安全策略\n" + com.yuegchat.app.wireless.AdbBridge.safePolicy()
                        + "\n拦截示例：" + ShellHub.reject("reboot"); return r;
            }
            if (id.equals("com.yuegchat.logger")) {
                File f = new File(a.getFilesDir(), "yueg_crash.txt");
                r.message = f.exists() ? "崩溃日志存在（" + f.length() + " 字节），可在工具箱→崩溃日志查看"
                        : "暂无崩溃记录，运行状态良好"; return r;
            }
        } catch (Throwable t) {
            r.message = "插件执行异常：" + t.getClass().getSimpleName();
            return r;
        }
        r.message = "插件「" + id + "」已安装并启用，暂无快捷动作，可在插件管理查看";
        return r;
    }

    private static void go(Activity a, Class<?> cls) {
        try { a.startActivity(new Intent(a, cls)); } catch (Throwable ignored) {}
    }

    private static int countRows(Context c, String sql) {
        Cursor cur = null;
        try {
            cur = DatabaseHelper.getInstance(c).getReadableDatabase().rawQuery(sql, null);
            return cur.moveToFirst() ? cur.getInt(0) : 0;
        } catch (Throwable t) { return 0; }
        finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) {} }
    }

    private static int friendCount(Context c, String acc) {
        Cursor cur = null;
        try {
            cur = DatabaseHelper.getInstance(c).getFriends(acc);
            return cur.getCount();
        } catch (Throwable t) { return 0; }
        finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) {} }
    }

    private static int momentCount(Context c) {
        Cursor cur = null;
        try {
            cur = DatabaseHelper.getInstance(c).getReadableDatabase()
                    .rawQuery("SELECT COUNT(*) FROM moments", null);
            return cur.moveToFirst() ? cur.getInt(0) : 0;
        } catch (Throwable t) { return 0; }
        finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) {} }
    }

    private static String exportChats(Context c, String acc, String peer) {
        StringBuilder sb = new StringBuilder("YUegChat 本地聊天记录\n");
        Cursor cur = null;
        try {
            if (peer != null && !peer.isEmpty()) {
                cur = DatabaseHelper.getInstance(c).getMessages(acc, peer);
                while (cur.moveToNext()) {
                    sb.append(cur.getString(cur.getColumnIndex(DatabaseHelper.COL_SENDER_ID)))
                      .append("：").append(cur.getString(cur.getColumnIndex(DatabaseHelper.COL_CONTENT)))
                      .append('\n');
                }
                sb.append("（与 ").append(peer).append(" 的会话）\n");
            } else {
                cur = DatabaseHelper.getInstance(c).getReadableDatabase()
                        .rawQuery("SELECT sender_id,content FROM messages ORDER BY timestamp DESC LIMIT 20", null);
                while (cur.moveToNext()) sb.append(cur.getString(0)).append("：").append(cur.getString(1)).append('\n');
                sb.append("（最近 20 条）\n");
            }
        } catch (Throwable ignored) {}
        finally { if (cur != null) try { cur.close(); } catch (Throwable ignored) {} }
        return sb.toString();
    }

    /** 按场景筛选已启用插件 */
    public static java.util.List<PluginInfo> enabled(Activity a) {
        java.util.List<PluginInfo> r = new java.util.ArrayList<PluginInfo>();
        try {
            for (PluginInfo p : PluginManager.getInstance(a).loadedPlugins)
                if (p != null && p.enable) r.add(p);
        } catch (Throwable ignored) {}
        return r;
    }
}

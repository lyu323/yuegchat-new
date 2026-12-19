package com.yuegchat.app.plugins;

import android.app.Activity;
import android.content.Context;

import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.core.RefreshBus;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 插件动作信任域：对应对比报告「建议二：插件动作置于单独信任域」。
 * 白名单 + 风险分级 + 二次确认标记 + 来源校验 + 本地审计日志。
 * 远程消息不得直接触发高权限动作；Shizuku/ADB/无线调试类动作与普通聊天动作隔离。
 */
public final class ActionPolicy {
    public static final int SAFE = 0, NORMAL = 1, SENSITIVE = 2;
    private static final Set<String> WHITELIST = new HashSet<String>(Arrays.asList(
            "com.yuegchat.quickreply", "com.yuegchat.sticker", "com.yuegchat.mention",
            "com.yuegchat.wordcount", "com.yuegchat.chatstats", "com.yuegchat.chatbackup",
            "com.yuegchat.hello", "com.yuegchat.theme", "com.yuegchat.avatar",
            "com.yuegchat.member", "com.yuegchat.backup", "com.yuegchat.profilecard",
            "com.yuegchat.privacy", "com.yuegchat.notify", "com.yuegchat.contacts",
            "com.yuegchat.moments", "com.yuegchat.mood", "com.yuegchat.community",
            "com.yuegchat.qrcode", "com.yuegchat.qrlogin", "com.yuegchat.paycode",
            "com.yuegchat.netstatus", "com.yuegchat.nearby", "com.yuegchat.netmsg",
            "com.yuegchat.terminal", "com.yuegchat.scripts", "com.yuegchat.deviceinfo",
            "com.yuegchat.perf", "com.yuegchat.shizuku", "com.yuegchat.logger",
            "com.yuegchat.wireless", "com.yuegchat.shellsafe"
    ));
    private static final Set<String> SENSITIVE_IDS = new HashSet<String>(Arrays.asList(
            "com.yuegchat.terminal", "com.yuegchat.scripts", "com.yuegchat.shizuku",
            "com.yuegchat.wireless", "com.yuegchat.shellsafe", "com.yuegchat.deviceinfo"
    ));

    private ActionPolicy() {}

    public static boolean allowed(String id) { return id != null && WHITELIST.contains(id); }

    /** 来源：local=用户在界面点击；remote=收到的消息/网络输入；plugin=插件自调 */
    public static boolean sourceAllowed(String source, String id) {
        if (!"local".equals(source) && risk(id) == SENSITIVE) return false;
        return "local".equals(source) || "plugin".equals(source);
    }

    public static int risk(String id) {
        if (SENSITIVE_IDS.contains(id) || PluginChannels.needsShell(id)) return SENSITIVE;
        if (id != null && (id.contains("backup") || id.contains("chatbackup")
                || id.contains("privacy") || id.contains("netmsg"))) return NORMAL;
        return SAFE;
    }

    public static String riskName(String id) {
        switch (risk(id)) { case SENSITIVE: return "高（需二次确认）"; case NORMAL: return "中"; default: return "低"; }
    }

    public static boolean needsConfirm(String id) { return risk(id) == SENSITIVE; }

    /** 统一策略入口：返回是否放行，同时写审计日志 */
    public static boolean check(Context c, String id, String source) {
        boolean ok = allowed(id) && sourceAllowed(source, id);
        audit(c, id, source, ok ? "允许" : "拒绝");
        return ok;
    }

    public static void audit(Context c, String id, String source, String result) {
        try {
            File f = new File(c.getFilesDir(), "action_audit.log");
            String line = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date())
                    + " | " + source + " | " + id + " | 风险=" + riskName(id) + " | " + result + "\n";
            FileOutputStream out = new FileOutputStream(f, true);
            out.write(line.getBytes("UTF-8")); out.flush(); out.close();
        } catch (Throwable t) { AppLog.e("ActionPolicy.audit", t); }
    }

    public static String auditPath(Context c) { return new File(c.getFilesDir(), "action_audit.log").getAbsolutePath(); }

    public static int whitelistSize() { return WHITELIST.size(); }
}

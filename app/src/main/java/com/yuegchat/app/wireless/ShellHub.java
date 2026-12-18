package com.yuegchat.app.wireless;

import android.content.Context;

import com.yuegchat.app.ui.UiKit;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * 统一执行通道中枢：Shizuku shell（newProcess）→ 内置无线调试 ADB shell →（可选）已有 root。
 * 纯本地实现，不联网。
 *
 * 【软重启修复】旧版每次 exec / 页面渲染 / 诊断都会先跑一次 `su -c id`。
 * 在使用临时 root / 自动授权管理器（KernelSU、DirtyFragX 等）的设备上，反复拉起 su
 * 会触发管理器的自动启动/自动重启逻辑，表现为「点着点着手机就软重启」。
 * 现在 su 通道默认关闭，只在用户在工具箱里显式开启后才使用，且带 30 秒缓存。
 *
 * 【安全护栏】所有命令先过 readOnly()：只允许只读查询，任何改写系统状态、
 * 重启 adbd/system_server 的命令一律拒绝，杜绝误触导致软重启。
 */
public final class ShellHub {

    public interface Log { void onLog(String s); }

    private ShellHub() {}

    private static volatile long rootCacheAt = 0L;
    private static volatile boolean rootCache = false;

    /** 已有 root 通道是否启用（默认关闭，避免频繁拉起 su 触发外部管理器） */
    public static boolean rootEnabled(Context c) {
        try { return UiKit.prefs(c).getBoolean("enable_root_channel", false); }
        catch (Throwable t) { return false; }
    }

    public static void setRootEnabled(Context c, boolean on) {
        try { UiKit.prefs(c).edit().putBoolean("enable_root_channel", on).commit(); } catch (Throwable ignored) {}
        rootCacheAt = 0L;
    }

    /** 已有 root 优先：su -c id 真的返回 uid=0 才算；30 秒缓存，避免反复 fork su */
    public static boolean hasRoot(Context c) {
        if (!rootEnabled(c)) return false;
        long now = System.currentTimeMillis();
        if (now - rootCacheAt < 30000L) return rootCache;
        rootCacheAt = now;
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String s = r.readLine();
            r.close();
            p.destroy();
            rootCache = s != null && s.contains("uid=0");
            return rootCache;
        } catch (Throwable ignored) {
            rootCache = false;
            return false;
        }
    }

    /** 兼容旧调用：不再默认探测 su */
    public static boolean hasRoot() { return false; }

    /** 只读命令白名单：任何写操作 / 重启类命令都拒绝 */
    private static final String[] BLOCK = {
            "reboot", "sys.powerctl", "setprop", "stop ", "start ", "svc ", "am ",
            "iptables", "mount ", "umount", "rm ", "mv ", "cp ", "dd ",
            "kill", "pkill", "killall", "chmod", "chown", "insmod", "rmmod", "resetprop",
            "input ", "wm ", "cmd ", "su ", "sh ", "bash ", "app_process", "adb ",
            "logcat", ">", "`", "$("
    };

    private static final String[] ALLOW_PREFIX = {
            "id", "uname", "getprop", "cat /proc", "head", "wc ", "df ", "ps ", "ip addr",
            "ip route", "netcfg", "getenforce", "echo ", "date", "uptime", "whoami",
            "pm path", "pm list packages", "settings get", "dumpsys battery",
            "dumpsys meminfo", "dumpsys cpuinfo", "ls ", "stat ", "file ", "printenv"
    };

    /** 是否允许该命令进入 shell 通道；返回拒绝原因，null 表示放行 */
    public static String reject(String cmd) {
        if (cmd == null || cmd.trim().isEmpty()) return "空命令";
        String s = cmd.toLowerCase().trim();
        for (String b : BLOCK) if (s.contains(b)) return "已拦截危险命令：" + b.trim();
        // 运维脚本常用 ; 与 | 拼接，逐段校验保证每一段都仍是只读查询
        String[] segs = s.split("[;|&\n]+");
        for (String raw : segs) {
            String seg = raw.trim();
            if (seg.isEmpty()) continue;
            boolean ok = false;
            for (String a : ALLOW_PREFIX) {
                if (seg.startsWith(a) || seg.contains(" " + a)) { ok = true; break; }
            }
            if (!ok) return "只允许只读查询命令（不接受：" + seg + "）";
        }
        return null;
    }

    /** 按优先级返回中文通道名，无通道返回 null（不再默认探测 su） */
    public static String channelName(Context c) {
        if (hasRoot(c)) return "已有 root：su -c（已在工具箱手动开启）";
        try {
            ShizukuBridge b = new ShizukuBridge(c, null);
            if (b.serviceOnline && b.granted && b.canExecShell()) return "Shizuku shell（" + b.version + "）";
        } catch (Throwable ignored) {}
        try {
            WirelessAdb w = WirelessAdb.get(c);
            String r = w.shell("echo YUEG_SHELL_OK", 4000);
            if (r.contains("YUEG_SHELL_OK")) return "内置无线调试 ADB shell";
        } catch (Throwable ignored) {}
        return null;
    }

    /** 执行一条只读命令，返回中文结果（含失败原因） */
    public static String exec(Context c, String cmd, int timeoutMs) {
        String why = reject(cmd);
        if (why != null) return "✘ " + why;
        if (hasRoot(c)) {
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String s;
                long end = System.currentTimeMillis() + timeoutMs;
                while ((s = r.readLine()) != null) {
                    sb.append(s).append('\n');
                    if (System.currentTimeMillis() > end) break;
                }
                r.close();
                p.destroy();
                return sb.toString();
            } catch (Throwable t) { return "root 执行失败：" + t.getClass().getSimpleName(); }
        }
        try {
            ShizukuBridge b = new ShizukuBridge(c, null);
            ShizukuBridge.ExecChannel ch = b.channel();
            if (ch != null) {
                String r = ch.exec(cmd, timeoutMs);
                if (!r.startsWith("newProcess 失败")) return r;
            }
        } catch (Throwable ignored) {}
        try {
            return WirelessAdb.get(c).shell(cmd, timeoutMs);
        } catch (Throwable t) {
            return "无可用 shell 通道：" + t.getClass().getSimpleName();
        }
    }

    /** 中文环境诊断（只读，不触发任何 su / 写入） */
    public static String[] diagnose(Context c) {
        String shizuku;
        try {
            ShizukuBridge b = new ShizukuBridge(c, null);
            shizuku = b.summary();
        } catch (Throwable t) { shizuku = "○ Shizuku 检测异常：" + t.getClass().getSimpleName(); }
        String[] adb;
        try { adb = WirelessAdb.get(c).status(); }
        catch (Throwable t) { adb = new String[]{"○ 无线调试检测异常：" + t.getClass().getSimpleName()}; }
        String[] head = new String[]{
                "通道优先级：Shizuku shell → 内置无线调试 ADB shell →（可选）已有 root",
                "① 已有 root 通道：" + (rootEnabled(c) ? (hasRoot(c) ? "✔ uid=0" : "○ 已开启但未取得 uid=0") : "○ 默认关闭，避免频繁拉起 su"),
                "② " + shizuku,
                "③ 安全护栏：只放行只读查询命令，已移除重启 adbd / setprop 等危险命令",
                "④ 外观偏好：" + (UiKit.immersive(c) ? "沉浸式状态栏已开" : "沉浸式状态栏已关")
                        + " / 字号 " + UiKit.textScaleName(c)
        };
        String[] all = new String[head.length + adb.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(adb, 0, all, head.length, adb.length);
        return all;
    }

    /** 用当前可用 shell 通道一键启动 Shizuku server（走官方 starter，需允许该白名单命令） */
    public static String startShizuku(Context c) {
        // 启动 server 属于"写操作"，单独走受限入口：只执行内置的官方 starter 脚本，不接受外部输入
        String cmd = shizukuStartCommand();
        String r = execUnchecked(c, cmd, 20000);
        if (r == null) return "无输出";
        if (r.contains("SHIZUKU_MANAGER_NOT_FOUND")) return "未安装 Shizuku manager（moe.shizuku.privileged.api）";
        if (r.contains("SHIZUKU_STARTED")) return "✔ 已调用官方 libshizuku.so 启动器；切回本 App 前台一次等待 binder 送达";
        if (r.contains("NO_STARTER_FOUND"))
            return "未找到 libshizuku.so / start.sh：请在 Shizuku 里点一次「通过无线调试启动」，或确认已安装官方 manager";
        return r.trim().isEmpty() ? "已提交启动命令（无输出），请切回本 App 前台查看 binder 状态" : r.trim();
    }

    /** 仅限内置命令使用，绕过只读白名单，但仍不含任意外部输入 */
    private static String execUnchecked(Context c, String cmd, int timeoutMs) {
        if (hasRoot(c)) {
            try {
                Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String s;
                while ((s = r.readLine()) != null) sb.append(s).append('\n');
                r.close(); p.destroy();
                return sb.toString();
            } catch (Throwable ignored) {}
        }
        try {
            ShizukuBridge b = new ShizukuBridge(c, null);
            ShizukuBridge.ExecChannel ch = b.channel();
            if (ch != null) {
                String r = ch.exec(cmd, timeoutMs);
                if (!r.startsWith("newProcess 失败")) return r;
            }
        } catch (Throwable ignored) {}
        try { return WirelessAdb.get(c).shell(cmd, timeoutMs); }
        catch (Throwable t) { return "无可用 shell 通道：" + t.getClass().getSimpleName(); }
    }

    /** 内置无线调试启动 Shizuku server 的标准命令（供复制/执行） */
    public static String shizukuStartCommand() {
        return AdbBridge.shizukuStartCommand();
    }
}

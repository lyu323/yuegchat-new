package com.yuegchat.app.wireless;

import android.content.Context;

import com.yuegchat.app.ui.UiKit;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * 统一执行通道中枢：已有 root → Shizuku shell（newProcess）→ 内置无线调试 ADB shell。
 * 三通道互不依赖，任何一条可用即可在 App 内执行 shell 命令。纯本地实现，不联网。
 */
public final class ShellHub {

    public interface Log { void onLog(String s); }

    private ShellHub() {}

    /** 已有 root 优先：su -c id 真的返回 uid=0 才算 */
    public static boolean hasRoot() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String s = r.readLine();
            r.close();
            p.destroy();
            return s != null && s.contains("uid=0");
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 按优先级返回中文通道名，无通道返回 null */
    public static String channelName(Context c) {
        if (hasRoot()) return "已有 root：su -c";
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

    /** 执行一条命令，返回中文结果（含失败原因） */
    public static String exec(Context c, String cmd, int timeoutMs) {
        if (hasRoot()) {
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

    /** 中文环境诊断，供设置中心 / 无线调试页展示 */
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
                "通道优先级：已有 root → Shizuku shell → 内置无线调试 ADB shell",
                "① 已有 root：" + (hasRoot() ? "✔ uid=0" : "○ 无"),
                "② " + shizuku,
                "③ 外观偏好：" + (UiKit.immersive(c) ? "沉浸式状态栏已开" : "沉浸式状态栏已关")
                        + " / 字号 " + UiKit.textScaleName(c)
        };
        String[] all = new String[head.length + adb.length];
        System.arraycopy(head, 0, all, 0, head.length);
        System.arraycopy(adb, 0, all, head.length, adb.length);
        return all;
    }

    /** 内置无线调试启动 Shizuku server 的标准命令（供复制/执行） */
    public static String shizukuStartCommand() {
        return AdbBridge.shizukuStartCommand();
    }
}

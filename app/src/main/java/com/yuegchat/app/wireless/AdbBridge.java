package com.yuegchat.app.wireless;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.provider.Settings;

import java.io.File;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Enumeration;
import java.util.List;

/** 内置无线调试 / ADB 权限获取（v5.0 新增）。全部经已有 shell 通道执行，不安装任何应用。 */
public class AdbBridge {

    public interface Log { void onLog(String s); }

    private final Context ctx;
    private final Log log;
    private ShizukuBridge.ExecChannel ch;

    public AdbBridge(Context c, Log l) { ctx = c; log = l; }

    private void say(String s) { if (log != null) try { log.onLog(s); } catch (Throwable ignored) {} }

    public void setChannel(ShizukuBridge.ExecChannel c) { ch = c; }

    public boolean hasShell() { return ch != null; }

    /** 逐项检测 ADB 相关状态 */
    public String[] status() {
        String[] out = new String[6];
        out[0] = "adb_enabled=" + (ch == null ? "需shell" : get("settings get global adb_enabled"));
        out[1] = "adb.tcp.port=" + (ch == null ? "需shell" : get("getprop service.adb.tcp.port"));
        out[2] = "adb.tls=" + (ch == null ? "需shell" : get("getprop persist.adb.tls_server.enable"));
        out[3] = "usb.config=" + (ch == null ? "需shell" : get("getprop sys.usb.config"));
        out[4] = "kptr_restrict=" + (ch == null ? "需shell" : get("cat /proc/sys/kernel/kptr_restrict"));
        out[5] = "本机IP=" + localIp();
        return out;
    }

    private String get(String cmd) {
        String s = ch.exec(cmd, 6000).trim();
        return s.isEmpty() ? "(空)" : s.replace('\n', ' ');
    }

    public static String localIp() {
        try {
            for (Enumeration<NetworkInterface> e = NetworkInterface.getNetworkInterfaces(); e.hasMoreElements();) {
                NetworkInterface n = e.nextElement();
                for (Enumeration<InetAddress> a = n.getInetAddresses(); a.hasMoreElements();) {
                    InetAddress i = a.nextElement();
                    if (!i.isLoopbackAddress() && i instanceof Inet4Address) return i.getHostAddress();
                }
            }
        } catch (Throwable ignored) {}
        return "未知";
    }

    /**
     * 安全策略说明：
     * 旧版此处的 enableAdbTcp()/disableAdbTcp() 会经 shell 连发
     * `setprop sys.usb.config adb` + `stop adbd` + `start adbd` + `settings put global adb_wifi_enabled 1`。
     * 这些命令会触发 init 的 USB gadget 重配置与 adbd 重启，在部分 OEM ROM 上会让
     * system_server 跟着重启（即用户遇到的「点着点着就软重启」）。
     * 官方 Shizuku 文档也明确：不要在配对未确认前反复重启 mDNS / 重造 TLS 连接、
     * 不要自行改写系统全局配置。因此整段危险命令已删除，改由系统无线调试页操作。
     */
    public static String safePolicy() {
        return "本版已移除所有改写系统状态、重启 adbd、切换 USB 配置的命令；"
             + "shell 通道只允许只读查询命令。开启无线调试请到「开发者选项 → 无线调试」。";
    }

    // ---- 系统页面跳转 ----
    public void openDeveloperSettings() {
        try {
            Intent i = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Throwable t) {
            try { ctx.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (Throwable ignored) {}
        }
    }

    public void openWirelessDebug() {
        // Android 11+ 无线调试子页（部分 ROM 支持该 action，失败则回落开发者选项）
        String[] acts = {
                "android.settings.ADB_WIFI_SETTINGS",
                "com.android.settings.action.ADB_WIFI_SETTINGS",
                Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        };
        for (String a : acts) {
            try {
                Intent i = new Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
                return;
            } catch (Throwable ignored) {}
        }
    }

    public static String pairCommand(String ip, String port, String code) {
        return "adb pair " + ip + ":" + port + (code.isEmpty() ? "" : " " + code);
    }
    public static String connectCommand(String ip, int port) { return "adb connect " + ip + ":" + port; }
    /**
     * 启动 Shizuku server：按官方现行机制（v13+）调用 manager 内的
     * nativeLibraryDir/libshizuku.so starter，旧版 start.sh 仅作兜底。
     * 详见 shizuku.rikka.app/guide/setup 与 RikkaApps/Shizuku Starter.kt。
     */
    public static String shizukuStartCommand() {
        return "PKG=moe.shizuku.privileged.api; "
             + "APK=$(pm path $PKG | head -1 | sed 's/^package://'); "
             + "if [ -z \"$APK\" ]; then echo SHIZUKU_MANAGER_NOT_FOUND; exit 0; fi; "
             + "DIR=${APK%/base.apk}/lib/$(getprop ro.product.cpu.abi | cut -d, -f1); "
             + "if [ -f \"$DIR/libshizuku.so\" ]; then "
             + "  \"$DIR/libshizuku.so\" && echo SHIZUKU_STARTED; exit 0; fi; "
             + "for f in /storage/emulated/0/Android/data/$PKG/start.sh "
             + "/data/user_de/0/$PKG/start.sh /data/local/tmp/shizuku/start.sh; do "
             + "  if [ -f \"$f\" ]; then sh \"$f\" && echo SHIZUKU_STARTED; exit 0; fi; done; "
             + "echo NO_STARTER_FOUND";
    }

    /**
     * 由内核串推 KMI（与 DirtyFragX 的 8 个 prebuilt .ko 命名对齐）。
     * 例：5.10.246-gki + Android 16 → android12-5.10（截图日志 "Using KMI: android12-5.10"）
     */
    public static String kmiOf(String uname, String androidRelease) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(\\d+)\\.(\\d+)\\.(\\d+)").matcher(uname);
        int a = 6, b = 1;
        if (m.find()) { a = Integer.parseInt(m.group(1)); b = Integer.parseInt(m.group(2)); }
        String kv = a + "." + b;
        // KMI 由内核大版本决定，与 Android 版本无关（GKI 冻结）
        if (kv.equals("5.10")) return "android12-5.10";
        if (kv.equals("5.15")) return "android13-5.15";
        if (kv.equals("6.1"))  return "android14-6.1";
        if (kv.equals("6.6"))  return "android15-6.6";
        if (kv.equals("6.12")) return "android16-6.12";
        if (kv.equals("6.18")) return "android17-6.18";
        return "android12-5.10";
    }

    /** 系统里是否存在可用的 adb 可执行文件（部分工程机/开发机自带） */
    public String localAdbBinary() {
        String[] paths = {"/system/bin/adb", "/system/xbin/adb", "/vendor/bin/adb",
                "/apex/com.android.adbd/bin/adb", ctx.getFilesDir() + "/adb"};
        for (String p : paths) {
            File f = new File(p);
            if (f.exists() && f.canExecute()) return p;
        }
        return null;
    }

}

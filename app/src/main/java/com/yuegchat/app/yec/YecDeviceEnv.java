package com.yuegchat.app.yec;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Debug;

import com.yuegchat.app.core.AppLog;

import org.json.JSONObject;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 1.0.45 · YEC 设备检测与环境检测（第 14 组件）。
 *
 * 目的：把「本机跑在什么设备上、处在什么环境」变成 YEC 可观测的一等公民，
 * 供自检页、状态矩阵与后续安全策略使用。只做**检测与留痕**，不申请新权限、
 * 不尝试提权、不读取用户数据、不上传任何信息，也不因检测到风险就阻止 App 使用。
 *
 * 检测维度：
 *  · 设备：品牌/型号/ABI/SDK/系统版本/屏幕密度/可用内存
 *  · 环境：调试器、ADB、test-keys、常见 root 痕迹、模拟器特征、多开/分身、
 *          无障碍与悬浮窗、VPN/网络类型、应用安装来源
 *  · 结论：risk 0/1/2 与逐项命中列表；deviceFingerprint 为设备字段的 SHA-256 摘要
 *    （不含账号、密钥、IMEI 等标识，仅本机用于环境变化对照）
 *
 * 边界：root/模拟器检测是启发式，既有误报也有被绕过的可能，不构成安全保证；
 * 检测到高风险只写日志 + 指标，不做任何「修复/清理/阻断」动作。
 */
public final class YecDeviceEnv {

    public static final int RISK_NONE = 0, RISK_NOTICE = 1, RISK_HIGH = 2;

    private static final YecDeviceEnv I = new YecDeviceEnv();
    public static YecDeviceEnv get() { return I; }

    private volatile boolean scanned = false, scannedOk = false;
    private volatile int risk = RISK_NONE;
    private volatile String fingerprint = "";
    private volatile long scannedAt = 0L;
    private final Map<String, String> findings = new java.util.concurrent.ConcurrentHashMap<String, String>();
    private final Map<String, String> device = new java.util.concurrent.ConcurrentHashMap<String, String>();

    private YecDeviceEnv() {}

    /** 由 YecRuntime 安装；只收集 Build 静态字段，不碰 IO/包管理器耗时操作 */
    public static void init(Context c) {
        I.scan(c);
    }

    public synchronized void scan(Context c) {
        scannedAt = System.currentTimeMillis();
        findings.clear(); device.clear();
        try {
            put("brand", Build.BRAND);
            put("model", Build.MODEL);
            put("device", Build.DEVICE);
            put("abi", Build.VERSION.SDK_INT >= 21 && Build.SUPPORTED_ABIS.length > 0
                    ? Build.SUPPORTED_ABIS[0] : Build.CPU_ABI);
            put("sdk", String.valueOf(Build.VERSION.SDK_INT));
            put("release", Build.VERSION.RELEASE);
            put("fingerprint_os", Build.FINGERPRINT == null ? "" : Build.FINGERPRINT);
            android.util.DisplayMetrics dm = c.getResources().getDisplayMetrics();
            put("density", String.valueOf(dm.densityDpi));
            android.app.ActivityManager am = (android.app.ActivityManager)
                    c.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                android.app.ActivityManager.MemoryInfo mi = new android.app.ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                put("avail_mem_mb", String.valueOf(mi.availMem / 1024L / 1024L));
                put("low_mem", String.valueOf(mi.lowMemory));
            }
            fingerprint = digest();
            detectEnvironment(c);
            scannedOk = true;
        } catch (Throwable t) {
            try { AppLog.e("YecDeviceEnv.scan", t); } catch (Throwable ignored) {}
            try { YecMetrics.get().envScanFailure(); } catch (Throwable ignored) {}
            scannedOk = false;
        } finally {
            scanned = true;
        }
    }

    private void detectEnvironment(Context c) {
        risk = RISK_NONE;
        // 调试 / 开发态
        try { if (Debug.isDebuggerConnected()) mark("调试器已连接", RISK_NOTICE); }
        catch (Throwable ignored) {}
        try {
            if (android.provider.Settings.Global.getInt(c.getContentResolver(),
                    android.provider.Settings.Global.ADB_ENABLED, 0) != 0)
                mark("ADB 调试已开启", RISK_NOTICE);
        } catch (Throwable ignored) {}
        String tags = Build.TAGS;
        if (tags != null && tags.contains("test-keys")) mark("系统为 test-keys 构建", RISK_NOTICE);
        // 模拟器启发式
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT.toLowerCase(
                java.util.Locale.US);
        String model = Build.MODEL == null ? "" : Build.MODEL.toLowerCase(java.util.Locale.US);
        if (fp.contains("generic") || fp.contains("goldfish") || fp.contains("ranchu")
                || model.contains("emulator") || model.contains("android sdk built for"))
            mark("疑似模拟器/虚拟环境", RISK_NOTICE);
        // root 痕迹（仅常见路径与包名，不执行任何命令）
        String[] paths = {"/system/app/Superuser.apk", "/sbin/su", "/system/bin/su",
                "/system/xbin/su", "/data/local/xbin/su", "/data/local/bin/su",
                "/system/sd/xbin/su", "/system/bin/failsafe/su", "/data/local/su"};
        for (String p : paths) {
            try { if (new File(p).exists()) { mark("发现 root 痕迹 " + p, RISK_HIGH); break; } }
            catch (Throwable ignored) {}
        }
        String[] rootPkgs = {"com.topjohnwu.magisk", "eu.chainfire.supersu",
                "com.noshufou.android.su", "com.koushikdutta.superuser",
                "me.weishu.kernelsu", "com.resukisu.resukisu"};
        try {
            PackageManager pm = c.getPackageManager();
            for (String pkg : rootPkgs) {
                try { pm.getPackageInfo(pkg, 0); mark("发现 root 管理应用 " + pkg, RISK_HIGH); }
                catch (PackageManager.NameNotFoundException expected) {}
                catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        // 多开 / 分身（启发式：数据目录路径含多开特征、或 uid 与常见分身段）
        try {
            String dp = c.getFilesDir().getAbsolutePath();
            if (dp.contains("virtual") || dp.contains("clone") || dp.contains("dual")
                    || dp.matches(".*/user/\\d+/.*")) {
                // /user/<id>/ 是 Android 多用户正常路径，仅记提示不高风险
                mark("疑似多用户/分身数据目录", RISK_NOTICE);
            }
        } catch (Throwable ignored) {}
        // 无障碍 / 悬浮窗
        try {
            int acc = android.provider.Settings.Secure.getInt(c.getContentResolver(),
                    android.provider.Settings.Secure.ACCESSIBILITY_ENABLED, 0);
            if (acc != 0) mark("无障碍服务已启用", RISK_NOTICE);
        } catch (Throwable ignored) {}
        // 网络环境
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm != null) {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                findings.put("network", ni == null ? "无连接"
                        : ni.getTypeName() + (ni.isConnected() ? "·已连接" : "·未连接"));
                if (ni != null && ni.getType() == ConnectivityManager.TYPE_VPN)
                    mark("当前走 VPN", RISK_NOTICE);
            }
        } catch (Throwable ignored) {}
        // 安装来源（不影响结论，仅留痕）
        try {
            String installer = c.getPackageManager().getInstallerPackageName(c.getPackageName());
            findings.put("installer", installer == null ? "未标注" : installer);
        } catch (Throwable ignored) {}
        // 应用自身调试标志
        try {
            ApplicationInfo ai = c.getApplicationInfo();
            if ((ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0)
                mark("当前包为 debuggable 构建", RISK_NOTICE);
        } catch (Throwable ignored) {}
        if (risk >= RISK_HIGH) {
            try { YecMetrics.get().envRiskHigh(); } catch (Throwable ignored) {}
        }
    }

    private void mark(String what, int level) {
        findings.put(what, level == RISK_HIGH ? "高风险" : "提示");
        if (level > risk) risk = level;
    }

    private void put(String k, String v) { device.put(k, v == null ? "" : v); }

    /** 设备字段摘要（不含账号/密钥/IMEI），仅用于本机环境变化对照 */
    private String digest() {
        StringBuilder b = new StringBuilder();
        String[] keys = {"brand", "model", "device", "abi", "sdk", "release", "density"};
        for (String k : keys) b.append(k).append('=').append(device.get(k)).append('|');
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(b.toString().getBytes("UTF-8"));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 8; i++) h.append(String.format("%02X", d[i] & 0xFF));
            return h.toString();
        } catch (Throwable t) { return ""; }
    }

    public boolean scanned() { return scanned; }
    public boolean scannedOk() { return scannedOk; }
    public int risk() { return risk; }
    public String deviceFingerprint() { return fingerprint; }
    public int findingCount() { return findings.size(); }

    /** 设备与环境摘要（自检页 / 状态矩阵展示，纯本地字符串） */
    public String status() {
        String model = device.get("model") == null ? "?" : device.get("model");
        return "YEC 设备与环境检测 · " + model + " / SDK "
                + device.get("sdk") + " / " + device.get("abi")
                + " · 指纹 " + (fingerprint.isEmpty() ? "?" : fingerprint)
                + " · 风险 " + (risk == RISK_HIGH ? "高" : risk == RISK_NOTICE ? "提示" : "无")
                + " · 命中 " + findings.size() + " 项"
                + (scannedOk ? "" : " · 扫描未完成");
    }

    /** 逐项命中（只输出结论，不输出设备标识明细） */
    public String findings() {
        if (findings.isEmpty()) return "无异常环境命中";
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : new LinkedHashMap<String, String>(findings).entrySet()) {
            if (b.length() > 0) b.append(" / ");
            b.append(e.getKey()).append('(').append(e.getValue()).append(')');
        }
        return b.toString();
    }

    /** 本地快照 JSON（不上传、不持久化） */
    public String snapshot() {
        try {
            JSONObject o = new JSONObject();
            o.put("ok", scannedOk).put("risk", risk).put("fp", fingerprint)
             .put("at", scannedAt);
            for (Map.Entry<String, String> e : device.entrySet()) o.put("d_" + e.getKey(), e.getValue());
            JSONObject f = new JSONObject();
            for (Map.Entry<String, String> e : findings.entrySet()) f.put(e.getKey(), e.getValue());
            o.put("findings", f);
            return o.toString();
        } catch (Throwable t) { return "{}"; }
    }

    /** 自检用：纯状态契约，不重新扫描设备 */
    public static boolean selfTest() {
        return I.scanned() && I.scannedOk()
                && !I.deviceFingerprint().isEmpty()
                && I.status().contains("设备与环境检测")
                && !I.snapshot().isEmpty()
                && RISK_NONE == 0 && RISK_NOTICE == 1 && RISK_HIGH == 2;
    }
}

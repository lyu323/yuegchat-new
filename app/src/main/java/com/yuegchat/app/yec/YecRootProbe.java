package com.yuegchat.app.yec;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 1.0.55 · 深度 root 探测（YEC 检测系统 / YU盾 环境结论共同数据源）。
 *
 * 真机现象：iQOO Neo8 上 KernelSU「工作中[越狱模式]」（LKM 加载，管理器版本 32767-7），
 * YU盾 却显示「等级 安全 · 风险分 5/100」，只命中"分身目录/无障碍/WIFI"。
 * 根因有三，本组件逐一补上：
 *
 *  1) **包可见性**：targetSdk 30 在 Android 11+ 默认过滤其它应用，
 *     getInstalledPackages(0) 看不到 root 管理器 → Manifest 加 QUERY_ALL_PACKAGES + queries
 *  2) **LKM 不注入用户进程**：/proc/self/maps、/data/adb/* 对 untrusted_app 不可读，
 *     旧版被动痕迹全部失效 → 改查内核/系统全局只读信息（kallsyms、/sys/module、
 *     /proc/modules、/proc/cmdline、/proc/bootconfig、build.prop、SELinux enforce）
 *  3) **只在主线程读 Build 静态字段**：探测放到后台线程，结果缓存供 UI/报告读取
 *
 * 全程不执行 su、不提权、不加载模块、不调用隐藏 API；只读系统公开文件与
 * PackageManager 查询。检测是启发式的：可能被更强的隐藏绕过，也可能误报，
 * 但命中强信号即给「高危环境 root」而非"安全"。
 */
public final class YecRootProbe {

    public static final class Result {
        public final boolean rooted;
        public final int score;
        public final List<String> evidence = new ArrayList<String>();
        public final long at;
        Result(boolean r, int s, List<String> e, long t) {
            rooted = r; score = s; evidence.addAll(e); at = t;
        }
        public String detail() {
            StringBuilder b = new StringBuilder();
            for (String s : evidence) {
                if (b.length() > 0) b.append(" / ");
                b.append(s);
            }
            return b.toString();
        }
    }

    private static final YecRootProbe I = new YecRootProbe();
    public static YecRootProbe get() { return I; }

    private volatile Result last = new Result(false, 0, new ArrayList<String>(), 0L);
    private volatile boolean started = false;

    private YecRootProbe() {}

    /** 由 YecRuntime 安装：只触发后台线程，绝不在 Application 主线程做 IO */
    public static synchronized void init(Context c) {
        if (c == null || I.started) return;
        I.started = true;
        final Context app = c.getApplicationContext();
        try {
            com.yuegchat.app.core.AppExecutors.io(new Runnable() {
                @Override public void run() {
                    try { I.probe(app); } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable ignored) {}
    }

    /** 重新探测（YU盾 手动刷新 / 会话页回前台时用，后台线程） */
    public static void rescan(Context c) {
        if (c == null) return;
        final Context app = c.getApplicationContext();
        try {
            com.yuegchat.app.core.AppExecutors.io(new Runnable() {
                @Override public void run() { try { I.probe(app); } catch (Throwable ignored) {} }
            });
        } catch (Throwable ignored) {}
    }

    public static Result result() { return I.last; }

    private synchronized Result probe(Context c) {
        List<String> ev = new ArrayList<String>();
        int score = 0;
        // ① 包可见性恢复后的 root 管理器 / 配套工具（QUERY_ALL_PACKAGES）
        try {
            PackageManager pm = c.getPackageManager();
            List<PackageInfo> ps = pm.getInstalledPackages(0);
            String[] keys = {"kernelsu", "ksunext", "ksu", "sukisu", "resukisu",
                    "magisk", "apatch", "supicker", "superuser", "supersu",
                    "zygisk", "lsposed", "shamiko", "riru", "suhide", "df.root"};
            int hits = 0;
            for (PackageInfo pi : ps) {
                String n = pi.packageName == null ? "" : pi.packageName.toLowerCase(Locale.US);
                for (String k : keys) {
                    if (n.contains(k)) {
                        add(ev, "root 管理应用 " + pi.packageName);
                        score += 40; hits++; break;
                    }
                }
                if (hits >= 3) break;
            }
        } catch (Throwable ignored) {}
        // ② 内核符号表：LKM 模式（越狱模式）加载的模块符号会进 kallsyms，
        //    这是普通 app 唯一能观察到的「内核里真的插了东西」的全局只读证据
        score += scanFileForKeys("/proc/kallsyms", new String[]{
                "kernelsu", "ksud", "ksu_", "sukisu", "apatch", "magisk",
                "zygisk", "ksu_supercall", "ksu_handle"}, 45, "内核符号", ev, 2);
        // ③ 已加载模块 / sysfs 模块目录
        score += scanFileForKeys("/proc/modules", new String[]{
                "kernelsu", "ksu", "sukisu", "magisk", "apatch", "zygisk"},
                45, "内核模块", ev, 2);
        score += scanModuleDir(new String[]{"/sys/module"}, new String[]{
                "kernelsu", "ksu", "sukisu", "magisk", "apatch", "zygisk"}, ev);
        // ④ 系统只读属性：LKM/越狱常伴随解锁、debuggable、ADB root 或 KSU 属性
        String[] propFiles = {"/system/build.prop", "/vendor/build.prop",
                "/product/build.prop", "/default.prop", "/proc/cmdline", "/proc/bootconfig"};
        String[] propKeys = {"kernelsu", "ksud", "ksu=", "magisk", "apatch",
                "androidboot.verifiedbootstate=orange", "ro.boot.verifiedbootstate=orange",
                "ro.boot.flash.locked=0", "ro.debuggable=1", "ro.secure=0",
                "service.adb.root=1", "persist.sys.root", "ro.boot.vbmeta.device_state=unlocked"};
        for (String f : propFiles)
            score += scanFileForKeys(f, propKeys, 25, "系统属性 " + f, ev, 2);
        // ⑤ 只读 getprop（执行的是系统自带只读命令，绝不调用 su / 不提权）
        score += scanGetprop(ev);
        // ⑥ SELinux permissive（KSU/DFRoot 类方案常置 0），可读即查
        try {
            String v = readOneLine("/sys/fs/selinux/enforce");
            if ("0".equals(v)) { add(ev, "SELinux 处于 permissive"); score += 30; }
        } catch (Throwable ignored) {}
        // ⑦ 挂载表 / 设备节点 / 扩展痕迹（弱信号，累计）
        score += scanFileForKeys("/proc/self/mountinfo", new String[]{
                "kernelsu", "ksu", "sukisu", "magisk", "apatch", "debug_ramdisk",
                "worker", "magisk_tmp"}, 12, "挂载特征", ev, 3);
        String[] dev = {"/dev/ksu", "/dev/kernelsu", "/dev/.ksu", "/dev/su",
                "/dev/magisk", "/data/adb/ksu", "/data/adb/ksud", "/data/adb/apatch",
                "/data/adb/magisk", "/data/adb/modules", "/debug_ramdisk",
                "/system/bin/su", "/system/xbin/su", "/system/bin/ksud"};
        for (String p : dev) {
            try { if (new File(p).exists()) {
                add(ev, "root 设备/路径 " + p); score += 20;
            } } catch (Throwable ignored) {}
        }
        // ⑧ 进程列表（Android 会隐藏部分，命中即强信号）
        try {
            File[] procs = new File("/proc").listFiles();
            if (procs != null) {
                int n = 0;
                for (File d : procs) {
                    if (!d.getName().matches("\\d+")) continue;
                    String cmd = readOneLine(d.getAbsolutePath() + "/cmdline");
                    String low = cmd == null ? "" : cmd.toLowerCase(Locale.US);
                    if (low.contains("ksud") || low.contains("magiskd")
                            || low.contains("kernelsu") || low.contains("apd")
                            || low.contains("dirtyfrag")) {
                        add(ev, "root 守护进程 " + low.replace('\0', ' ').trim());
                        score += 35; n++;
                    }
                    if (n >= 2) break;
                }
            }
        } catch (Throwable ignored) {}
        if (score > 100) score = 100;
        // 强信号任一命中即高危；弱信号累计到 30 分也判 root 环境异常
        boolean rooted = score >= 40;
        last = new Result(rooted, score, ev, System.currentTimeMillis());
        try {
            com.yuegchat.app.core.AppLog.d("YecRootProbe 命中 " + ev.size()
                    + " 项 · 分 " + score + " · root=" + rooted);
        } catch (Throwable ignored) {}
        // 结论变化只发版本号刷新页面；绝不回调 YuShield.scan（会与 rescan 形成递归）
        try { com.yuegchat.app.core.RefreshBus.emit(com.yuegchat.app.core.RefreshBus.PROFILE); }
        catch (Throwable ignored) {}
        return last;
    }

    /** 把结论喂给 YecDeviceEnv（同包，复用其 mark/风险等级口径） */
    static int applyTo(YecDeviceEnv env) {
        Result r = I.last;
        if (r.at <= 0L) return 0;
        if (r.rooted) {
            env.markRootProbe(r.detail(), r.score);
            return YecDeviceEnv.RISK_HIGH;
        }
        if (r.score > 0) env.mark("深度 root 探测提示(" + r.score + "分)", YecDeviceEnv.RISK_NOTICE);
        return 0;
    }

    private static int scanFileForKeys(String path, String[] keys, int weight,
                                      String label, List<String> ev, int max) {
        BufferedReader r = null;
        int hits = 0;
        try {
            File f = new File(path);
            if (!f.exists() || !f.canRead()) return 0;
            r = new BufferedReader(new FileReader(f), 8192);
            String l;
            while ((l = r.readLine()) != null && hits < max) {
                String low = l.toLowerCase(Locale.US);
                for (String k : keys) {
                    if (low.contains(k)) {
                        if (add(ev, label + " → " + k)) hits++;
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally { if (r != null) try { r.close(); } catch (Throwable ignored) {} }
        return hits * weight;
    }

    private static int scanModuleDir(String[] dirs, String[] keys, List<String> ev) {
        int hits = 0;
        for (String d : dirs) try {
            File[] fs = new File(d).listFiles();
            if (fs == null) continue;
            for (File x : fs) {
                String n = x.getName().toLowerCase(Locale.US);
                for (String k : keys) if (n.contains(k)) {
                    if (add(ev, "sysfs 模块 " + n)) hits += 45;
                    break;
                }
                if (hits >= 90) return hits;
            }
        } catch (Throwable ignored) {}
        return hits;
    }

    /** 只读系统属性命令：不执行 su、不提权、不改系统状态；失败静默 */
    private static int scanGetprop(List<String> ev) {
        java.lang.Process p = null;
        BufferedReader r = null;
        int hits = 0;
        try {
            p = new ProcessBuilder("/system/bin/getprop").redirectErrorStream(true).start();
            r = new BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"), 8192);
            String l;
            String[] keys = {"kernelsu", "ksud", "ksu.", "magisk", "apatch",
                    "service.adb.root", "ro.debuggable", "ro.secure",
                    "ro.boot.verifiedbootstate", "ro.boot.flash.locked", "init.svc.ksud"};
            String[] bad = {": 1", ": orange", ": 0", ": unlocked"};
            while ((l = r.readLine()) != null && hits < 4) {
                String low = l.toLowerCase(Locale.US);
                for (String k : keys) {
                    if (!low.contains(k)) continue;
                    boolean strong = false;
                    for (String b : bad) if (low.contains(b)) strong = true;
                    if (strong && add(ev, "getprop " + k)) hits++;
                    break;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (r != null) try { r.close(); } catch (Throwable ignored) {}
            if (p != null) try { p.destroy(); } catch (Throwable ignored) {}
        }
        return hits * 30;
    }

    private static String readOneLine(String path) {
        BufferedReader r = null;
        try {
            r = new BufferedReader(new FileReader(path), 512);
            return r.readLine();
        } catch (Throwable t) { return ""; }
        finally { if (r != null) try { r.close(); } catch (Throwable ignored) {} }
    }

    private static boolean add(List<String> ev, String s) {
        if (ev.contains(s)) return false;
        ev.add(s); return true;
    }

    public static String status() {
        Result r = I.last;
        return "YEC 深度 root 探测 · " + (r.at <= 0L ? "探测中" : "已完成")
                + " · 命中 " + r.evidence.size() + " 项 / 分 " + r.score
                + " · 结论 " + (r.rooted ? "高危环境 root" : "未检出强 root 信号")
                + (r.rooted ? " · " + r.detail() : "");
    }

    /** 自检：纯契约，不做 IO、不读设备 */
    public static boolean selfTest() {
        return status().contains("深度 root 探测")
                && new Result(true, 40, new ArrayList<String>(), 1L).detail().isEmpty()
                && YecDeviceEnv.RISK_HIGH == 2;
    }
}

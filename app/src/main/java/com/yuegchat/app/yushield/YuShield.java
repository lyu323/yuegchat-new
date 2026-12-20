package com.yuegchat.app.yushield;

import android.app.Activity;
import android.content.Context;
import android.view.WindowManager;

import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.yec.YecBackend;
import com.yuegchat.app.yec.YecDeviceEnv;
import com.yuegchat.app.yec.YecKeyVault;
import com.yuegchat.app.yec.YecRuntime;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.0.47 · YU盾（YUegChat Shield）：全新设备与环境防护系统。
 *
 * 定位：YEC 负责「加密 + 响应式架构」，YU盾 负责「跑在什么环境里、环境是否可信」。
 * 数据全部来自 YEC 既有组件（YecDeviceEnv 设备/环境检测、YecKeyVault 主密钥、
 * YecRuntime 组件就绪、RustCore 原语、YecBackend 后端预留状态），不重复实现检测，
 * 不申请新权限、不提权、不执行利用代码、不上传任何信息。
 *
 * 输出：
 *  · 风险分 0-100、四级等级；检测到 root / test-keys / 调试注入等直接显示「设备环境异常」
 *  · 逐项命中清单与纯本地报告（文本 + JSON）
 *  · guard(Activity) 可选 FLAG_SECURE 防截屏；高价值动作给出风险提示但不阻断业务
 *
 * 边界：启发式检测既有误报也可能被绕过，不构成安全保证；高风险只提示 + 留痕。
 */
public final class YuShield {

    public static final String VERSION = "YUS/1.0.47";

    private static final YuShield I = new YuShield();
    public static YuShield get() { return I; }

    private volatile int score = 0, level = YuShieldPolicy.LEVEL_SAFE;
    private volatile long scannedAt = 0L, scanCount = 0L;
    private volatile String lastReport = "";
    private final List<YuShieldReport.Item> items = new ArrayList<YuShieldReport.Item>();

    private YuShield() {}

    /** 由 YecRuntime 作为第 17 组件安装 */
    public static void init(Context c) { I.scan(c); }

    public synchronized void scan(Context c) {
        List<YuShieldReport.Item> out = new ArrayList<YuShieldReport.Item>();
        int s = 0;
        try {
            YecDeviceEnv env = YecDeviceEnv.get();
            if (!env.scanned() || !env.scannedOk()) {
                out.add(new YuShieldReport.Item("环境扫描未完成", "YecDeviceEnv 未就绪",
                        YuShieldPolicy.W_DEBUG, true));
                s += YuShieldPolicy.W_DEBUG;
            }
            int risk = env.risk();
            String findings = env.findings();
            // root 痕迹 / root 管理应用 → 明确「设备有 root，设备环境异常」
            boolean rooted = findings.contains("root 痕迹") || findings.contains("root 管理应用");
            if (rooted) {
                out.add(new YuShieldReport.Item("设备有 Root（临时/永久）",
                        findings, YuShieldPolicy.W_ROOT, true));
                s += YuShieldPolicy.W_ROOT;
            }
            if (risk == YecDeviceEnv.RISK_HIGH && !rooted) {
                out.add(new YuShieldReport.Item("高风险环境痕迹", findings,
                        YuShieldPolicy.W_TAMPER, true));
                s += YuShieldPolicy.W_TAMPER;
            }
            if (findings.contains("test-keys") || findings.contains("debuggable")
                    || findings.contains("调试器") || findings.contains("ADB")) {
                out.add(new YuShieldReport.Item("调试/开发态环境", findings,
                        YuShieldPolicy.W_DEBUG, true));
                s += YuShieldPolicy.W_DEBUG;
            }
            if (findings.contains("模拟器")) {
                out.add(new YuShieldReport.Item("疑似模拟器/虚拟环境", findings,
                        YuShieldPolicy.W_NOTICE, false));
                s += YuShieldPolicy.W_NOTICE;
            }
            if (findings.contains("无障碍") || findings.contains("VPN")
                    || findings.contains("多用户")) {
                out.add(new YuShieldReport.Item("环境提示项", findings,
                        YuShieldPolicy.W_NOTICE, false));
                s += YuShieldPolicy.W_NOTICE;
            }
            // YEC 加密内核可用性
            boolean cryptoOk = false;
            try { cryptoOk = YecKeyVault.available() && YecRuntime.get().ready(); }
            catch (Throwable ignored) {}
            if (!cryptoOk) {
                out.add(new YuShieldReport.Item("YEC 加密内核未完全就绪",
                        "主密钥或组件链异常，拒绝明文降级", YuShieldPolicy.W_CRYPTO, true));
                s += YuShieldPolicy.W_CRYPTO;
            }
            // 后端接口预留（不计分，仅可观测）
            out.add(new YuShieldReport.Item("后端接口预留",
                    YecBackend.status() + " · " + YecBackend.NOT_ENABLED,
                    YuShieldPolicy.W_BACKEND, false));
        } catch (Throwable t) {
            try { AppLog.e("YuShield.scan", t); } catch (Throwable ignored) {}
            out.add(new YuShieldReport.Item("扫描异常", t.getClass().getSimpleName(),
                    YuShieldPolicy.W_DEBUG, true));
            s += YuShieldPolicy.W_DEBUG;
        }
        if (s > 100) s = 100;
        score = s; level = YuShieldPolicy.levelOf(s);
        items.clear(); items.addAll(out);
        scannedAt = System.currentTimeMillis(); scanCount++;
        try {
            lastReport = YuShieldReport.text(score, level, items,
                    "就绪=" + YecRuntime.get().ready() + " · 主密钥=" + YecKeyVault.available());
        } catch (Throwable ignored) {}
    }

    public int score() { return score; }
    public int level() { return level; }
    public long scannedAt() { return scannedAt; }
    public long scanCount() { return scanCount; }
    public String report() { return lastReport; }
    public String json() { return YuShieldReport.json(score, level, items); }
    public int itemCount() { return items.size(); }
    public boolean abnormal() { return level >= YuShieldPolicy.LEVEL_ABNORMAL; }
    public String advice(String action) { return YuShieldPolicy.advice(action, level); }

    public String status() {
        return "YU盾 " + VERSION + " · " + YuShieldPolicy.levelName(level)
                + " · 风险分 " + score + "/100 · 命中 " + itemCount()
                + " 项 · 扫描 " + scanCount + " 次"
                + (abnormal() ? " · 设备环境异常" : "");
    }

    /** 可选防截屏：只作用于调用它的 Activity，不影响其它页面 */
    public void guard(Activity a) {
        if (a == null) return;
        try {
            if (YuShieldPolicy.flagSecure(a))
                a.getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE);
            else a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } catch (Throwable ignored) {}
    }

    public static boolean selfTest() {
        YuShield y = get();
        return y.json().contains("YUS/1.0.47")
                && y.status().contains("YU盾")
                && YuShieldPolicy.levelOf(100) == YuShieldPolicy.LEVEL_HIGH
                && YuShieldPolicy.levelName(YuShieldPolicy.LEVEL_ABNORMAL).contains("设备环境异常")
                && YuShieldReport.json(0, 0, new ArrayList<YuShieldReport.Item>()).contains("YU盾");
    }
}

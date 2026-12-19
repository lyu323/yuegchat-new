package com.yuegchat.app.core;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rust 核心层统一 JNI 入口（架构：Java UI/传输层 → JNI → yuegchat-core cdylib）。
 *
 * 所有 public 方法都是「安全包装」：so 缺失或 JNI 异常时自动退回 Java 等价实现，
 * 业务逻辑只调用这些包装方法，不直接接触 native，保证覆盖安装/ABI 异常时不闪退。
 * 纯计算、去重、色板、二维码内容解析放在 Rust；Android UI 与网络 IO 仍在 Java。
 */
public final class RustCore {

    private static boolean ready = false;
    private static final Map<String, Long> FALLBACK_SEEN = new LinkedHashMap<String, Long>();

    static {
        try { System.loadLibrary("yuegchat_core"); ready = true; }
        catch (Throwable t) { AppLog.e("RustCore.load", t); }
    }

    private RustCore() {}

    public static boolean available() { return ready; }

    public static String version() {
        if (!ready) return "rust-core 未加载（Java 兜底）";
        try { return versionNative(); } catch (Throwable t) { return "rust-core 调用异常"; }
    }

    /** 核心层自检通过项数（满分 10） */
    public static int coreCheck() {
        if (!ready) return -1;
        try { return coreCheckNative(); } catch (Throwable t) { return -1; }
    }

    public static int accent() {
        if (!ready) return 0xFF00E5FF;
        try { return accentNative(); } catch (Throwable t) { return 0xFF00E5FF; }
    }

    public static int seenCount() {
        if (!ready) return FALLBACK_SEEN.size();
        try { return seenCountNative(); } catch (Throwable t) { return FALLBACK_SEEN.size(); }
    }

    /** 消息 ID：Rust 时间 + 原子序号；兜底仍是 UUID */
    public static String newMsgId() {
        if (ready) {
            try { String s = newMsgIdNative(); if (s != null && !s.isEmpty()) return s; }
            catch (Throwable ignored) {}
        }
        return java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    /** 去重：返回 true 表示首次出现 */
    public static boolean dedupe(String id) {
        if (id == null || id.isEmpty()) return false;
        if (ready) {
            try { return dedupeNative(id) != 0; } catch (Throwable ignored) {}
        }
        synchronized (FALLBACK_SEEN) {
            if (FALLBACK_SEEN.containsKey(id)) return false;
            FALLBACK_SEEN.put(id, System.currentTimeMillis());
            while (FALLBACK_SEEN.size() > 2048)
                FALLBACK_SEEN.remove(FALLBACK_SEEN.keySet().iterator().next());
            return true;
        }
    }

    /** 二维码解析：返回 Rust 序列化结果 "kind\u001Faccount\u001Fgid\u001Fpayload"，不可用返回 null */
    public static String qrParse(String raw) {
        if (!ready || raw == null) return null;
        try { String s = qrParseNative(raw); return (s == null || s.isEmpty()) ? null : s; }
        catch (Throwable t) { return null; }
    }

    public static String readableAdd(String account, String name) {
        if (ready) {
            try { String s = readableAddNative(account, name); if (s != null && !s.isEmpty()) return s; }
            catch (Throwable ignored) {}
        }
        String n = name == null ? "" : name;
        if (n.length() > 8) n = n.substring(0, 8);
        return "YUegChat 好友码\n" + n + "\n" + account;
    }

    public static String readableGroup(String gid) {
        if (ready) {
            try { String s = readableGroupNative(gid); if (s != null && !s.isEmpty()) return s; }
            catch (Throwable ignored) {}
        }
        return "YUegChat 群邀请\n" + gid;
    }

    private static native String versionNative();
    private static native int coreCheckNative();
    private static native int accentNative();
    private static native String paletteNative();
    private static native String newMsgIdNative();
    private static native byte dedupeNative(String id);
    private static native int seenCountNative();
    private static native String qrParseNative(String raw);
    private static native String readableAddNative(String account, String name);
    private static native String readableGroupNative(String gid);
}

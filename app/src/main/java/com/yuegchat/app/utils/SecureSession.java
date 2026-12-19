package com.yuegchat.app.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import java.security.SecureRandom;

/**
 * 加密通话会话：按对端账号保存端到端会话密钥（本机会话，不做网络密钥协商）。
 * 密钥由发起方生成，通过二维码 / 复制文本让对方导入；双方指纹一致才能互读密文。
 */
public final class SecureSession {

    private static final String PREF = "yuegchat_secure";
    private static final String PREFIX = "key_";
    private static final String KEY_LAST_PEER = "last_peer";

    private SecureSession() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static String key(Context c, String peer) {
        if (peer == null) return "";
        return prefs(c).getString(PREFIX + peer, "");
    }

    public static boolean has(Context c, String peer) { return !key(c, peer).isEmpty(); }

    /** 生成 32 字节随机密钥（URL-safe Base64，便于二维码/复制） */
    public static String generate(Context c, String peer) {
        if (peer == null || peer.isEmpty()) return "";
        byte[] b = new byte[32];
        new SecureRandom().nextBytes(b);
        String k = Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP);
        prefs(c).edit().putString(PREFIX + peer, k).apply();
        return k;
    }

    public static boolean importKey(Context c, String peer, String k) {
        return importKeyEx(c, peer, k) != null;
    }

    /** 返回实际建立密钥的对端账号；失败返回 null。三段格式自带对端，无需先加好友 */
    public static String importKeyEx(Context c, String peer, String k) {
        if (k == null) return null;
        k = k.trim();
        if (k.startsWith("YUEGSEC:")) {
            String[] p = k.split(":", 3);
            if (p.length == 3) { peer = p[1]; k = p[2]; }       // 二维码：YUEGSEC:对端:密钥
            else if (p.length == 2) { k = p[1]; }                 // 复制文本：YUEGSEC:密钥
            else return null;
        }
        if (peer == null || peer.isEmpty() || k.length() < 16 || k.length() > 256) return null;
        prefs(c).edit().putString(PREFIX + peer, k).putString(KEY_LAST_PEER, peer).apply();
        return peer;
    }

    public static void setLastPeer(Context c, String peer) {
        if (peer == null || peer.isEmpty()) return;
        prefs(c).edit().putString(KEY_LAST_PEER, peer).apply();
    }

    public static String lastPeer(Context c) {
        String p = prefs(c).getString(KEY_LAST_PEER, "");
        return p == null ? "" : p;
    }

    public static void end(Context c, String peer) {
        if (peer == null) return;
        prefs(c).edit().remove(PREFIX + peer).apply();
    }

    /** 会话指纹：SHA-256 前 8 字节，分组显示，双方人工比对 */
    public static String fingerprint(String k) {
        if (k == null || k.isEmpty()) return "未建立";
        String h = CryptoUtils.sha256(k);
        if (h.length() < 16) return h;
        return h.substring(0, 4) + " " + h.substring(4, 8) + " "
             + h.substring(8, 12) + " " + h.substring(12, 16);
    }

    public static String payload(String k) { return "YUEGSEC:" + k; }

    /** 已建立密钥的会话数（通信中心状态用） */
    public static int count(Context c) {
        int n = 0;
        try {
            for (String k : prefs(c).getAll().keySet()) if (k.startsWith(PREFIX)) n++;
        } catch (Throwable ignored) {}
        return n;
    }
}

package com.yuegchat.app.utils;

/**
 * 消息编解码统一入口。
 * 历史数据里既有 AES-CBC Base64 密文，也有联网/近场通道写入的明文；
 * 旧版聊天页对所有内容一律 decrypt，明文会抛异常并显示成「🔒 加密消息」。
 */
public final class MessageCodec {

    private MessageCodec() {}

    /** 存储用：统一加密，失败时退化为明文，绝不因为加密异常吞掉消息 */
    public static String encode(String plain) {
        if (plain == null) return "";
        try { return CryptoUtils.encrypt(plain); }
        catch (Throwable t) { return plain; }
    }

    /**
     * 展示用：先尝试解密；失败时若原文不像 Base64（说明是明文），直接返回原文；
     * 否则判定为无法解密的密文，返回占位提示。
     */
    public static String decode(String stored) {
        if (stored == null) return "";
        try {
            String s = CryptoUtils.decrypt(stored);
            return s == null ? "" : s;
        } catch (Throwable ignored) {}
        String s = stored.trim();
        if (s.isEmpty()) return "";
        if (!looksLikeBase64(s)) return stored;
        return "🔒 加密消息";
    }

    private static boolean looksLikeBase64(String s) {
        if (s.length() < 16) return false;
        int letters = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '+' || c == '/' || c == '=' || c == '\n' || c == '\r') letters++;
            else return false;   // 中文、空格、标点 → 明文
        }
        return letters == s.length();
    }
}

package com.yuegchat.app.yec;

import com.yuegchat.app.core.RustCore;

/**
 * YEC 1.0.38 · 跨语言协议锚点。
 *
 * 1.0.37 之前 YEC 只有 Java 一套实现（Rust 只提供原语）。1.0.38 起同一份
 * 《YEC/1 报文格式规范》由 Java / Rust / C / C++ / Python / Node.js 六套实现共遵守，
 * 由 yec/tests/cross_lang.py 做 KAT 与信封交叉互通测试。
 *
 * 本类不重复实现协议，只把「规范常量」收敛成编译期常量：
 *   · 任何一侧改动布局/PURPOSES/CROSS 参数，CI 的跨语言比对立刻失败；
 *   · 自检可直接复验 KAT 三向量与信封头部结构。
 */
public final class YecInterop {

    public static final String PROTOCOL = "YEC/1";
    public static final int HEAD_LEN = 55, AAD_HEAD = 51, SALT_LEN = 16,
            IV_LEN = 12, TAG_LEN = 16, REPLAY_WIDTH = 64;

    /** 与 yec/spec/kat.json 的 purposes 一一对应，顺序不可改 */
    public static final String[] PURPOSES = {
            "msg", "ratchet", "vault", "pay", "voip", "meta",
            "identity", "near", "im", "arch"
    };

    /** 跨语言互通测试的固定参数（所有语言 CLI 共用） */
    public static final String CROSS_SECRET = "YEC-CROSS-SECRET",
            CROSS_FROM = "ygA", CROSS_TO = "ygB", CROSS_PURPOSE = "msg",
            CROSS_PLAIN = "YEC 跨语言互通测试";
    public static final long CROSS_EPOCH = 7, CROSS_SEQ = 101;

    /** 六套实现（Java 运行时 / Rust 原语核心 / C 核心 / C++ 封装 / Python / Node.js） */
    public static final String[] LANGUAGES = { "java", "rust", "c", "cpp", "python", "node" };

    private YecInterop() {}

    public static String canonical(String a, String b) { return RustCore.canonical(a, b); }

    /** 规范指纹：常量集合的哈希，供跨语言比对与自检锚定 */
    public static String specFingerprint() {
        StringBuilder b = new StringBuilder(PROTOCOL).append('|')
                .append(HEAD_LEN).append('|').append(AAD_HEAD).append('|')
                .append(SALT_LEN).append('|').append(IV_LEN).append('|')
                .append(TAG_LEN).append('|').append(REPLAY_WIDTH).append('|');
        for (String p : PURPOSES) b.append(p).append(',');
        b.append('|').append(CROSS_SECRET).append('|').append(CROSS_FROM)
                .append('|').append(CROSS_TO).append('|').append(CROSS_PLAIN);
        return RustCore.sha256Hex(b.toString());
    }

    /** 用 Java 侧实现独立复验三个跨语言固定向量 */
    public static boolean verifyKat() {
        byte[] salt = new byte[16];
        for (int i = 0; i < 16; i++) salt[i] = (byte) (i * 7 + 1);
        byte[] d = YecCipher.derive("YEC-KAT-IKM", salt, "msg", 0, "ygKATA|ygKATB");
        String c0 = YecCipher.initialChain("YEC-KAT-IKM", "ygKATA|ygKATB");
        String c1 = YecCipher.ratchetStep(c0);
        return hex(d).equalsIgnoreCase(com.yuegchat.app.yec.Yec.KAT_DERIVE)
                && c0.equalsIgnoreCase(com.yuegchat.app.yec.Yec.KAT_CHAIN0)
                && c1.equalsIgnoreCase(com.yuegchat.app.yec.Yec.KAT_CHAIN1);
    }

    /** 解析任一语言生成的 YEC1 信封头部，校验布局常量与长度字段 */
    public static boolean verifyEnvelopeStructure(String env) {
        if (env == null || !env.startsWith(YecCipher.PREFIX)) return false;
        try {
            byte[] all = android.util.Base64.decode(
                    env.substring(YecCipher.PREFIX.length()),
                    android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP);
            if (all.length < HEAD_LEN + TAG_LEN) return false;
            if (all[0] != 'Y' || all[1] != 'E' || all[2] != 'C' || all[3] != '1') return false;
            if (all[4] != 1 || all[5] != 1) return false;
            long ctLen = 0;
            for (int i = 0; i < 4; i++) ctLen = (ctLen << 8) | (all[AAD_HEAD + i] & 0xFFL);
            return ctLen >= TAG_LEN && ctLen == all.length - HEAD_LEN;
        } catch (Throwable t) { return false; }
    }

    public static String status() {
        return "YEC 跨语言 · " + PROTOCOL + " · " + LANGUAGES.length + " 套实现 · "
                + PURPOSES.length + " 个用途域 · 规范指纹 "
                + specFingerprint().substring(0, 16).toUpperCase(java.util.Locale.US);
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x & 0xFF));
        return s.toString();
    }
}

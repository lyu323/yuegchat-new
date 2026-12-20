package com.yuegchat.app.yec;

import android.content.Context;
import android.content.SharedPreferences;

import com.yuegchat.app.core.RustCore;
import com.yuegchat.app.utils.SecureSession;

/**
 * YEC 加密系统 · 会话棘轮状态机（真上线，不只是样例）。
 *
 * 每条消息从会话取单调递增 seq；每 EPOCH_SPAN 条推进一次 epoch 并把 chain 前推，
 * 旧 chain 立即丢弃（前向安全）；加密密钥由 YecCipher.derive 以 epoch 参与 HKDF 域分离，
 * 因此不同 epoch 的密钥互不相关。状态落盘，杀进程重开后仍保持序号不回退。
 *
 * 与既有 SecureSession 的关系：SecureSession 提供「会话密钥」（导入/生成/棘轮），
 * YecSession 提供「YEC 协议层的 epoch/seq/chain」，两者职责不重叠。
 */
public final class YecSession {

    private static final String PREF = "yec_session";
    private static final int EPOCH_SPAN = 64;

    public static final class Ticket {
        public final long epoch, seq;
        public final String chain;
        Ticket(long e, long s, String c) { epoch = e; seq = s; chain = c; }
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 取下一个发送票据（epoch, seq, chain），并立即持久化 */
    public static synchronized Ticket next(Context c, String peer) {
        SharedPreferences p = prefs(c);
        String key = "s_" + (peer == null ? "" : peer);
        long epoch = p.getLong(key + "_epoch", 0L);
        long seq = p.getLong(key + "_seq", 0L) + 1;
        String ctx = RustCore.canonical(peer == null ? "" : peer, "yec-session");
        String chain = p.getString(key + "_chain", "");
        if (chain.isEmpty()) chain = YecCipher.initialChain(SecureSession.key(c, peer), ctx);
        if (seq % EPOCH_SPAN == 0) {
            String stepped = YecCipher.ratchetStep(chain);
            if (!stepped.isEmpty()) chain = stepped;
            epoch++;
        }
        SharedPreferences.Editor e = p.edit();
        e.putLong(key + "_epoch", epoch).putLong(key + "_seq", seq).putString(key + "_chain", chain);
        e.apply();
        return new Ticket(epoch, seq, chain);
    }

    public static synchronized String status(Context c, String peer) {
        SharedPreferences p = prefs(c);
        String key = "s_" + (peer == null ? "" : peer);
        return "epoch " + p.getLong(key + "_epoch", 0L) + " · seq " + p.getLong(key + "_seq", 0L);
    }

    /** 会话密钥轮换后清空本地棘轮状态（避免用旧 chain 派生新密钥） */
    public static synchronized void reset(Context c, String peer) {
        String key = "s_" + (peer == null ? "" : peer);
        prefs(c).edit().remove(key + "_epoch").remove(key + "_seq").remove(key + "_chain").apply();
    }

    private YecSession() {}
}

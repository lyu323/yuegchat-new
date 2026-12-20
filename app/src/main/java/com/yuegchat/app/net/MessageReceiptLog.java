package com.yuegchat.app.net;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 1.0.50 · 跨重启收件去重日志。
 *
 * DeliveryTracker.firstSeen() 是纯内存（Rust dedupe 表 / Java LinkedHashMap），
 * 进程被滑后台或重启后清空。ACK 驱动的在途台账会重投未确认消息，若「消息其实
 * 收到了、只是 ACK 丢了」，去重表一空就会重复落库一条气泡。
 *
 * 这里把已收 msgId 轻量持久化（只存序号，不存正文、不存账号），封顶 512 条，
 * 与内存去重形成双层：内存负责多通道同一次运行的去重，本表负责跨进程重启。
 * 补投命中本表时仍回 ACK，让发送方结束台账、停止无限重投。
 */
public final class MessageReceiptLog {

    private static final String PREF = "yec_msg_receipt_v1";
    private static final String KEY = "seen";
    private static final int MAX = 512;
    private static final long TTL_MS = 48 * 3600 * 1000L;
    private static final MessageReceiptLog I = new MessageReceiptLog();
    public static MessageReceiptLog get() { return I; }

    private MessageReceiptLog() {}

    private SharedPreferences p(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 返回 true 表示首次收到（应落库）；false 表示重启前已收过（只补回 ACK） */
    public synchronized boolean firstSeen(Context c, String msgId) {
        if (c == null || msgId == null || msgId.isEmpty()) return true;
        try {
            SharedPreferences sp = p(c);
            Set<String> all = new LinkedHashSet<String>(
                    sp.getStringSet(KEY, new LinkedHashSet<String>()));
            if (all.contains(msgId)) return false;
            // 淘汰超额与过期条目，表不膨胀
            java.util.List<String> drop = new java.util.ArrayList<String>();
            long now = System.currentTimeMillis();
            for (String k : all) {
                long ts = sp.getLong("t_" + k, 0);
                if (ts == 0 || now - ts > TTL_MS) drop.add(k);
            }
            while (all.size() - drop.size() >= MAX) {
                String k = all.iterator().next();
                if (!drop.contains(k)) drop.add(k); else break;
            }
            SharedPreferences.Editor e = sp.edit();
            for (String k : drop) { all.remove(k); e.remove("t_" + k); }
            all.add(msgId);
            e.putStringSet(KEY, all).putLong("t_" + msgId, now).apply();
            return true;
        } catch (Throwable t) { return true; }
    }

    public synchronized int size(Context c) {
        try { return p(c).getStringSet(KEY, new LinkedHashSet<String>()).size(); }
        catch (Throwable t) { return 0; }
    }

    public String status(Context c) { return "跨重启收件去重 · 已记 " + size(c) + " 条 msgId"; }

    public static boolean selfTest(Context c) {
        return get().status(c).contains("跨重启收件去重")
                && get().firstSeen(c, "selftest-never-used-msgid-150")
                && !get().firstSeen(c, "selftest-never-used-msgid-150");
    }
}

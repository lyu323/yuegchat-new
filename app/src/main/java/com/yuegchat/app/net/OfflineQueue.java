package com.yuegchat.app.net;

import android.content.Context;
import android.content.SharedPreferences;

import com.yuegchat.app.core.AppLog;

import java.util.ArrayList;
import java.util.List;

/**
 * 本机离线队列（1.0.25）：借鉴 OpenIM / 野火 IM 的离线队列与 Briar / bitchat
 * 的「存储后转发」思想 —— 没有通道时先把信封留在本地，对端上线（收到 peer 公告）
 * 或通道恢复时补发，而不是直接丢掉。
 *
 * 用 SharedPreferences 做轻量持久化（无新表、无迁移），队列封顶 100 条，
 * 每条最多重试 3 次，超过 TTL 自动淘汰，避免无限堆积耗电耗内存。
 *
 * 1.0.44（P0/阶段 3「离线队列加密」）：旧版把完整信封**明文**写进 SP，
 * root 或备份提取即可读到全部待发消息内容。现在信封统一经 YEC1V 保管库
 * （设备主密钥 + GCM 认证）加密后落盘；主密钥不可用时拒绝入队，绝不退回明文。
 * 兼容覆盖安装：读取时遇到旧明文条目仍可投递一次，但不再产生新的明文条目。
 */
public final class OfflineQueue {

    private static final String PREF = "yueg_offline_queue";
    private static final int MAX = 100;
    private static final int MAX_RETRY = 3;
    private static final long TTL_MS = 24 * 3600 * 1000L;
    private static final OfflineQueue I = new OfflineQueue();

    private OfflineQueue() {}
    public static OfflineQueue get() { return I; }

    private SharedPreferences p(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    /** 投递失败（0 个通道成功）时入队；同一 msgId 不重复入队 */
    public synchronized void enqueue(Context c, String msgId, String raw) {
        if (c == null || raw == null || raw.isEmpty()) return;
        String sealed = seal(c, raw);
        if (sealed.isEmpty()) return;    // 主密钥不可用 → 拒绝明文入队（不静默降级）
        try {
            SharedPreferences sp = p(c);
            String key = msgId == null || msgId.isEmpty() ? String.valueOf(raw.hashCode()) : msgId;
            if (sp.contains(key)) return;
            java.util.Set<String> all = new java.util.LinkedHashSet<String>(
                    sp.getStringSet("keys", new java.util.HashSet<String>()));
            // 清理过期与超额，保证队列不膨胀
            List<String> drop = new ArrayList<String>();
            long now = System.currentTimeMillis();
            for (String k : all) {
                long ts = sp.getLong(k + "_ts", 0);
                int r = sp.getInt(k + "_r", 0);
                if (ts == 0 || now - ts > TTL_MS || r >= MAX_RETRY) drop.add(k);
            }
            SharedPreferences.Editor e = sp.edit();
            for (String k : drop) { all.remove(k); e.remove(k).remove(k + "_ts").remove(k + "_r"); }
            while (all.size() >= MAX) {
                String k = all.iterator().next();
                all.remove(k); e.remove(k).remove(k + "_ts").remove(k + "_r");
            }
            all.add(key);
            e.putString(key, sealed).putLong(key + "_ts", now).putInt(key + "_r", 0)
             .putStringSet("keys", all).apply();
        } catch (Throwable t) { AppLog.e("OfflineQueue.enqueue", t); }
    }

    /** 通道恢复/发现对端时补发；返回成功发出的条数 */
    public synchronized int flush(Context c, Sender sender) {
        if (c == null || sender == null) return 0;
        int ok = 0;
        try {
            SharedPreferences sp = p(c);
            java.util.Set<String> all = new java.util.LinkedHashSet<String>(
                    sp.getStringSet("keys", new java.util.HashSet<String>()));
            List<String> done = new ArrayList<String>();
            for (String k : all) {
                String stored = sp.getString(k, "");
                if (stored.isEmpty()) { done.add(k); continue; }
                String raw = open(stored);
                if (raw.isEmpty()) { done.add(k); continue; }   // 密文校验失败直接淘汰
                int r = sp.getInt(k + "_r", 0);
                if (r >= MAX_RETRY || System.currentTimeMillis() - sp.getLong(k + "_ts", 0) > TTL_MS) {
                    done.add(k); continue;
                }
                if (sender.send(raw)) { done.add(k); ok++; }
                else sp.edit().putInt(k + "_r", r + 1).apply();
            }
            SharedPreferences.Editor e = sp.edit();
            for (String k : done) { all.remove(k); e.remove(k).remove(k + "_ts").remove(k + "_r"); }
            e.putStringSet("keys", all).apply();
        } catch (Throwable t) { AppLog.e("OfflineQueue.flush", t); }
        return ok;
    }

    public synchronized int size(Context c) {
        try { return p(c).getStringSet("keys", new java.util.HashSet<String>()).size(); }
        catch (Throwable t) { return 0; }
    }

    /** 设备主密钥不可用/认证失败都返回空串，调用方据此拒绝降级 */
    private static String seal(Context c, String raw) {
        try {
            String k = com.yuegchat.app.utils.CryptoUtils.getMasterKey();
            if (k.isEmpty()) throw new IllegalStateException("设备主密钥不可用");
            return com.yuegchat.app.yec.YecCipher.vaultSeal(k, raw);
        } catch (Throwable t) {
            try { com.yuegchat.app.yec.YecMetrics.get().keyVaultFailure(); } catch (Throwable ignored) {}
            try { AppLog.e("OfflineQueue.seal", t); } catch (Throwable ignored) {}
            return "";
        }
    }

    private static String open(String stored) {
        if (stored == null || stored.isEmpty()) return "";
        if (!stored.startsWith(com.yuegchat.app.yec.YecCipher.VAULT_PREFIX))
            return stored;   // 兼容 1.0.43 及更早的明文积压（只读一次，不再产生）
        try {
            String k = com.yuegchat.app.utils.CryptoUtils.getMasterKey();
            if (k.isEmpty()) return "";
            return com.yuegchat.app.yec.YecCipher.vaultOpen(k, stored);
        } catch (Throwable t) { return ""; }
    }

    /** 自检/诊断用：当前队列是否仍有明文残留条目 */
    public synchronized int plaintextCount(Context c) {
        int n = 0;
        try {
            SharedPreferences sp = p(c);
            java.util.Set<String> all = sp.getStringSet("keys", new java.util.HashSet<String>());
            if (all == null) return 0;
            for (String k : all) {
                String v = sp.getString(k, "");
                if (v != null && !v.isEmpty()
                        && !v.startsWith(com.yuegchat.app.yec.YecCipher.VAULT_PREFIX)) n++;
            }
        } catch (Throwable ignored) {}
        return n;
    }

    public interface Sender { boolean send(String raw); }
}

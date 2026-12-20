package com.yuegchat.app.net;

import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.utils.SessionManager;

import org.json.JSONObject;

import java.util.UUID;

/**
 * 版本化消息信封：补齐原架构缺失的 msgId / 去重 / TTL / 载荷类型 / 加密标记语义。
 * 对应对比报告「建议一：先把直连或近场固化成明确协议」。
 * 兼容旧通道：encode() 输出仍是纯文本，内部用 YGE1: 前缀标识新信封，旧端按普通文本处理。
 */
public final class Envelope {
    public static final String PREFIX = "YGE1:";
    public static final int VERSION = 1;
    public static final String T_MESSAGE = "msg", T_ACK = "ack", T_KEY_OFFER = "key_offer",
            T_KEY_ACK = "key_ack", T_PEER = "peer";

    public final String type, from, installId, msgId, payloadType, crypto, to, gid;
    public final long createdAt, ttl, seq;
    public final int size, hop;
    public final String payload;

    private Envelope(String type, String from, String installId, String msgId,
                     long createdAt, long ttl, String payloadType, String crypto, String payload,
                     String to, String gid, long seq, int hop) {
        this.type = type; this.from = from; this.installId = installId; this.msgId = msgId;
        this.to = to == null ? "" : to; this.gid = gid == null ? "" : gid;
        this.createdAt = createdAt; this.ttl = ttl; this.payloadType = payloadType;
        this.crypto = crypto; this.payload = payload == null ? "" : payload;
        this.size = payload.getBytes().length; this.seq = seq; this.hop = hop;
    }

    public static String newMsgId() {
        // Rust 核心层生成（时间 + 原子序号），so 缺失时 RustCore 自动兜底
        return com.yuegchat.app.core.RustCore.newMsgId();
    }

    public static Envelope message(android.content.Context c, String text) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(T_MESSAGE, from, from, newMsgId(), System.currentTimeMillis(),
                86400000L, "text/plain", (text != null && (text.startsWith("SECURE3:") || text.startsWith("SECURE2:") || text.startsWith("SECURE1:")
                        || text.startsWith(com.yuegchat.app.yec.YecCipher.PREFIX))) ? "AES-GCM" : "none", text, "", "",
                com.yuegchat.app.core.ProtocolPolicy.nextSeq(), 0);
    }

    /** 带目标与群号的消息信封：投递层统一使用 */
    public static Envelope routed(android.content.Context c, String to, String gid, String text) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(T_MESSAGE, from, from, newMsgId(), System.currentTimeMillis(),
                86400000L, text != null && text.startsWith(com.yuegchat.app.yec.YecMedia.PREFIX)
                        ? "application/yec-media" : "text/plain",
                text != null && (text.startsWith("SECURE3:") || text.startsWith("SECURE2:") || text.startsWith("SECURE1:")
                        || text.startsWith(com.yuegchat.app.yec.YecCipher.PREFIX)) ? "AES-GCM" : "none",
                text == null ? "" : text, to, gid,
                com.yuegchat.app.core.ProtocolPolicy.nextSeq(), 0);
    }

    /** 1.0.25：自描述 peer 公告，携带账号/uid/能力，供地址迁移与离线补发 */
    public static Envelope peerAnnounce(android.content.Context c, String uid, String name, String caps, String ip) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(T_PEER, from, from, newMsgId(), System.currentTimeMillis(),
                600000L, "application/json", "none",
                com.yuegchat.app.net.PeerDirectory.announce(from, uid, name, caps, ip), "", "",
                com.yuegchat.app.core.ProtocolPolicy.nextSeq(), 0);
    }

    /** 送达回执：对端收到后回 ACK，本机据此标记 DELIVERED */
    public static String ackFor(android.content.Context c, String msgId, String to) {
        try {
            org.json.JSONObject o = new org.json.JSONObject();
            o.put("v", VERSION).put("type", T_ACK).put("from", SessionManager.getInstance(c).getAccountId())
             .put("msgId", newMsgId()).put("ack", msgId).put("createdAt", System.currentTimeMillis())
             .put("ttl", 600000L).put("to", to == null ? "" : to).put("payload", "");
            return PREFIX + o.toString();
        } catch (Throwable t) { return ""; }
    }

    public static String ackOf(String raw) {
        try {
            if (raw == null || !raw.startsWith(PREFIX)) return "";
            return new org.json.JSONObject(raw.substring(PREFIX.length())).optString("ack", "");
        } catch (Throwable t) { return ""; }
    }

    public static Envelope control(android.content.Context c, String type, String payload) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(type, from, from, newMsgId(), System.currentTimeMillis(),
                600000L, "text/plain", "none", payload, "", "",
                com.yuegchat.app.core.ProtocolPolicy.nextSeq(), 0);
    }

    public String encode() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", VERSION).put("type", type).put("from", from).put("installId", installId)
             .put("msgId", msgId).put("createdAt", createdAt).put("ttl", ttl)
             .put("payloadType", payloadType).put("crypto", crypto).put("size", size)
             .put("to", to).put("gid", gid).put("payload", payload)
             .put("seq", seq).put("hop", hop);
            return PREFIX + o.toString();
        } catch (Throwable t) { AppLog.e("Envelope.encode", t); return payload; }
    }

    public static Envelope parse(String raw) {
        if (raw == null || !raw.startsWith(PREFIX)) return null;
        try {
            JSONObject o = new JSONObject(raw.substring(PREFIX.length()));
            if (o.optInt("v", 0) != VERSION) return null;
            Envelope e = new Envelope(o.optString("type"), o.optString("from"),
                    o.optString("installId"), o.optString("msgId"),
                    o.optLong("createdAt"), o.optLong("ttl", 86400000L),
                    o.optString("payloadType", "text/plain"), o.optString("crypto", "none"),
                    o.optString("payload"), o.optString("to", ""), o.optString("gid", ""),
                    o.optLong("seq", 0), o.optInt("hop", 0));
            return e.expired() ? null : e;
        } catch (Throwable t) { AppLog.e("Envelope.parse", t); return null; }
    }

    public boolean expired() { return ttl > 0 && System.currentTimeMillis() - createdAt > ttl; }

    /** 是否为旧通道的纯文本（非信封） */
    public static boolean isLegacyText(String raw) { return raw != null && !raw.startsWith(PREFIX); }
}

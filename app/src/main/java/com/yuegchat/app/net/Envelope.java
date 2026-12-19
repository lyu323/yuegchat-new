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

    public final String type, from, installId, msgId, payloadType, crypto;
    public final long createdAt, ttl;
    public final int size;
    public final String payload;

    private Envelope(String type, String from, String installId, String msgId,
                     long createdAt, long ttl, String payloadType, String crypto, String payload) {
        this.type = type; this.from = from; this.installId = installId; this.msgId = msgId;
        this.createdAt = createdAt; this.ttl = ttl; this.payloadType = payloadType;
        this.crypto = crypto; this.payload = payload == null ? "" : payload;
        this.size = payload.getBytes().length;
    }

    public static String newMsgId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
    }

    public static Envelope message(android.content.Context c, String text) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(T_MESSAGE, from, from, newMsgId(), System.currentTimeMillis(),
                86400000L, "text/plain", text.startsWith("SECURE1:") ? "SECURE1" : "none", text);
    }

    public static Envelope control(android.content.Context c, String type, String payload) {
        String from = SessionManager.getInstance(c).getAccountId();
        return new Envelope(type, from, from, newMsgId(), System.currentTimeMillis(),
                600000L, "text/plain", "none", payload);
    }

    public String encode() {
        try {
            JSONObject o = new JSONObject();
            o.put("v", VERSION).put("type", type).put("from", from).put("installId", installId)
             .put("msgId", msgId).put("createdAt", createdAt).put("ttl", ttl)
             .put("payloadType", payloadType).put("crypto", crypto).put("size", size)
             .put("payload", payload);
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
                    o.optString("payload"));
            return e.expired() ? null : e;
        } catch (Throwable t) { AppLog.e("Envelope.parse", t); return null; }
    }

    public boolean expired() { return ttl > 0 && System.currentTimeMillis() - createdAt > ttl; }

    /** 是否为旧通道的纯文本（非信封） */
    public static boolean isLegacyText(String raw) { return raw != null && !raw.startsWith(PREFIX); }
}

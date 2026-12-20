package com.yuegchat.app.voip;

import android.content.Context;

import com.yuegchat.app.core.RustCore;
import com.yuegchat.app.net.TransportHub;
import com.yuegchat.app.utils.SessionManager;

/**
 * VoIP 呼叫信令（1.0.32）。
 * 不另起服务器：复用 TransportHub 已有的多通道投递（局域网 UDP / 蓝牙 / TCP 客户端 / 可选 HTTP），
 * 信令文本走 Envelope 的 payload，由 TransportHub.onRaw 统一拦截后交给 VoipManager，
 * 不落聊天库、不弹消息通知、不进离线队列语义（呼叫是实时动作，补发无意义）。
 *
 * 格式：YUEGVOIP1:TYPE|callId|from|to|extra
 * extra 目前是 "ip:port"（音频 UDP 地址候选），相当于极简 ICE candidate 交换。
 */
public final class VoipSignaling {

    public static final String PREFIX = "YUEGVOIP1:";
    public static final int AUDIO_PORT = 47832;   // 与 LanHub.PORT(47831) 分离，互不抢占
    public static final long RING_TIMEOUT_MS = 30000L;

    public static final String INVITE = "INVITE", RINGING = "RINGING", ACCEPT = "ACCEPT",
            REJECT = "REJECT", HANGUP = "HANGUP", BUSY = "BUSY";

    /** 分帧用竖线字段，内容里不允许出现 |（IP/端口/账号都不会含） */
    public static String build(String type, String callId, String from, String to, String extra) {
        return PREFIX + type + "|" + callId + "|" + from + "|" + to + "|" + (extra == null ? "" : extra);
    }

    public static boolean isSignal(String payload) {
        return payload != null && payload.startsWith(PREFIX);
    }

    public static String[] parse(String payload) {
        if (!isSignal(payload)) return null;
        String[] f = payload.substring(PREFIX.length()).split("\\|", -1);
        return f.length >= 5 ? f : null;
    }

    public static void send(Context c, String to, String type, String callId, String extra) {
        if (c == null || to == null || to.isEmpty()) return;
        String me = SessionManager.getInstance(c).getAccountId();
        String payload = build(type, callId, me, to, extra);
        try { TransportHub.deliver(c.getApplicationContext(), to, "", payload); }
        catch (Throwable t) { com.yuegchat.app.core.AppLog.e("VoipSignaling.send", t); }
    }

    public static String newCallId() {
        try { return "VC" + RustCore.newMsgId(); }
        catch (Throwable t) { return "VC" + System.currentTimeMillis(); }
    }

    private VoipSignaling() {}
}

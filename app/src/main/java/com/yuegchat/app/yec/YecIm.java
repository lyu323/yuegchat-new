package com.yuegchat.app.yec;

import android.content.Context;

/**
 * YEC 1.0.36 · IM 统一层（消息 / 会话 / 投递 / 在线 / 离线队列并入 YEC）。
 *
 * 此前 IM 能力散落在 TransportHub（收件口径）、DeliveryTracker（送达）、
 * OfflineQueue（离线缓存）、PeerDirectory（联系人目录）、Envelope/Handshake（信封握手），
 * 各自发各自的 RefreshBus，和 YEC 版本号没有统一契约。
 *
 * 现在所有 IM 动作只有一个入口：
 *   inbound()  —— 任何通道收到消息（局域网 / 蓝牙 / 联网 / 二维码 / 本地）
 *                 → 统一落库口径 TransportHub.onRaw → YecStore.commit(IM_MESSAGE)
 *   outbound() —— 发送前统一走离线队列与投递跟踪 → YecStore.commit(IM_DELIVERY)
 *   presence() —— 在线状态变更 → YecStore.commit(IM_PRESENCE)
 * 且跨通道密文统一由 YecCrypto 的 im 用途域封装（见 YecCrypto.imSeal/imOpen）。
 */
public final class YecIm {

    public static final String IM_MESSAGE = "im.message", IM_CONVERSATION = "im.conversation",
            IM_DELIVERY = "im.delivery", IM_PRESENCE = "im.presence",
            IM_OFFLINE = "im.offline", IM_PEER = "im.peer";

    public static final int CH_LAN = 1, CH_BT = 2, CH_NET = 3, CH_QR = 4, CH_LOCAL = 5;

    private static final YecIm I = new YecIm();
    public static YecIm get() { return I; }

    private volatile long inboundCount = 0, outboundCount = 0, rejected = 0;

    private YecIm() {}

    public static String channelName(int ch) {
        switch (ch) {
            case CH_LAN: return "局域网"; case CH_BT: return "蓝牙";
            case CH_NET: return "联网服务"; case CH_QR: return "二维码";
            default: return "本机";
        }
    }

    /**
     * 统一收件口径：所有通道调用这里，不再各自直接落库 / 各自发通知。
     * 返回 true 表示已落库并推进 YEC 版本号。
     */
    public boolean inbound(Context c, int channel, String who, String name,
                           String text, String endpoint) {
        if (c == null || text == null || text.trim().isEmpty()) { rejected++; return false; }
        try {
            com.yuegchat.app.net.TransportHub.onRaw(c, who, name, text, endpoint);
            inboundCount++;
            YecStore.get().commit(IM_MESSAGE);
            YecStore.get().commitQuiet(IM_CONVERSATION);
            return true;
        } catch (Throwable t) { rejected++; return false; }
    }

    /** 兼容蓝牙旧签名（无 endpoint） */
    public boolean inbound(Context c, int channel, String who, String name, String text) {
        return inbound(c, channel, who, name, text, "");
    }

    /**
     * 统一发送口径：先记投递跟踪，失败进离线队列，成功推进 YEC 版本号。
     * 实际通道 IO 由调用方的 sender 完成，YEC 只负责口径与状态机。
     */
    public boolean outbound(final Context c, final int channel, final String to,
                            final String text, Sender sender) {
        if (text == null || text.trim().isEmpty()) { rejected++; return false; }
        final String payload = text.trim();
        String env = "";
        try { env = com.yuegchat.app.net.Envelope.message(c, payload).encode(); }
        catch (Throwable ignored) {}
        final String body = env.isEmpty() ? payload : env;
        boolean ok = false;
        try { ok = sender != null && sender.send(channel, to, body); } catch (Throwable ignored) {}
        if (ok) {
            outboundCount++;
            try { com.yuegchat.app.net.DeliveryTracker.mark(
                    com.yuegchat.app.net.Envelope.newMsgId(),
                    com.yuegchat.app.net.DeliveryTracker.SENT); } catch (Throwable ignored) {}
        } else {
            try { com.yuegchat.app.net.OfflineQueue.get().enqueue(c, to, body); } catch (Throwable ignored) {}
        }
        try { YecStore.get().commit(ok ? IM_DELIVERY : IM_OFFLINE); } catch (Throwable ignored) {}
        return ok;
    }

    public interface Sender { boolean send(int channel, String to, String body); }

    /** 在线状态 / 附近账号变更 */
    public void presence(String topic) {
        try { YecStore.get().commit(topic == null ? IM_PRESENCE : topic); } catch (Throwable ignored) {}
    }

    /** IM 域密文封装（跨通道统一格式） */
    public String seal(String sessionKey, String from, String to, long epoch, long seq, String text) {
        try { return YecCrypto.imSeal(sessionKey, from, to, epoch, seq, text); }
        catch (Throwable t) { rejected++; return ""; }
    }

    public String open(String sessionKey, String from, String to, String raw) {
        try { return YecCrypto.imOpen(sessionKey, from, to, raw).plain; }
        catch (Throwable t) { rejected++; return ""; }
    }

    public String status() {
        return "YEC IM 层 · 收 " + inboundCount + " / 发 " + outboundCount
                + " / 拒绝 " + rejected + " · 通道 局域网/蓝牙/联网/二维码/本机";
    }
}

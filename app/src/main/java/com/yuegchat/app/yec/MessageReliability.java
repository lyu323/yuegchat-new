package com.yuegchat.app.yec;

import android.content.Context;

import com.yuegchat.app.net.LocalNetworkClient;
import com.yuegchat.app.net.LocalNetworkServer;
import com.yuegchat.app.nearby.LanHub;
import com.yuegchat.app.nearby.BtHub;
import com.yuegchat.app.net.OfflineQueue;
import com.yuegchat.app.utils.TransferLedger;

/**
 * 1.0.50 · YEC 统一可靠投递门面（钱包 / 聊天 / 好友三系统共用）。
 *
 * 用户反馈：「我不在线 / 后台滑了 / 挂后台，别人发信息给我，我收不到」，
 * 与上一轮「收付款码转账丢单」是同一个病根 —— 投递是即发即忘的 UDP 广播，
 * 没有 ACK 闭环、没有持久化台账、没有上线补投。
 *
 * 现在三个业务系统收敛到同一套存储转发契约：
 *  · 聊天/资料卡/媒体元数据/好友请求/到账通知  → OfflineQueue（加密在途台账，ACK 才出队）
 *  · 钱包转账（有金额语义、需超时冲正）        → TransferLedger（在途台账 + 24h 红冲）
 *  · 收件侧                                    → DeliveryTracker + MessageReceiptLog 双层幂等
 *
 * 触发点统一在这里：App 启动 / 任意页面回前台 / 通道 init / 发现对端 / 一次成功投递 /
 * 聊天页 / 钱包页，全部调 retry()，带节流与防重入，避免补投风暴。
 *
 * 边界：仍是本机记账与局域网直连，无服务端；24h/12 次上限后如实淘汰，
 * 不假装「已送达」。ACK 本身也是尽力投递，故收件侧保留跨重启去重兜底。
 */
public final class MessageReliability {

    private static final MessageReliability I = new MessageReliability();
    public static MessageReliability get() { return I; }

    private static final long THROTTLE_MS = 8000L;
    private volatile long lastRetry = 0L;
    private volatile boolean inRetry = false;
    private volatile long retriedMessages = 0, retriedTransfers = 0, retryRounds = 0;
    private volatile String lastResult = "就绪";

    private MessageReliability() {}

    /** 由 YecSend.init 安装，不改变 17 组件数 */
    public static void init(Context c) {
        I.lastRetry = 0L; I.inRetry = false;
        I.lastResult = "就绪 · 三系统统一可靠投递契约";
    }

    /** 全通道尽力重投一条原始信封（成功不删台账，ACK 才删） */
    private static boolean sendRaw(Context c, String raw) {
        try {
            int n = 0;
            LanHub lan = LanHub.get(c);
            for (String p : lan.snapshot().keySet()) if (lan.send(p, raw)) n++;
            String bc = lan.localIp().replaceAll("\\.\\d+$", ".255");
            if (lan.send(bc, raw)) n++;
            LocalNetworkClient cli = LocalNetworkClient.get(c);
            if (cli.isConnected() && cli.send("", raw)) n++;
            try { BtHub bt = BtHub.get(c); if (bt.isServing()) n += bt.send(raw); }
            catch (Throwable ignored) {}
            try {
                String host = com.yuegchat.app.net.TransportHub.prefs(c)
                        .getString("remote_host", "");
                if (!host.isEmpty() && LocalNetworkServer.get(c).sendHttpSync(host, raw)) n++;
            } catch (Throwable ignored) {}
            return n > 0;
        } catch (Throwable t) { return false; }
    }

    /**
     * 补投所有未确认业务：聊天/好友/资料卡在途信封 + 钱包在途转账。
     * 返回本次补投的消息条数（钱包台账笔数并入状态文本）。
     */
    public static int retry(Context c) {
        if (c == null) return 0;
        long now = System.currentTimeMillis();
        if (I.inRetry || now - I.lastRetry < THROTTLE_MS) return 0;
        I.inRetry = true;
        I.lastRetry = now;
        try {
            int n = OfflineQueue.get().retry(c, new OfflineQueue.Sender() {
                @Override public boolean send(String raw) { return sendRaw(c, raw); }
            });
            String wallets = "";
            try { wallets = TransferLedger.get(c).retry(c); }
            catch (Throwable ignored) {}
            I.retriedMessages += n;
            I.retryRounds++;
            I.lastResult = "补投 " + n + " 条 · " + wallets + " · " + OfflineQueue.get().status(c);
            if (n > 0 || !wallets.isEmpty()) {
                // 三系统统一接 YEC 架构总线：钱包 / 投递 / 好友各自刷新版本号事件
                try { YecStore.get().commit(YecTopic.IM_DELIVERY); } catch (Throwable ignored) {}
                try { YecStore.get().commit(YecStore.WALLET); } catch (Throwable ignored) {}
            }
            return n;
        } catch (Throwable t) {
            I.lastResult = "补投异常 " + t.getClass().getSimpleName();
            return 0;
        } finally { I.inRetry = false; }
    }

    /** 自检页 / 诊断 / YU盾 报告可读状态 */
    public static String status(Context c) {
        return "YEC 可靠投递 · " + OfflineQueue.get().status(c)
                + " · " + TransferLedger.get(c).status()
                + " · " + com.yuegchat.app.net.MessageReceiptLog.get().status(c)
                + " · 累计补投 " + I.retriedMessages + " 条 / " + I.retryRounds + " 轮"
                + " · " + I.lastResult;
    }

    public static String lastResult() { return I.lastResult; }
    public static long retriedMessages() { return I.retriedMessages; }

    /** 自检用纯契约，不触发任何投递 */
    public static boolean selfTest(Context c) {
        return status(c).contains("YEC 可靠投递")
                && OfflineQueue.get().status(c).contains("消息在途台账")
                && TransferLedger.selfTest(c)
                && com.yuegchat.app.net.MessageReceiptLog.get().status(c).contains("跨重启收件去重");
    }
}

package com.yuegchat.app.yec;

import android.content.Context;
import android.content.SharedPreferences;

/** YEC 架构 · 可观测指标（自检页与诊断展示） */
public final class YecMetrics {
    private static final YecMetrics I = new YecMetrics();
    public static YecMetrics get() { return I; }
    private volatile long events = 0, isolated = 0, guarded = 0, exitsPrevented = 0,
            installFailures = 0, silentCatches = 0, productionChecks = 0, productionFailures = 0,
            mediaImported = 0, mediaRejected = 0,
            transferPushed = 0, transferPulled = 0, transferFailed = 0,
            sendSubmitted = 0, sendDelivered = 0, sendFailed = 0;
    private volatile SharedPreferences sp;
    /** 1.0.40：本次安装失败计数，与持久化的历史累计分开 */
    private volatile long installFailuresThisRun = 0;
    private YecMetrics() {}

    /** 1.0.40：关键失败指标持久化，App 重启不再全部丢失（分析文档工程质量第 3 条） */
    public void init(Context c) {
        if (c == null) return;
        try {
            SharedPreferences p = c.getApplicationContext()
                    .getSharedPreferences("yec_metrics_v1", Context.MODE_PRIVATE);
            sp = p;
            installFailures = p.getLong("installFailures", 0L);
            silentCatches = p.getLong("silentCatches", 0L);
            productionFailures = p.getLong("productionFailures", 0L);
            mediaImported = p.getLong("mediaImported", 0L);
            mediaRejected = p.getLong("mediaRejected", 0L);
            transferPushed = p.getLong("transferPushed", 0L);
            transferPulled = p.getLong("transferPulled", 0L);
            transferFailed = p.getLong("transferFailed", 0L);
            sendSubmitted = p.getLong("sendSubmitted", 0L);
            sendDelivered = p.getLong("sendDelivered", 0L);
            sendFailed = p.getLong("sendFailed", 0L);
        } catch (Throwable ignored) {}
    }

    private void flush() {
        SharedPreferences p = sp;
        if (p == null) return;
        try { p.edit().putLong("installFailures", installFailures)
                .putLong("silentCatches", silentCatches)
                .putLong("productionFailures", productionFailures)
                .putLong("mediaImported", mediaImported)
                .putLong("mediaRejected", mediaRejected)
                .putLong("transferPushed", transferPushed)
                .putLong("transferPulled", transferPulled)
                .putLong("transferFailed", transferFailed)
                .putLong("sendSubmitted", sendSubmitted)
                .putLong("sendDelivered", sendDelivered)
                .putLong("sendFailed", sendFailed)
                .putLong("lastIsolated", isolated).apply(); }
        catch (Throwable ignored) {}
    }

    /** 1.0.42：媒体导入/拒绝计数（随关键失败指标一起持久化） */
    public void mediaImported() { mediaImported++; flush(); }
    public void mediaRejected() { mediaRejected++; flush(); }
    public long mediaImportedCount() { return mediaImported; }
    public long mediaRejectedCount() { return mediaRejected; }

    /** 1.0.43：媒体分块传输与统一发送调度计数 */
    public void transferPushed() { transferPushed++; flush(); }
    public void transferPulled() { transferPulled++; flush(); }
    public void transferFailed() { transferFailed++; flush(); }
    public void sendSubmitted() { sendSubmitted++; flush(); }
    public void sendDelivered() { sendDelivered++; flush(); }
    public void sendFailed() { sendFailed++; flush(); }
    public long transferPushedCount() { return transferPushed; }
    public long sendSubmittedCount() { return sendSubmitted; }

    /** 生产环境轻量自检结论（后台线程调用，不阻塞主线程） */
    public void productionResult(boolean ok) {
        productionChecks++;
        if (!ok) { productionFailures++; flush(); }
    }
    public long productionChecks() { return productionChecks; }
    public long productionFailures() { return productionFailures; }
    public String persisted() { return sp == null ? "内存模式" : "已持久化"; }
    public void event() { events++; }
    public void isolated() { isolated++; }
    public void guarded() { guarded++; }
    public void exitPrevented() { exitsPrevented++; }
    /** 1.0.37：安装期组件失败 / 被吞掉的异常，一律留计数，不再静默 */
    public void installFailure() { installFailures++; installFailuresThisRun++; flush(); }
    public void resetRun() { installFailuresThisRun = 0; }
    public long installFailuresThisRun() { return installFailuresThisRun; }
    public void silentCatch() { silentCatches++; }
    public String summary() {
        return "事件 " + events + " · 异常隔离 " + isolated + " · 守卫拦截 " + guarded
                + " · 阻止意外退出 " + exitsPrevented
                + " · 安装失败 " + installFailures + " · 静默兜底 " + silentCatches
                + " · 生产自检 " + productionChecks + " / 失败 " + productionFailures
                + " · 媒体 " + mediaImported + " / 拒绝 " + mediaRejected
                + " · 传输 " + transferPushed + "/" + transferPulled + " 失败 " + transferFailed
                + " · 发送 " + sendSubmitted + " / 送达 " + sendDelivered
                + " / 失败 " + sendFailed + " · " + persisted();
    }
    public long events() { return events; }
    public long exitsPrevented() { return exitsPrevented; }
    public long installFailures() { return installFailures; }
}

package com.yuegchat.app.yec;

/** YEC 架构 · 可观测指标（自检页与诊断展示） */
public final class YecMetrics {
    private static final YecMetrics I = new YecMetrics();
    public static YecMetrics get() { return I; }
    private volatile long events = 0, isolated = 0, guarded = 0, exitsPrevented = 0,
            installFailures = 0, silentCatches = 0;
    private YecMetrics() {}
    public void event() { events++; }
    public void isolated() { isolated++; }
    public void guarded() { guarded++; }
    public void exitPrevented() { exitsPrevented++; }
    /** 1.0.37：安装期组件失败 / 被吞掉的异常，一律留计数，不再静默 */
    public void installFailure() { installFailures++; }
    public void silentCatch() { silentCatches++; }
    public String summary() {
        return "事件 " + events + " · 异常隔离 " + isolated + " · 守卫拦截 " + guarded
                + " · 阻止意外退出 " + exitsPrevented
                + " · 安装失败 " + installFailures + " · 静默兜底 " + silentCatches;
    }
    public long events() { return events; }
    public long exitsPrevented() { return exitsPrevented; }
    public long installFailures() { return installFailures; }
}

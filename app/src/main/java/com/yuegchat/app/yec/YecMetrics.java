package com.yuegchat.app.yec;

/** YEC 架构 · 可观测指标（自检页与诊断展示） */
public final class YecMetrics {
    private static final YecMetrics I = new YecMetrics();
    public static YecMetrics get() { return I; }
    private volatile long events = 0, isolated = 0, guarded = 0, exitsPrevented = 0;
    private YecMetrics() {}
    public void event() { events++; }
    public void isolated() { isolated++; }
    public void guarded() { guarded++; }
    public void exitPrevented() { exitsPrevented++; }
    public String summary() {
        return "事件 " + events + " · 异常隔离 " + isolated + " · 守卫拦截 " + guarded
                + " · 阻止意外退出 " + exitsPrevented;
    }
    public long events() { return events; }
    public long exitsPrevented() { return exitsPrevented; }
}

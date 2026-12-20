package com.yuegchat.app.yec;

/**
 * YEC 架构 · 单一可信数据源（版本号契约）。
 *
 * 所有写操作必须先经 Store 的 commit 边界：事务成功 → commit(topic) 产生新版本号 →
 * 总线合帧派发 → 订阅者只在版本号变化时做差异更新。
 * 禁止在数据库事务内部发通知、禁止写完后调用方再手动刷一次。
 */
public final class YecStore {

    public static final String WALLET = "wallet", PROFILE = "profile", SECURE = "secure",
            NETWORK = "network", APPEARANCE = "appearance";

    private static final YecStore I = new YecStore();
    public static YecStore get() { return I; }

    private YecStore() {}

    /** 事务提交后的唯一通知出口：同时桥接三架构事件总线，让 MVC/MVP/MVVM 同步感知 */
    public void commit(String topic) {
        YecBus.get().commit(topic, YecDispatcher.NORMAL);
        try { com.yuegchat.app.arch.ArchBus.get().emit("yec:" + topic); } catch (Throwable ignored) {}
    }

    public void commitCritical(String topic) { YecBus.get().commit(topic, YecDispatcher.CRITICAL); }

    public long version(String topic) { return YecBus.get().version(topic); }

    public void subscribe(Object host, String topic, YecBus.Subscriber s) {
        YecBus.get().subscribe(host, topic, s);
    }

    public void unsubscribe(Object host) { YecBus.get().unsubscribe(host); }
}

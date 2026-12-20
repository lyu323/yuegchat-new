package com.yuegchat.app.yec;

import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * YEC 架构 · 类型化事件总线。
 *
 * 取代「RefreshBus.emit(ALL) 把一次钱包写入广播给所有页面、每个页面各自全量重绘」
 * 的粗放模型：事件带 topic（定向）+ 版本号（差异）+ 优先级（合帧），
 * 订阅者按 topic 注册，只有版本号变化的订阅者才被唤醒。
 *
 * 关键性质：
 *  · 所有派发统一经 YecDispatcher 合帧，不在数据库事务内触发任何 UI 动作
 *  · 弱引用订阅者 + 宿主 Activity 生命周期标记，后台页不参与派发
 *  · 粘性最后状态：新订阅者立即拿到当前版本号，无需 onResume 全量重刷
 */
public final class YecBus {

    public interface Subscriber {
        /** 返回 true 表示已消费并更新到该版本 */
        boolean onYecEvent(String topic, long version);
    }

    private static final class Entry {
        final WeakReference<Object> host;
        final Subscriber sub;
        Entry(Object h, Subscriber s) { host = new WeakReference<Object>(h); sub = s; }
    }

    private static final YecBus I = new YecBus();
    public static YecBus get() { return I; }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, List<Entry>> subs = new HashMap<String, List<Entry>>();
    private final Map<String, Long> versions = new HashMap<String, Long>();
    private final Map<String, Long> delivered = new HashMap<String, Long>();

    private YecBus() {}

    public void subscribe(Object host, String topic, Subscriber s) {
        if (host == null || topic == null || s == null) return;
        synchronized (subs) {
            List<Entry> l = subs.get(topic);
            if (l == null) { l = new ArrayList<Entry>(); subs.put(topic, l); }
            for (Entry e : l) if (e.host.get() == host && e.sub == s) return;
            l.add(new Entry(host, s));
        }
        final long v = version(topic);
        main.post(new Runnable() { @Override public void run() {
            try { s.onYecEvent(topic, v); } catch (Throwable ignored) {}
        }});
    }

    public void unsubscribe(Object host) {
        if (host == null) return;
        synchronized (subs) {
            for (List<Entry> l : subs.values()) {
                java.util.Iterator<Entry> it = l.iterator();
                while (it.hasNext()) { Entry e = it.next(); if (e.host.get() == null || e.host.get() == host) it.remove(); }
            }
        }
    }

    public synchronized long version(String topic) {
        Long v = versions.get(topic); return v == null ? 0L : v;
    }

    /** 数据层提交后调用：只推进版本并合帧派发，绝不同步执行订阅者 */
    public synchronized void commit(String topic, int priority) {
        if (topic == null) return;
        long v = version(topic) + 1;
        versions.put(topic, v);
        YecMetrics.get().event();
        final String t = topic;
        final long ver = v;
        YecDispatcher.get().schedule("bus:" + topic, priority, new Runnable() {
            @Override public void run() { dispatch(t, ver); }
        });
    }

    private void dispatch(String topic, long ver) {
        Long last;
        synchronized (this) {
            last = delivered.get(topic);
            if (last != null && last >= ver) return;
            delivered.put(topic, ver);
        }
        List<Entry> copy;
        synchronized (subs) {
            List<Entry> l = subs.get(topic);
            if (l == null || l.isEmpty()) return;
            copy = new ArrayList<Entry>(l);
        }
        for (Entry e : copy) {
            Object h = e.host.get();
            if (h == null) continue;
            if (h instanceof android.app.Activity) {
                android.app.Activity a = (android.app.Activity) h;
                if (a.isFinishing() || a.isDestroyed()) continue;
                if (!Yec.get().isForegroundHost(a)) continue;   // 后台页不派发
            }
            try { e.sub.onYecEvent(topic, ver); }
            catch (Throwable t) { YecMetrics.get().isolated(); }
        }
    }

    public String status() {
        synchronized (subs) {
            int n = 0; for (List<Entry> l : subs.values()) n += l.size();
            return "YEC 总线 · 订阅 " + n + " · 版本 " + versions.size() + " 路";
        }
    }
}

package com.yuegchat.app.core;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * 跨页刷新总线：数据层写入后 emit，前台页面即时刷新，替代"所有数据靠 onResume 全量重刷
 * + 3 秒轮询"。弱引用 + 生命周期注销，不会持有 Activity。
 */
public final class RefreshBus {
    public static final int MESSAGE = 1, FRIEND = 2, PROFILE = 3, GROUP = 4,
            SECURE = 5, NETWORK = 6, TOPIC = 7, FILE = 8, THEME = 9, ALL = 99;

    public interface Client { void onRefresh(int type); }

    private static final List<WeakReference<Client>> CLIENTS = new ArrayList<WeakReference<Client>>();

    private RefreshBus() {}

    public static synchronized void register(Client c) {
        if (c == null) return;
        for (WeakReference<Client> w : CLIENTS) if (w.get() == c) return;
        CLIENTS.add(new WeakReference<Client>(c));
    }

    public static synchronized void unregister(Client c) {
        List<WeakReference<Client>> dead = new ArrayList<WeakReference<Client>>();
        for (WeakReference<Client> w : CLIENTS) if (w.get() == null || w.get() == c) dead.add(w);
        CLIENTS.removeAll(dead);
    }

    public static synchronized void emit(final int type) {
        final List<Client> snapshot = new ArrayList<Client>();
        List<WeakReference<Client>> dead = new ArrayList<WeakReference<Client>>();
        for (WeakReference<Client> w : CLIENTS) {
            Client c = w.get();
            if (c == null) dead.add(w); else snapshot.add(c);
        }
        CLIENTS.removeAll(dead);
        AppExecutors.main(new Runnable() {
            @Override public void run() {
                for (Client c : snapshot) {
                    try { c.onRefresh(type); } catch (Throwable t) { AppLog.e("RefreshBus.client", t); }
                }
            }
        });
    }
}

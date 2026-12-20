package com.yuegchat.app.arch.mvp;

import android.app.Activity;

import com.yuegchat.app.arch.ArchBus;
import com.yuegchat.app.arch.ArchRegistry;
import com.yuegchat.app.arch.ArchRepository;

/** MVP Presenter 基类：统一 attach/detach、共享 Repository、接收 ArchBus 事件 */
public abstract class MvpPresenter<V extends MvpView> implements ArchRegistry.Bound, ArchBus.Observer {

    protected V view;
    protected Activity activity;
    protected final ArchRepository repo = ArchRepository.get();

    public void attach(V v) { view = v; }
    public void detach() { view = null; }

    @Override public void onBind(Activity a) {
        activity = a;
        ArchBus.get().register(this);
    }

    @Override public void onUnbind() {
        ArchBus.get().unregister(this);
        detach(); activity = null;
    }

    @Override public void onArchEvent(String topic) {}

    protected void message(String s) { if (view != null) view.onMessage(s); }
    protected void repaint() { if (view != null) view.onRepaintNeeded(); }
}

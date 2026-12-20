package com.yuegchat.app.arch.mvvm;

import android.app.Activity;

import com.yuegchat.app.arch.ArchBus;
import com.yuegchat.app.arch.ArchRegistry;
import com.yuegchat.app.arch.ArchRepository;

/** MVVM ViewModel 基类：由 ArchRegistry 托管生命周期，共享 Repository 与 ArchBus */
public abstract class ArchViewModel implements ArchRegistry.Bound, ArchBus.Observer {

    protected Activity activity;
    protected final ArchRepository repo = ArchRepository.get();

    @Override public void onBind(Activity a) {
        activity = a;
        ArchBus.get().register(this);
        onStart(a);
    }

    protected abstract void onStart(Activity a);

    @Override public void onUnbind() {
        ArchBus.get().unregister(this);
        activity = null;
    }

    @Override public void onArchEvent(String topic) {}
}

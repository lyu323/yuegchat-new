package com.yuegchat.app.ui;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * 全局玻璃动画统一时钟（1.0.33 去闪核心）。
 *
 * 旧版每个 FrostDrawable 各自持有一个无限 ValueAnimator：设置中心有 29 处叠层时
 * 就是 29 个 animator 各自在不同 vsync 上 invalidateSelf，再叠加滚动/点击重绘，
 * GPU 与主线程被撕成碎片 —— 真机上表现为「滑动或点按钮就一闪一闪」。
 *
 * 现在全 App 只有一个 Handler 帧循环、一个共享相位：
 *   · 每 FRAME_MS 只推进一次 phase，集中在一帧里通知所有活跃叠层 invalidate
 *   · 触摸/滚动期间冻结（BaseActivity.dispatchTouchEvent 驱动），松手后短暂延迟恢复
 *   · 页面暂停时其叠层不参与 tick；应用退后台整体停表
 *   · 弱引用表 + 失效清理，不持有 Activity/View
 */
public final class GlassClock {

    private static final long FRAME_MS = 66L;        // 15fps：玻璃是氛围层，不需要高刷
    private static final long RESUME_DELAY_MS = 420L;

    private static final GlassClock I = new GlassClock();
    public static GlassClock get() { return I; }

    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<WeakReference<Tickable>> items = new ArrayList<WeakReference<Tickable>>();
    private final Runnable frame = new Runnable() {
        @Override public void run() {
            try {
                if (!running || frozen || items.isEmpty()) return;
                phase += 0.008f;
                if (phase > 1f) phase -= 1f;
                boolean any = false;
                synchronized (items) {
                    java.util.Iterator<WeakReference<Tickable>> it = items.iterator();
                    while (it.hasNext()) {
                        Tickable t = it.next().get();
                        if (t == null) { it.remove(); continue; }
                        if (!t.active()) continue;
                        t.tick(phase);
                        any = true;
                    }
                }
                if (!any) return;
            } catch (Throwable ignored) {}
            h.postDelayed(this, FRAME_MS);
        }
    };
    private final Runnable unfreeze = new Runnable() {
        @Override public void run() { frozen = false; ensure(); }
    };

    private volatile boolean running = false, frozen = false, background = false;
    private float phase = 0f;

    public interface Tickable {
        boolean active();
        void tick(float phase);
    }

    private GlassClock() {}

    public float phase() { return phase; }

    public void register(Tickable t) {
        if (t == null) return;
        synchronized (items) {
            for (WeakReference<Tickable> w : items) if (w.get() == t) return;
            items.add(new WeakReference<Tickable>(t));
        }
        ensure();
    }

    public void unregister(Tickable t) {
        if (t == null) return;
        synchronized (items) {
            java.util.Iterator<WeakReference<Tickable>> it = items.iterator();
            while (it.hasNext()) {
                Tickable x = it.next().get();
                if (x == null || x == t) it.remove();
            }
        }
    }

    /** 有可动叠层且时钟未起时才启动；没有任何活跃叠层时自动停表 */
    private void ensure() {
        if (background || frozen) return;
        boolean has = false;
        synchronized (items) {
            for (WeakReference<Tickable> w : items) {
                Tickable t = w.get();
                if (t != null && t.active()) { has = true; break; }
            }
        }
        if (has && !running) { running = true; h.postDelayed(frame, FRAME_MS); }
        if (!has) { running = false; h.removeCallbacks(frame); }
    }

    /** 手指按下/滑动期间完全停表：滚动重绘不再与玻璃动画抢帧 */
    public void onTouch(MotionEvent e) {
        if (e == null) return;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            h.removeCallbacks(unfreeze);
            frozen = true;
            running = false;
            h.removeCallbacks(frame);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            h.removeCallbacks(unfreeze);
            h.postDelayed(unfreeze, RESUME_DELAY_MS);
        }
    }

    /** 应用整体退后台/回前台 */
    public void onBackground(boolean bg) {
        background = bg;
        if (bg) { running = false; h.removeCallbacks(frame); h.removeCallbacks(unfreeze); frozen = false; }
        else ensure();
    }

    public String status() {
        int n = 0, a = 0;
        synchronized (items) {
            for (WeakReference<Tickable> w : items) {
                Tickable t = w.get();
                if (t != null) { n++; if (t.active()) a++; }
            }
        }
        return "统一时钟 " + (running ? "运行" : frozen ? "触摸冻结" : background ? "后台停表" : "停表")
                + " · 叠层 " + n + " / 活跃 " + a + " · 15fps";
    }
}

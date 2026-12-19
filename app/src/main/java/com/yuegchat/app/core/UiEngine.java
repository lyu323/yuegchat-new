package com.yuegchat.app.core;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.TextView;

import com.yuegchat.app.R;
import com.yuegchat.app.ui.GlassKit;
import com.yuegchat.app.ui.UiKit;

import java.util.WeakHashMap;

/**
 * 全局外观引擎（1.0.27）：把「毛玻璃/液态玻璃/动态特效」从「只改几个工厂容器」
 * 变成真正覆盖整棵视图树的唯一入口。
 *
 * 之前的问题：44 个页面里上百处卡片是各 Activity 直接 setBackgroundColor /
 * setBackground(GradientDrawable) 画的，GlassKit 只 decorate 了 UiKit.card/header/screen
 * 与 Home 少数容器，切换主题后绝大多数界面纹丝不动 —— 这就是「优化和没优化一样」的根因。
 *
 * 现在由 App 的生命周期钩子统一调 attach()：
 *   · 注册 OnGlobalLayout 监听 + 首帧 post，覆盖动态新增的列表项/气泡/弹窗内容
 *   · 遍历 decorView 全树，对「卡片型 View」用 LayerDrawable 叠加玻璃层（保留原背景）
 *   · 同一次遍历完成 IconStamp 图标标准化、按压反馈补全、字号档位应用
 *   · 预算上限 + 已处理标记 + 节流，绝不在每次布局回调里做全量重活
 *
 * 单点收口后，主题/图标/字号的规则只在这里和 GlassKit / IconStamp / Icons 各管一层，
 * 不再散落在 39 个 Activity 的生命周期回调里。
 */
public final class UiEngine {

    private static final int MAX_NODES = 1600;
    private static final long SCAN_INTERVAL_MS = 220L;
    private static final WeakHashMap<Activity, Long> LAST_SCAN = new WeakHashMap<Activity, Long>();
    private static final WeakHashMap<Activity, Boolean> ATTACHED = new WeakHashMap<Activity, Boolean>();

    private UiEngine() {}

    public static void attach(final Activity a) {
        if (a == null || a.getWindow() == null) return;
        synchronized (ATTACHED) {
            if (ATTACHED.containsKey(a)) return;
            ATTACHED.put(a, Boolean.TRUE);
        }
        final View root = a.getWindow().getDecorView();
        try {
            ViewTreeObserver obs = root.getViewTreeObserver();
            if (obs != null && obs.isAlive()) {
                obs.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        try { scan(a, root, false); } catch (Throwable t) { AppLog.e("UiEngine.layout", t); }
                    }
                });
            }
        } catch (Throwable t) { AppLog.e("UiEngine.observe", t); }
        root.post(new Runnable() { @Override public void run() {
            try { scan(a, root, true); } catch (Throwable t) { AppLog.e("UiEngine.first", t); }
        }});
    }

    /** 主题切换后强制全树重扫一次（不 recreate 页面，立即全局生效） */
    public static void repaint(Activity a) {
        if (a == null || a.getWindow() == null) return;
        GlassKit.reconfigureAll(a);
        IconStamp.reset();
        try { scan(a, a.getWindow().getDecorView(), true); } catch (Throwable ignored) {}
        try { a.getWindow().getDecorView().invalidate(); } catch (Throwable ignored) {}
    }

    public static void resume(Activity a) {
        try { GlassKit.resumeAll(a); } catch (Throwable ignored) {}
        if (a != null && a.getWindow() != null) {
            try { scan(a, a.getWindow().getDecorView(), false); } catch (Throwable ignored) {}
        }
    }

    public static void pause(Activity a) {
        try { GlassKit.pauseAll(); } catch (Throwable ignored) {}
    }

    public static void detach(Activity a) {
        if (a == null) return;
        synchronized (ATTACHED) { ATTACHED.remove(a); }
        synchronized (LAST_SCAN) { LAST_SCAN.remove(a); }
        try { GlassKit.detach(a); } catch (Throwable ignored) {}
        try { com.yuegchat.app.ui.QuickMenuDialog.dismiss(a); } catch (Throwable ignored) {}
    }

    private static void scan(Activity a, View root, boolean force) {
        long now = android.os.SystemClock.elapsedRealtime();
        synchronized (LAST_SCAN) {
            Long last = LAST_SCAN.get(a);
            if (!force && last != null && now - last < SCAN_INTERVAL_MS) return;
            LAST_SCAN.put(a, now);
        }
        // applyTheme 只在真正切换主题时由设置页调用：每次布局回调都清图标缓存会闪烁并触发 RefreshBus 递归
        UiKit.applyTextScale(a, root);
        IconStamp.apply(a);
        if (!GlassKit.enabled(a)) return;
        glassWalk(root, a, new int[]{0});
    }

    /** 只挑「卡片型」View 叠玻璃，避免给每个 TextView / 分割线都套一层造成过度绘制 */
    private static void glassWalk(View v, Activity a, int[] budget) {
        if (v == null || budget[0]++ > MAX_NODES) return;
        if (isCard(v)) {
            try { GlassKit.overlay(v, a); } catch (Throwable ignored) {}
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) glassWalk(g.getChildAt(i), a, budget);
        }
    }

    /**
     * 卡片判定：有实色/渐变背景且自身是容器、或带 padding 的较大 View。
     * 排除 TextView（文字不应套玻璃）、纯色分割线、以及已经被 FrostDrawable 直接装饰过的 View。
     */
    private static boolean isCard(View v) {
        if (v instanceof TextView) return false;
        if (v.getTag(R.id.glass_tag) != null) return false;
        Drawable d = v.getBackground();
        if (d == null) return false;
        if (d instanceof GlassKit.FrostDrawable) return false;
        if (d instanceof android.graphics.drawable.LayerDrawable) {
            // 已叠加过：由 overlay() 的 tag 分支负责重新着色
            return false;
        }
        boolean shaped = d instanceof GradientDrawable
                || d instanceof android.graphics.drawable.ColorDrawable
                || d instanceof android.graphics.drawable.ShapeDrawable;
        if (!shaped) return false;
        int w = v.getWidth(), h = v.getHeight();
        if (w < UiKit.dp(v.getContext(), 44) || h < UiKit.dp(v.getContext(), 28)) return false;
        // 细长条（渐变顶线 / 进度条 / 分割线）不叠
        if (h <= UiKit.dp(v.getContext(), 3) || w <= UiKit.dp(v.getContext(), 3)) return false;
        // 整屏根容器只叠一层即可（保留原渐变底），避免整屏被雾面盖死
        return true;
    }

    /** 供设置页/自检页展示：当前是否真的全局铺开 */
    public static String status(Activity a) {
        return GlassKit.summary(a) + " · 视图树监听 " + attachedCount() + " 页";
    }

    private static int attachedCount() {
        synchronized (ATTACHED) { return ATTACHED.size(); }
    }
}
